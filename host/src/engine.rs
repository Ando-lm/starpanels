//! Main engine loop: owns the demo/live state, evaluates alerts, serves tablet requests, applies
//! rule edits, and pushes snapshots at 10 Hz. Commands are only sent in response to a tablet tap.

use std::collections::HashMap;
use std::sync::Arc;
use std::time::{Duration, Instant};

use sc_telemetry_client::{trigger_game_action, ConnectionStatus, Link, Passphrase};
use sc_telemetry_proto::v1::{TelemetryStreamResponse, TriggerGameActionStatus};
use tokio::sync::mpsc::UnboundedReceiver;

use crate::alert_engine::AlertEngine;
use crate::config::now_ms;
use crate::demo::{demo_allowlist, DemoState};
use crate::game::{start_session, LiveEvent, LiveSession};
use crate::model::*;
use crate::normalize;
use crate::protocol::{
    catalog_json, command_result_json, rule_result_json, snapshot_json, EngineEvent,
};
use crate::rules::merge_saved;
use crate::server::{GameAdminStatus, Shared};

const TICK: Duration = Duration::from_millis(100);
const FRESH_MS: u64 = 2_000;
const ACTION_RATE_LIMIT: Duration = Duration::from_millis(200);

struct ActionGate {
    last: HashMap<String, Instant>,
}

impl ActionGate {
    fn new() -> Self {
        Self { last: HashMap::new() }
    }

    fn allow(&mut self, action: &str, now: Instant) -> bool {
        if let Some(previous) = self.last.get(action) {
            if now.duration_since(*previous) < ACTION_RATE_LIMIT {
                return false;
            }
        }
        self.last.insert(action.to_owned(), now);
        true
    }
}

struct LiveState {
    session: Option<LiveSession>,
    session_id: u64,
    /// awaiting_passphrase | connecting | connected | disconnected | unauthenticated
    phase: String,
    detail: Option<String>,
    last_error: Option<String>,
    last_rejected: bool,
    latest_frame: Option<TelemetryStreamResponse>,
    last_frame_at: Option<Instant>,
    link: Option<Link>,
    actions: Vec<ActionInfo>,
    frames_seen: u64,
}

impl LiveState {
    fn new() -> Self {
        Self {
            session: None,
            session_id: 0,
            phase: "awaiting_passphrase".to_owned(),
            detail: None,
            last_error: None,
            last_rejected: false,
            latest_frame: None,
            last_frame_at: None,
            link: None,
            actions: Vec::new(),
            frames_seen: 0,
        }
    }
}

pub async fn run_engine(
    shared: Arc<Shared>,
    mut events_rx: UnboundedReceiver<EngineEvent>,
    demo: bool,
    game_addr: String,
) -> anyhow::Result<()> {
    let mut alert_engine = AlertEngine::new(merge_saved(&shared.config.saved_rules()));
    let mut demo_state = if demo { Some(DemoState::new(now_ms())) } else { None };
    let demo_actions = demo_allowlist();
    let mut live = LiveState::new();
    let (live_tx, mut live_rx) = tokio::sync::mpsc::unbounded_channel::<LiveEvent>();
    let mut gate = ActionGate::new();

    let current_actions = if demo { demo_actions.clone() } else { live.actions.clone() };
    let mut latest_catalog = Catalog::new(current_actions, crate::rules::localized_rules(alert_engine.rules()));
    let mut latest_catalog_json = catalog_json(&latest_catalog);
    let mut latest_snapshot_json: Option<String> = None;
    let mut seq: u64 = 0;
    let mut demo_frames: u64 = 0;

    shared.broadcast_text(&latest_catalog_json);

    // If a passphrase was remembered from the last run, try it automatically. The existing
    // AdminConnect handler validates it, starts the session and keeps the status dashboard updated.
    if !demo {
        if let Some(saved) = shared.secrets.load() {
            tracing::info!("using the remembered telemetry passphrase for auto-connect");
            let _ = shared.engine_tx.send(EngineEvent::AdminConnect { passphrase: saved });
        }
    }

    let mut ticker = tokio::time::interval(TICK);
    ticker.set_missed_tick_behavior(tokio::time::MissedTickBehavior::Skip);

    loop {
        tokio::select! {
            _ = ticker.tick() => {
                let now = now_ms();
                if let Some(demo_state) = demo_state.as_mut() {
                    // ---------------- DEMO ----------------
                    demo_state.advance(now);
                    seq = seq.saturating_add(1);
                    demo_frames = demo_frames.saturating_add(1);
                    let mut snap = demo_state.snapshot().clone();
                    snap.v = PROTOCOL_VERSION;
                    snap.seq = seq;
                    snap.ts_ms = now;
                    snap.frame_seq = Some(demo_frames);
                    snap.link = LinkInfo {
                        demo: true,
                        read_only: shared.config.read_only(),
                        game_connected: true,
                        stale: false,
                        frame_age_ms: 40,
                        last_error: None,
                    };
                    alert_engine.tick(now, &snap);
                    snap.alerts = alert_engine.alerts();
                    let counts = alert_counts(&snap.alerts);
                    shared.set_game_status(GameAdminStatus {
                        phase: "demo".to_owned(),
                        connected: true,
                        streaming: true,
                        detail: None,
                        frames: demo_frames,
                        last_frame_age_ms: Some(40),
                        actions: demo_actions.len(),
                        ship: snap.ship.as_ref().and_then(|s| s.name.clone()),
                        alerts_active: counts.0,
                        alerts_critical: counts.1,
                        alerts_warning: counts.2,
                        probe_actions: probe_actions(&demo_actions),
                        demo: true,
                    });
                    let text = snapshot_json(&snap);
                    latest_snapshot_json = Some(text.clone());
                    shared.broadcast_text(&text);
                } else {
                    // ---------------- LIVE ----------------
                    let age_ms = live.last_frame_at.map(|t| t.elapsed().as_millis() as u64).unwrap_or(0);
                    let fresh = live.session.is_some()
                        && live.phase == "connected"
                        && live.latest_frame.is_some()
                        && live.last_frame_at.map(|t| t.elapsed() <= Duration::from_millis(FRESH_MS)).unwrap_or(false);

                    let mut snap = match live.latest_frame.as_ref() {
                        Some(frame) if live.session.is_some() => normalize::from_frame(frame),
                        _ => normalize::placeholder(),
                    };
                    seq = seq.saturating_add(1);
                    snap.v = PROTOCOL_VERSION;
                    snap.seq = seq;
                    snap.ts_ms = now;
                    let game_connected = live.phase == "connected";
                    snap.link = LinkInfo {
                        demo: false,
                        read_only: shared.config.read_only(),
                        game_connected,
                        stale: !fresh,
                        frame_age_ms: age_ms,
                        last_error: live
                            .last_error
                            .clone()
                            .or_else(|| if !game_connected { live.detail.clone() } else { None }),
                    };
                    if fresh {
                        alert_engine.tick(now, &snap);
                    } else {
                        let reason = stale_reason(&live, age_ms, &shared.game_addr);
                        alert_engine.set_stale(now, &reason);
                    }
                    snap.alerts = alert_engine.alerts();
                    let counts = alert_counts(&snap.alerts);
                    let detail = live.last_error.clone().or_else(|| live.detail.clone());
                    shared.set_game_status(GameAdminStatus {
                        phase: live.phase.clone(),
                        connected: game_connected,
                        streaming: fresh,
                        detail,
                        frames: live.frames_seen,
                        last_frame_age_ms: live.last_frame_at.map(|t| t.elapsed().as_millis() as u64),
                        actions: live.actions.len(),
                        ship: snap.ship.as_ref().and_then(|s| s.name.clone()),
                        alerts_active: counts.0,
                        alerts_critical: counts.1,
                        alerts_warning: counts.2,
                        probe_actions: probe_actions(&live.actions),
                        demo: false,
                    });
                    let text = snapshot_json(&snap);
                    latest_snapshot_json = Some(text.clone());
                    shared.broadcast_text(&text);
                }
            }

            Some(event) = events_rx.recv() => {
                match event {
                    EngineEvent::AdminConnect { passphrase } => {
                        if demo {
                            continue;
                        }
                        // Abort any previous session; its queued events become stale by id.
                        if let Some(old) = live.session.take() {
                            old.abort();
                        }
                        live.session_id = live.session_id.wrapping_add(1);
                        let session_id = live.session_id;
                        live.latest_frame = None;
                        live.last_frame_at = None;
                        live.link = None;
                        live.frames_seen = 0;
                        live.actions.clear();
                        live.last_error = None;
                        rebuild_catalog(&shared, &mut latest_catalog, &mut latest_catalog_json, &live.actions, alert_engine.rules());
                        match Passphrase::parse(&passphrase) {
                            Ok(Some(parsed)) => {
                                if shared.secrets.enabled() {
                                    if let Err(err) = shared.secrets.save(passphrase.trim()) {
                                        tracing::warn!("could not remember the telemetry passphrase: {err}");
                                    }
                                }
                                let after_rejection = live.last_rejected;
                                live.last_rejected = false;
                                live.phase = "connecting".to_owned();
                                live.detail = Some(crate::i18n::t("Connecting to the game…", "Connessione al gioco in corso…").to_owned());
                                live.session = Some(start_session(
                                    game_addr.clone(),
                                    parsed,
                                    after_rejection,
                                    session_id,
                                    live_tx.clone(),
                                ));
                            }
                            Ok(None) => {
                                live.phase = "awaiting_passphrase".to_owned();
                                live.detail = Some(crate::i18n::t("Enter the passphrase copied from the game options.", "Inserisci la passphrase copiata dalle opzioni del gioco.").to_owned());
                            }
                            Err(err) => {
                                live.phase = "awaiting_passphrase".to_owned();
                                live.detail = Some(crate::lfmt!("Invalid passphrase: {}", "Passphrase non valida: {}", err));
                            }
                        }
                    }

                    EngineEvent::ClientReady { client_id } => {
                        shared.send_to_client(client_id, &latest_catalog_json);
                        if let Some(snapshot) = latest_snapshot_json.as_deref() {
                            shared.send_to_client(client_id, snapshot);
                        }
                    }

                    EngineEvent::Command { request_id, action, hold_ms } => {
                        let actions: &[ActionInfo] = if demo { &demo_actions } else { &live.actions };
                        let Some(info) = actions.iter().find(|a| a.name == action).cloned() else {
                            shared.broadcast_text(&command_result_json(
                                &request_id,
                                &action,
                                "UNKNOWN_ACTION",
                                Some(crate::i18n::t("Action not available in this context", "Azione non disponibile in questo contesto")),
                            ));
                            continue;
                        };
                        let normalized_hold = match hold_ms {
                            Some(ms) if ms > 0 => {
                                if !info.holdable {
                                    shared.broadcast_text(&command_result_json(
                                        &request_id,
                                        &action,
                                        "HOLD_NOT_ALLOWED",
                                        Some(crate::i18n::t("This action does not support a long press", "Questa azione non supporta una pressione prolungata")),
                                    ));
                                    continue;
                                }
                                Some(ms.min(10_000))
                            }
                            _ => None,
                        };
                        if shared.config.read_only() {
                            shared.broadcast_text(&command_result_json(
                                &request_id,
                                &action,
                                "READ_ONLY",
                                Some(crate::i18n::t("Host in read-only mode", "Host in modalità solo lettura")),
                            ));
                            continue;
                        }
                        if !gate.allow(&action, Instant::now()) {
                            shared.broadcast_text(&command_result_json(
                                &request_id,
                                &action,
                                "RATE_LIMITED",
                                Some(crate::i18n::t("Wait 200 ms before repeating the same action", "Attendi 200 ms prima di ripetere la stessa azione")),
                            ));
                            continue;
                        }

                        if let Some(demo_state) = demo_state.as_mut() {
                            let (status, message) = demo_state.apply_action(&action, normalized_hold, now_ms());
                            shared.broadcast_text(&command_result_json(&request_id, &action, &status, message.as_deref()));
                        } else {
                            match live.link.clone() {
                                Some(link) => {
                                    let tx = shared.engine_tx.clone();
                                    let action_for_task = action.clone();
                                    let request_for_task = request_id.clone();
                                    tokio::spawn(async move {
                                        let (status, message) = match trigger_game_action(&link, &action_for_task, normalized_hold).await {
                                            Ok(st) => (normalize_trigger_status(st), None),
                                            Err(err) => ("FAILED".to_owned(), Some(crate::lfmt!("Game RPC error: {}", "Errore RPC con il gioco: {}", err))),
                                        };
                                        let _ = tx.send(EngineEvent::CommandFinished {
                                            request_id: request_for_task,
                                            action: action_for_task,
                                            status,
                                            message,
                                        });
                                    });
                                }
                                None => {
                                    shared.broadcast_text(&command_result_json(
                                        &request_id,
                                        &action,
                                        "NOT_CONNECTED",
                                        Some(crate::i18n::t("Game not connected: command not sent", "Gioco non collegato: comando non inviato")),
                                    ));
                                }
                            }
                        }
                    }

                    EngineEvent::ForgetPassphrase => {
                        shared.secrets.clear();
                        tracing::info!("remembered telemetry passphrase deleted from the admin dashboard");
                    }

                    EngineEvent::Ack { alert_id } => {
                        let _ = alert_engine.ack(&alert_id, now_ms());
                    }
                    EngineEvent::Snooze { alert_id, minutes } => {
                        let _ = alert_engine.snooze(&alert_id, minutes, now_ms());
                    }

                    EngineEvent::UpdateRule { request_id, rule } => match alert_engine.update_rule(&rule) {
                        Ok(_clean) => {
                            shared.config.save_rules(alert_engine.rules());
                            let actions: Vec<ActionInfo> = if demo { demo_actions.clone() } else { live.actions.clone() };
                            rebuild_catalog(&shared, &mut latest_catalog, &mut latest_catalog_json, &actions, alert_engine.rules());
                            shared.broadcast_text(&rule_result_json(&request_id, true, None));
                        }
                        Err(message) => {
                            shared.broadcast_text(&rule_result_json(&request_id, false, Some(&message)));
                        }
                    },

                    EngineEvent::CommandFinished { request_id, action, status, message } => {
                        shared.broadcast_text(&command_result_json(&request_id, &action, &status, message.as_deref()));
                    }
                }
            }

            Some(event) = live_rx.recv() => {
                if demo {
                    continue;
                }
                match event {
                    LiveEvent::Status { session_id, kind, last_error } if session_id == live.session_id => {
                        match kind {
                            "unauthenticated" => {
                                // The game refused the passphrase: never keep retrying stale credentials
                                // after a restart. The next valid entry will be remembered again.
                                let had_saved = shared.secrets.has();
                                shared.secrets.clear();
                                if had_saved {
                                    tracing::info!("remembered telemetry passphrase cleared after game refusal");
                                }
                                live.phase = "unauthenticated".to_owned();
                                live.last_rejected = true;
                                live.last_error = Some(crate::i18n::t("Passphrase refused by the game", "Passphrase rifiutata dal gioco").to_owned());
                                live.detail = None;
                                live.link = None;
                            }
                            "connected" => {
                                live.phase = "connected".to_owned();
                                live.last_rejected = false;
                                live.last_error = None;
                                live.detail = None;
                            }
                            "connecting" => {
                                if live.phase != "unauthenticated" {
                                    live.phase = "connecting".to_owned();
                                    live.detail = Some(crate::i18n::t("Connecting to the game…", "Connessione al gioco in corso…").to_owned());
                                }
                            }
                            _ => {
                                if live.phase != "unauthenticated" {
                                    live.phase = "disconnected".to_owned();
                                    live.link = None;
                                    if let Some(err) = last_error {
                                        let short: String = err.chars().take(240).collect();
                                        live.last_error = Some(short);
                                    }
                                    live.detail = Some(crate::i18n::t("Game unreachable or stream interrupted", "Gioco non raggiungibile o stream interrotto").to_owned());
                                }
                            }
                        }
                    }
                    LiveEvent::Frame { session_id, frame } if session_id == live.session_id => {
                        live.latest_frame = Some(*frame);
                        live.last_frame_at = Some(Instant::now());
                        live.frames_seen = live.frames_seen.saturating_add(1);
                    }
                    LiveEvent::Actions { session_id, actions } if session_id == live.session_id => {
                        live.actions = actions;
                        rebuild_catalog(&shared, &mut latest_catalog, &mut latest_catalog_json, &live.actions, alert_engine.rules());
                    }
                    LiveEvent::Link { session_id, link } if session_id == live.session_id => {
                        live.link = link;
                    }
                    _ => {}
                }
            }
        }
    }
}

fn rebuild_catalog(
    shared: &Arc<Shared>,
    latest_catalog: &mut Catalog,
    latest_catalog_json: &mut String,
    actions: &[ActionInfo],
    rules: &[RuleConfig],
) {
    *latest_catalog = Catalog::new(actions.to_vec(), crate::rules::localized_rules(rules));
    *latest_catalog_json = catalog_json(latest_catalog);
    shared.broadcast_text(latest_catalog_json);
}

/// Lists allowlist entries that could close the current API gaps (power distribution, repairs,
/// radar/sensor control). Used by the dashboard/API as a lightweight capability probe.
fn probe_actions(actions: &[ActionInfo]) -> Vec<String> {
    const KEYWORDS: [&str; 12] = [
        "repair", "power", "shield", "sensor", "radar", "energy", "pip", "mfd", "flightready",
        "distribut", "allocat", "priority",
    ];
    let mut names: Vec<String> = actions
        .iter()
        .filter(|a| {
            let lower = a.name.to_ascii_lowercase();
            KEYWORDS.iter().any(|k| lower.contains(k))
        })
        .map(|a| a.name.clone())
        .collect();
    names.sort();
    names
}

fn alert_counts(alerts: &AlertsInfo) -> (usize, usize, usize) {
    let total = alerts.active.len();
    let critical = alerts.active.iter().filter(|a| a.severity == "critical").count();
    let warning = alerts.active.iter().filter(|a| a.severity == "warning").count();
    (total, critical, warning)
}

fn stale_reason(live: &LiveState, _age_ms: u64, game_addr: &str) -> String {
    let refused = crate::i18n::t(
        "Passphrase refused · enter it again in the Host",
        "Passphrase rifiutata · inseriscila di nuovo nell'Host",
    );
    if live.session.is_none() {
        if live.phase == "unauthenticated" || live.last_rejected {
            return refused.to_owned();
        }
        return crate::i18n::t(
            "Game not connected · enter the passphrase in the Host",
            "Gioco non collegato · inserisci la passphrase nell'Host",
        )
        .to_owned();
    }
    match live.phase.as_str() {
        "unauthenticated" => refused.to_owned(),
        "connecting" => crate::i18n::t("Connecting to the game…", "Connessione al gioco in corso…").to_owned(),
        "disconnected" => crate::lfmt!(
            "Game unreachable at {} · start Star Citizen and enable Game Telemetry",
            "Gioco non raggiungibile su {} · avvia Star Citizen e abilita Game Telemetry",
            game_addr
        ),
        "connected" if live.latest_frame.is_some() => crate::i18n::t(
            "Game data is no longer fresh · waiting for new frames",
            "Dati del gioco non più aggiornati · in attesa di nuovi frame",
        )
        .to_owned(),
        _ => crate::i18n::t(
            "Waiting for game data · load into a session",
            "In attesa di dati dal gioco · carica una partita",
        )
        .to_owned(),
    }
}

fn normalize_trigger_status(status: TriggerGameActionStatus) -> String {
    let raw = status.as_str_name();
    let short = raw.strip_prefix("TRIGGER_GAME_ACTION_STATUS_").unwrap_or(raw);
    match short {
        "OK" => "OK",
        "UNKNOWN_ACTION" => "UNKNOWN_ACTION",
        "MAP_INACTIVE" => "MAP_INACTIVE",
        "RATE_LIMITED" => "RATE_LIMITED",
        "HOLD_NOT_ALLOWED" => "HOLD_NOT_ALLOWED",
        "FILTERED" => "FILTERED",
        _ => "FAILED",
    }
    .to_owned()
}

#[allow(dead_code)]
fn status_is_reconnecting(status: &ConnectionStatus) -> bool {
    matches!(status, ConnectionStatus::Connecting | ConnectionStatus::Disconnected { .. })
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn action_gate_enforces_200ms_for_the_same_action_only() {
        let mut gate = ActionGate::new();
        let t0 = Instant::now();
        assert!(gate.allow("a", t0));
        assert!(!gate.allow("a", t0 + Duration::from_millis(100)));
        assert!(gate.allow("b", t0 + Duration::from_millis(100)));
        assert!(gate.allow("a", t0 + Duration::from_millis(200)));
    }

    #[test]
    fn probe_actions_lists_power_shield_repair_and_distribution_candidates() {
        let actions = vec![
            ActionInfo { name: "v_power_set_shields_on".into(), category: "spaceship_power".into(), holdable: false },
            ActionInfo { name: "v_weapon_pip_set_lag".into(), category: "spaceship_weapons".into(), holdable: false },
            ActionInfo { name: "v_repair_all".into(), category: "spaceship_repair".into(), holdable: false },
            ActionInfo { name: "v_power_distribution_priority".into(), category: "spaceship_power".into(), holdable: false },
            ActionInfo { name: "v_radar_power_set".into(), category: "spaceship_power".into(), holdable: false },
            ActionInfo { name: "v_landing_gear_toggle".into(), category: "spaceship_general".into(), holdable: false },
        ];
        let probe = probe_actions(&actions);
        assert_eq!(
            probe,
            vec![
                "v_power_distribution_priority",
                "v_power_set_shields_on",
                "v_radar_power_set",
                "v_repair_all",
                "v_weapon_pip_set_lag",
            ]
        );
    }

    #[test]
    fn trigger_status_names_are_normalized_without_prefixes() {
        assert_eq!(normalize_trigger_status(TriggerGameActionStatus::Ok), "OK");
        assert_eq!(normalize_trigger_status(TriggerGameActionStatus::RateLimited), "RATE_LIMITED");
        assert_eq!(normalize_trigger_status(TriggerGameActionStatus::Filtered), "FILTERED");
        assert_eq!(normalize_trigger_status(TriggerGameActionStatus::Unspecified), "FAILED");
    }
}
