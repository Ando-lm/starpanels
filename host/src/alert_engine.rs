//! Stateful alert engine: debounce, hysteresis, acknowledgement, snooze, reminders and history.
//! It never sends gameplay actions. A rule only observes the normalized snapshot.

use std::collections::{HashMap, HashSet, VecDeque};

use crate::model::{Alert, AlertsInfo, NotifyConfig, RuleConfig, Snapshot};
use crate::rules::sanitize_rule;

const SYSTEM_KEY: &str = "system.link";
const HISTORY_LIMIT: usize = 30;

#[derive(Clone, Debug, Default)]
struct RuleEval {
    active: bool,
    severity: String,
    title: String,
    detail: String,
    tts_text: String,
}

impl RuleEval {
    fn inactive() -> Self {
        Self::default()
    }

    fn active(severity: &str, title: impl Into<String>, detail: impl Into<String>, tts: impl Into<String>) -> Self {
        Self {
            active: true,
            severity: severity.to_owned(),
            title: title.into(),
            detail: detail.into(),
            tts_text: tts.into(),
        }
    }
}

#[derive(Clone, Debug)]
struct ActiveEntry {
    alert: Alert,
    reminder_interval_ms: Option<i64>,
    next_reminder_at_ms: Option<i64>,
}

pub struct AlertEngine {
    rules: Vec<RuleConfig>,
    active: HashMap<String, ActiveEntry>,
    pending_since: HashMap<String, i64>,
    history: VecDeque<Alert>,
    seq: u64,
    restored_seq: u64,
}

impl AlertEngine {
    pub fn new(rules: Vec<RuleConfig>) -> Self {
        Self {
            rules,
            active: HashMap::new(),
            pending_since: HashMap::new(),
            history: VecDeque::new(),
            seq: 0,
            restored_seq: 0,
        }
    }

    pub fn rules(&self) -> &[RuleConfig] {
        &self.rules
    }

    /// Replaces a rule after sanitising it. Persistence and catalog broadcast are the caller's job.
    pub fn update_rule(&mut self, incoming: &RuleConfig) -> Result<RuleConfig, String> {
        let clean = sanitize_rule(incoming)?;
        if let Some(slot) = self.rules.iter_mut().find(|r| r.id == clean.id) {
            *slot = clean.clone();
        } else {
            return Err(format!("regola sconosciuta: {}", clean.id));
        }
        Ok(clean)
    }

    /// Evaluates a fresh snapshot. Missing values are never treated as zero.
    pub fn tick(&mut self, now_ms: i64, snapshot: &Snapshot) {
        if self.active.contains_key(SYSTEM_KEY) {
            self.clear_system(now_ms);
        }
        let contexts = current_contexts(snapshot);
        let rules = self.rules.clone();
        for rule in &rules {
            let context_ok = rule.enabled && rule.contexts.iter().any(|c| contexts.contains(c.as_str()));
            let was_active = self.active.contains_key(&rule.id);
            let eval = if context_ok {
                evaluate_rule(rule, snapshot, was_active)
            } else {
                RuleEval::inactive()
            };
            if eval.active {
                self.apply_active(now_ms, rule, eval);
            } else {
                self.pending_since.remove(&rule.id);
                self.resolve(&rule.id, now_ms);
            }
        }
        self.maintain(now_ms, true);
    }

    /// Called while telemetry is missing or stale: rule evaluation is suspended, pending timers
    /// are cleared and a system notification takes over. Existing active rule alerts are kept but
    /// their reminders are paused.
    pub fn set_stale(&mut self, now_ms: i64, reason: &str) {
        self.pending_since.clear();
        self.ensure_system(now_ms, reason);
        self.maintain(now_ms, false);
    }

    pub fn ack(&mut self, alert_id: &str, now_ms: i64) -> bool {
        for entry in self.active.values_mut() {
            if entry.alert.id == alert_id && entry.alert.status == "active" {
                entry.alert.status = "acknowledged".to_owned();
                entry.alert.ack_at_ms = Some(now_ms);
                entry.alert.snoozed_until_ms = None;
                entry.next_reminder_at_ms = None;
                return true;
            }
        }
        false
    }

    pub fn snooze(&mut self, alert_id: &str, minutes: u32, now_ms: i64) -> bool {
        let minutes = minutes.clamp(1, 60);
        for entry in self.active.values_mut() {
            if entry.alert.id == alert_id && entry.alert.status == "active" {
                entry.alert.snoozed_until_ms = Some(now_ms + i64::from(minutes) * 60_000);
                entry.next_reminder_at_ms = None;
                return true;
            }
        }
        false
    }

    pub fn alerts(&self) -> AlertsInfo {
        let mut active: Vec<Alert> = self.active.values().map(|e| e.alert.clone()).collect();
        active.sort_by(|a, b| {
            severity_rank(&a.severity)
                .cmp(&severity_rank(&b.severity))
                .then_with(|| b.created_at_ms.cmp(&a.created_at_ms))
                .then_with(|| a.rule_id.cmp(&b.rule_id))
        });
        AlertsInfo {
            active,
            history: self.history.iter().cloned().collect(),
        }
    }

    pub fn active_count(&self) -> usize {
        self.active.len()
    }

    fn apply_active(&mut self, now_ms: i64, rule: &RuleConfig, eval: RuleEval) {
        if self.active.contains_key(&rule.id) {
            let reminder_interval_ms = reminder_interval(rule);
            if let Some(entry) = self.active.get_mut(&rule.id) {
                let old_rank = severity_rank(&entry.alert.severity);
                let new_rank = severity_rank(&eval.severity);
                let escalated = new_rank < old_rank;
                entry.alert.title = eval.title;
                entry.alert.detail = eval.detail;
                entry.alert.tts_text = eval.tts_text;
                entry.alert.notify = rule.notify.clone();
                entry.reminder_interval_ms = reminder_interval_ms;
                if escalated {
                    entry.alert.severity = eval.severity;
                    entry.alert.status = "active".to_owned();
                    entry.alert.ack_at_ms = None;
                    entry.alert.snoozed_until_ms = None;
                    entry.alert.notify_seq = entry.alert.notify_seq.saturating_add(1);
                    entry.next_reminder_at_ms = reminder_interval_ms.map(|iv| now_ms + iv);
                } else if entry.alert.severity != eval.severity {
                    entry.alert.severity = eval.severity;
                }
            }
            return;
        }

        match self.pending_since.get(&rule.id).copied() {
            None => {
                if rule.enter_delay_ms == 0 {
                    self.activate(now_ms, rule, eval);
                } else {
                    self.pending_since.insert(rule.id.clone(), now_ms);
                }
            }
            Some(since) => {
                if now_ms.saturating_sub(since) >= rule.enter_delay_ms as i64 {
                    self.activate(now_ms, rule, eval);
                }
            }
        }
    }

    fn activate(&mut self, now_ms: i64, rule: &RuleConfig, eval: RuleEval) {
        self.seq = self.seq.saturating_add(1);
        let reminder_interval_ms = reminder_interval(rule);
        let alert = Alert {
            id: format!("{}-{}", rule.id, self.seq),
            rule_id: rule.id.clone(),
            title: eval.title,
            detail: eval.detail,
            severity: eval.severity,
            status: "active".to_owned(),
            created_at_ms: now_ms,
            resolved_at_ms: None,
            ack_at_ms: None,
            snoozed_until_ms: None,
            notify_seq: 1,
            notify: rule.notify.clone(),
            tts_text: eval.tts_text,
            system: false,
        };
        self.active.insert(
            rule.id.clone(),
            ActiveEntry {
                alert,
                reminder_interval_ms,
                next_reminder_at_ms: reminder_interval_ms.map(|iv| now_ms + iv),
            },
        );
        self.pending_since.remove(&rule.id);
    }

    fn resolve(&mut self, key: &str, now_ms: i64) {
        if let Some(entry) = self.active.remove(key) {
            let mut alert = entry.alert;
            alert.status = "resolved".to_owned();
            alert.resolved_at_ms = Some(now_ms);
            alert.snoozed_until_ms = None;
            self.push_history(alert);
        }
    }

    fn ensure_system(&mut self, now_ms: i64, reason: &str) {
        if let Some(entry) = self.active.get_mut(SYSTEM_KEY) {
            if entry.alert.detail != reason {
                entry.alert.detail = reason.to_owned();
            }
            return;
        }
        self.seq = self.seq.saturating_add(1);
        let alert = Alert {
            id: format!("{}-{}", SYSTEM_KEY, self.seq),
            rule_id: SYSTEM_KEY.to_owned(),
            title: crate::i18n::t("Telemetry out of date", "Telemetria non aggiornata").to_owned(),
            detail: reason.to_owned(),
            severity: "warning".to_owned(),
            status: "active".to_owned(),
            created_at_ms: now_ms,
            resolved_at_ms: None,
            ack_at_ms: None,
            snoozed_until_ms: None,
            notify_seq: 1,
            notify: NotifyConfig {
                sound: true,
                vibration: true,
                tts: false,
                repeat_audio: false,
            },
            tts_text: crate::i18n::t("Telemetry out of date", "Telemetria non aggiornata").to_owned(),
            system: true,
        };
        self.active.insert(
            SYSTEM_KEY.to_owned(),
            ActiveEntry {
                alert,
                reminder_interval_ms: None,
                next_reminder_at_ms: None,
            },
        );
    }

    fn clear_system(&mut self, now_ms: i64) {
        let Some(entry) = self.active.remove(SYSTEM_KEY) else {
            return;
        };
        let mut alert = entry.alert;
        alert.status = "resolved".to_owned();
        alert.resolved_at_ms = Some(now_ms);
        alert.snoozed_until_ms = None;
        self.push_history(alert);

        self.restored_seq = self.restored_seq.saturating_add(1);
        let info = Alert {
            id: format!("system.restored-{}", self.restored_seq),
            rule_id: "system.restored".to_owned(),
            title: crate::i18n::t("Telemetry restored", "Telemetria ristabilita").to_owned(),
            detail: crate::i18n::t("Data updated again · alarms re-enabled", "Dati di nuovo aggiornati · allarmi riattivati").to_owned(),
            severity: "info".to_owned(),
            status: "resolved".to_owned(),
            created_at_ms: now_ms,
            resolved_at_ms: Some(now_ms),
            ack_at_ms: None,
            snoozed_until_ms: None,
            notify_seq: 0,
            notify: NotifyConfig {
                sound: false,
                vibration: false,
                tts: false,
                repeat_audio: false,
            },
            tts_text: String::new(),
            system: true,
        };
        self.push_history(info);
    }

    /// Handles snooze expiry and reminders. When `include_rules` is false, rule reminders are
    /// paused; the system alert is always maintained.
    fn maintain(&mut self, now_ms: i64, include_rules: bool) {
        for entry in self.active.values_mut() {
            if !include_rules && !entry.alert.system {
                continue;
            }
            if entry.alert.status == "acknowledged" {
                entry.next_reminder_at_ms = None;
                continue;
            }
            if let Some(until) = entry.alert.snoozed_until_ms {
                if now_ms >= until {
                    entry.alert.snoozed_until_ms = None;
                    entry.alert.notify_seq = entry.alert.notify_seq.saturating_add(1);
                    entry.next_reminder_at_ms = entry.reminder_interval_ms.map(|iv| now_ms + iv);
                }
                continue;
            }
            if let Some(due) = entry.next_reminder_at_ms {
                if now_ms >= due {
                    entry.alert.notify_seq = entry.alert.notify_seq.saturating_add(1);
                    entry.next_reminder_at_ms = entry.reminder_interval_ms.map(|iv| now_ms + iv);
                }
            }
        }
    }

    fn push_history(&mut self, alert: Alert) {
        self.history.push_front(alert);
        while self.history.len() > HISTORY_LIMIT {
            self.history.pop_back();
        }
    }
}

fn reminder_interval(rule: &RuleConfig) -> Option<i64> {
    if rule.notify.repeat_audio && rule.reminder_secs > 0 {
        Some((rule.reminder_secs as i64).saturating_mul(1000))
    } else {
        None
    }
}

fn severity_rank(severity: &str) -> u8 {
    match severity {
        "critical" => 0,
        "warning" => 1,
        _ => 2,
    }
}

/// Active rule contexts for the current snapshot. Menu/front-end/loading and an unknown game
/// state never match any rule.
pub fn current_contexts(snapshot: &Snapshot) -> HashSet<&'static str> {
    let mut out = HashSet::new();
    let game_ok = snapshot
        .game
        .as_ref()
        .map(|g| !g.menu_open && g.state.as_deref() == Some("IN_GAME"))
        .unwrap_or(false);
    if !game_ok {
        return out;
    }

    let landed = snapshot
        .ship
        .as_ref()
        .and_then(|s| s.flight.as_ref())
        .and_then(|f| f.landed);
    let in_flight = landed == Some(false);
    if in_flight {
        out.insert("inFlight");
        let combat = snapshot
            .actor
            .as_ref()
            .map(|a| {
                matches!(
                    a.operator_mode.as_deref(),
                    Some("COMBAT" | "MISSILE" | "TURRET")
                ) || a.crew_role.as_deref() == Some("GUNNER")
            })
            .unwrap_or(false);
        if combat {
            out.insert("combat");
        }
    }
    if landed == Some(true) {
        out.insert("landed");
    }
    let on_foot = snapshot
        .actor
        .as_ref()
        .map(|a| matches!(a.locomotion.as_deref(), Some("ON_FOOT" | "EVA")))
        .unwrap_or(false);
    if on_foot {
        out.insert("onFoot");
    }
    out
}

fn evaluate_rule(rule: &RuleConfig, snapshot: &Snapshot, was_active: bool) -> RuleEval {
    if rule.kind == "threshold" {
        evaluate_threshold(rule, snapshot, was_active)
    } else {
        evaluate_special(rule, snapshot)
    }
}

fn evaluate_threshold(rule: &RuleConfig, snapshot: &Snapshot, was_active: bool) -> RuleEval {
    let value = match rule.id.as_str() {
        "fuel.h2.low" => snapshot
            .ship
            .as_ref()
            .and_then(|s| s.flight.as_ref())
            .and_then(|f| f.instruments.as_ref())
            .map(|i| i.h2_fuel),
        "fuel.qt.low" => snapshot
            .ship
            .as_ref()
            .and_then(|s| s.flight.as_ref())
            .and_then(|f| f.instruments.as_ref())
            .and_then(|i| i.qt_fuel),
        "shield.low" => {
            let Some(ship) = snapshot.ship.as_ref() else {
                return RuleEval::inactive();
            };
            let Some(power) = ship.power.as_ref() else {
                return RuleEval::inactive();
            };
            if !(power.shield_generators && power.shield_emitters) {
                // Powered-off shields are covered by the dedicated "shield.disabled" rule, so the
                // two rules never ring together.
                return RuleEval::inactive();
            }
            ship.shields.as_ref().map(|s| s.level)
        }
        "hull.low" => snapshot.ship.as_ref().and_then(|s| s.health),
        "pilot.oxygen.low" => snapshot
            .actor
            .as_ref()
            .and_then(|a| a.vitals.as_ref())
            .and_then(|v| v.oxygen),
        "pilot.health.low" => snapshot
            .actor
            .as_ref()
            .and_then(|a| a.vitals.as_ref())
            .and_then(|v| v.health),
        _ => None,
    };
    let Some(value) = value.filter(|v| v.is_finite()) else {
        return RuleEval::inactive();
    };
    let warning = rule.warning_threshold.unwrap_or(0.25);
    let critical = rule.critical_threshold.unwrap_or(warning * 0.5).min(warning);
    let hysteresis = rule.hysteresis.unwrap_or(0.0).max(0.0);

    let active = if was_active {
        value <= warning + hysteresis
    } else {
        value <= warning
    };
    if !active {
        return RuleEval::inactive();
    }
    let severity = if value <= critical { "critical" } else { "warning" };
    let pct = (value.clamp(0.0, 1.0) * 100.0).round() as i32;
    let (title, detail, tts) = threshold_copy(&rule.id, pct, severity, warning, critical);
    RuleEval::active(severity, title, detail, tts)
}

fn threshold_copy(id: &str, pct: i32, severity: &str, warning: f32, critical: f32) -> (String, String, String) {
    let w = (warning * 100.0).round() as i32;
    let c = (critical * 100.0).round() as i32;
    let is_crit = severity == "critical";
    match id {
        "fuel.h2.low" => (
            format!("H2 {pct}%"),
            if is_crit {
                crate::lfmt!("Hydrogen fuel critical · below {}%", "Carburante H2 critico · sotto il {}%", c)
            } else {
                crate::lfmt!("Hydrogen fuel low · warning threshold {}%", "Carburante in esaurimento · soglia di attenzione {}%", w)
            },
            crate::lfmt!("Hydrogen fuel at {} percent", "Carburante H2 al {} percento", pct),
        ),
        "fuel.qt.low" => (
            format!("QT {pct}%"),
            if is_crit {
                crate::lfmt!("Quantum fuel critical · below {}%", "Carburante quantico critico · sotto il {}%", c)
            } else {
                crate::lfmt!("Quantum fuel low · warning threshold {}%", "Carburante quantico basso · soglia di attenzione {}%", w)
            },
            crate::lfmt!("Quantum fuel at {} percent", "Carburante quantico al {} percento", pct),
        ),
        "shield.low" => (
            crate::lfmt!("Shields {}%", "Scudi {}%", pct),
            if is_crit {
                crate::lfmt!("Shields nearly depleted · below {}%", "Scudi quasi azzerati · sotto il {}%", c)
            } else {
                crate::lfmt!("Shields below the {}% warning threshold", "Scudi sotto la soglia di attenzione del {}%", w)
            },
            crate::lfmt!("Shields at {} percent", "Scudi al {} percento", pct),
        ),
        "hull.low" => (
            crate::lfmt!("Hull {}%", "Scafo {}%", pct),
            if is_crit {
                crate::lfmt!("Hull critical · below {}%", "Scafo critico · sotto il {}%", c)
            } else {
                crate::lfmt!("Hull below the {}% warning threshold", "Scafo sotto la soglia di attenzione del {}%", w)
            },
            crate::lfmt!("Hull at {} percent", "Scafo al {} percento", pct),
        ),
        "pilot.oxygen.low" => (
            crate::lfmt!("Oxygen {}%", "Ossigeno {}%", pct),
            if is_crit {
                crate::lfmt!("Oxygen critical · below {}%", "Ossigeno critico · sotto il {}%", c)
            } else {
                crate::lfmt!("Oxygen low · warning threshold {}%", "Ossigeno basso · soglia di attenzione {}%", w)
            },
            crate::lfmt!("Oxygen at {} percent", "Ossigeno al {} percento", pct),
        ),
        "pilot.health.low" => (
            crate::lfmt!("Health {}%", "Salute {}%", pct),
            if is_crit {
                crate::lfmt!("Health critical · below {}%", "Salute critica · sotto il {}%", c)
            } else {
                crate::lfmt!("Health below the {}% warning threshold", "Salute sotto la soglia di attenzione del {}%", w)
            },
            crate::lfmt!("Health at {} percent", "Salute al {} percento", pct),
        ),
        _ => (format!("{pct}%"), String::new(), crate::lfmt!("Value at {} percent", "Valore al {} percento", pct)),
    }
}

fn is_alarm(state: Option<&str>) -> bool {
    matches!(
        state,
        Some("MINOR_FLASHING" | "MINOR_ON" | "MAJOR_FLASHING" | "MAJOR_ON")
    )
}

fn evaluate_special(rule: &RuleConfig, snapshot: &Snapshot) -> RuleEval {
    let severity = if rule.severity == "critical" { "critical" } else { "warning" };
    match rule.id.as_str() {
        "shield.disabled" => {
            let Some(ship) = snapshot.ship.as_ref() else {
                return RuleEval::inactive();
            };
            let Some(power) = ship.power.as_ref() else {
                return RuleEval::inactive();
            };
            // Without a shield controller the game sends no shield block; do not invent an alert
            // for ships that simply have no shields.
            if ship.shields.is_none() {
                return RuleEval::inactive();
            }
            let gen_off = !power.shield_generators;
            let emit_off = !power.shield_emitters;
            if !gen_off && !emit_off {
                return RuleEval::inactive();
            }
            let detail = match (gen_off, emit_off) {
                (true, true) => crate::i18n::t("Generators and emitters off · in flight", "Generatori e emettitori spenti · in volo"),
                (true, false) => crate::i18n::t("Generators off · in flight", "Generatori spenti · in volo"),
                (false, true) => crate::i18n::t("Emitters off · in flight", "Emettitori spenti · in volo"),
                _ => unreachable!(),
            };
            RuleEval::active("critical", crate::i18n::t("Shields disabled", "Scudi disabilitati"), detail, crate::i18n::t("Shields disabled", "Scudi disabilitati"))
        }
        "threat.missile" => {
            let state = snapshot.ship.as_ref().and_then(|s| s.annunciators.as_ref()).and_then(|a| a.misl.as_deref());
            if is_alarm(state) {
                RuleEval::active("critical", crate::i18n::t("Incoming missile", "Missile in arrivo"), crate::i18n::t("MISL annunciator alarm", "Allarme annunciatore MISL"), crate::i18n::t("Incoming missile", "Missile in arrivo"))
            } else {
                RuleEval::inactive()
            }
        }
        "threat.hit" => {
            let state = snapshot.ship.as_ref().and_then(|s| s.annunciators.as_ref()).and_then(|a| a.hit.as_deref());
            if is_alarm(state) {
                RuleEval::active(severity, crate::i18n::t("Under fire", "Impatto subito"), crate::i18n::t("HIT annunciator active · the ship has been hit", "Annunciatore HIT attivo · la nave è stata colpita"), crate::i18n::t("Under fire", "Impatto subito"))
            } else {
                RuleEval::inactive()
            }
        }
        "threat.proximity" => {
            let state = snapshot.ship.as_ref().and_then(|s| s.annunciators.as_ref()).and_then(|a| a.prox.as_deref());
            if is_alarm(state) {
                RuleEval::active(severity, crate::i18n::t("Proximity", "Prossimità"), crate::i18n::t("PROX annunciator active · possible collision", "Annunciatore PROX attivo · possibile collisione"), crate::i18n::t("Proximity", "Prossimità"))
            } else {
                RuleEval::inactive()
            }
        }
        "boost.critical" => {
            let critical = snapshot
                .ship
                .as_ref()
                .and_then(|s| s.flight.as_ref())
                .and_then(|f| f.instruments.as_ref())
                .map(|i| i.boost_critical)
                .unwrap_or(false);
            if critical {
                RuleEval::active(severity, crate::i18n::t("Boost depleted", "Boost esaurito"), crate::i18n::t("Critical boost reserve · recovering", "Riserva di boost critica · recupero in corso"), crate::i18n::t("Boost depleted", "Boost esaurito"))
            } else {
                RuleEval::inactive()
            }
        }
        "systems.off" => {
            let Some(ship) = snapshot.ship.as_ref() else {
                return RuleEval::inactive();
            };
            let mut causes: Vec<&str> = Vec::new();
            if let Some(power) = ship.power.as_ref() {
                if !power.powerplants {
                    causes.push(crate::i18n::t("Reactors off", "Reattori spenti"));
                }
                if !power.engines {
                    causes.push(crate::i18n::t("Engines off", "Motori spenti"));
                }
            }
            if let Some(ifcs) = ship.flight.as_ref().and_then(|f| f.ifcs.as_ref()) {
                if ifcs.core.enabled && !ifcs.core.active {
                    causes.push(crate::i18n::t("IFCS core offline", "Nucleo IFCS offline"));
                }
            }
            if causes.is_empty() {
                RuleEval::inactive()
            } else {
                RuleEval::active(severity, crate::i18n::t("Propulsion offline", "Propulsione offline"), causes.join(" · "), crate::i18n::t("Propulsion offline", "Propulsione offline"))
            }
        }
        "combat.weapons_not_ready" => {
            let Some(weapons) = snapshot.weapons.as_ref() else {
                return RuleEval::inactive();
            };
            let total = weapons.items.len();
            let ready = weapons.items.iter().filter(|w| w.ready_to_fire).count();
            if total > 0 && ready == 0 {
                RuleEval::active(
                    severity,
                    crate::i18n::t("Weapons not ready", "Armi non pronte"),
                    crate::lfmt!("0 / {} weapons ready · Combat mode", "0 / {} armi pronte · modalità Combat", total),
                    crate::i18n::t("Weapons not ready", "Armi non pronte"),
                )
            } else {
                RuleEval::inactive()
            }
        }
        "combat.countermeasures_empty" => {
            let Some(weapons) = snapshot.weapons.as_ref() else {
                return RuleEval::inactive();
            };
            let mut empty: Vec<&str> = Vec::new();
            if weapons.decoy == Some(0) {
                empty.push(crate::i18n::t("Decoys depleted", "Decoy esauriti"));
            }
            if weapons.noise == Some(0) {
                empty.push(crate::i18n::t("Noise depleted", "Noise esauriti"));
            }
            if empty.is_empty() {
                RuleEval::inactive()
            } else {
                RuleEval::active(severity, crate::i18n::t("Countermeasures depleted", "Contromisure esaurite"), empty.join(" · "), crate::i18n::t("Countermeasures depleted", "Contromisure esaurite"))
            }
        }
        _ => RuleEval::inactive(),
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::model::*;
    use crate::rules::default_rules;

    fn engine() -> AlertEngine {
        AlertEngine::new(default_rules())
    }

    fn snapshot_with_ship() -> Snapshot {
        let mut s = Snapshot {
            v: PROTOCOL_VERSION,
            ts_ms: 0,
            game: Some(GameInfo {
                state: Some("IN_GAME".into()),
                menu_open: false,
                mode: Some("SC_Default".into()),
            }),
            ship: Some(ShipInfo {
                name: Some("Test Ship".into()),
                lights_enabled: true,
                shields: Some(ShieldsInfo {
                    level: 1.0,
                    faces: vec![1.0, 1.0, 1.0, 1.0],
                }),
                power: Some(PowerInfo {
                    powerplants: true,
                    engines: true,
                    weapons: true,
                    coolers: true,
                    life_support: true,
                    gravity_generators: true,
                    sensors: true,
                    shield_generators: true,
                    shield_emitters: true,
                }),
                flight: Some(FlightInfo {
                    landed: Some(false),
                    ifcs: Some(IfcsInfo {
                        core: AvailabilityInfo {
                            enabled: true,
                            active: true,
                        },
                        ..Default::default()
                    }),
                    instruments: Some(InstrumentsInfo {
                        speed_kmh: 400.0,
                        h2_fuel: 0.5,
                        qt_fuel: Some(0.5),
                        boost_reserves: 0.8,
                        boost_output: 0.0,
                        boost_engaged: false,
                        boost_critical: false,
                        g_current: Some(1.0),
                        g_max: Some(1.0),
                        altitude_m: None,
                        radar_altitude_m: 0.0,
                        vertical_speed_ms: 0.0,
                        atmo_density: 0.0,
                        heading_deg: 0.0,
                    }),
                    ..Default::default()
                }),
                ..Default::default()
            }),
            actor: Some(ActorInfo {
                locomotion: Some("SEATED".into()),
                crew_role: Some("PILOT".into()),
                operator_mode: Some("FLIGHT".into()),
                ..Default::default()
            }),
            ..Default::default()
        };
        s.alerts = AlertsInfo::default();
        s
    }

    fn set_h2(s: &mut Snapshot, value: f32) {
        s.ship.as_mut().unwrap().flight.as_mut().unwrap().instruments.as_mut().unwrap().h2_fuel = value;
    }

    #[test]
    fn h2_alert_debounces_and_uses_hysteresis() {
        let mut e = engine();
        let mut s = snapshot_with_ship();
        set_h2(&mut s, 0.18);
        e.tick(1_000, &s);
        assert_eq!(e.active_count(), 0, "still inside the 1000 ms enter delay");
        e.tick(1_999, &s);
        assert_eq!(e.active_count(), 0);
        e.tick(2_000, &s);
        let a = e.alerts();
        assert_eq!(a.active.len(), 1);
        assert_eq!(a.active[0].rule_id, "fuel.h2.low");
        assert_eq!(a.active[0].severity, "warning");
        assert_eq!(a.active[0].title, "H2 18%");
        assert_eq!(a.active[0].notify_seq, 1);

        // Above the warning threshold but below warning + hysteresis: still active.
        set_h2(&mut s, 0.28);
        e.tick(3_000, &s);
        assert_eq!(e.active_count(), 1);
        // Above warning + hysteresis: resolves and goes to history.
        set_h2(&mut s, 0.31);
        e.tick(4_000, &s);
        assert_eq!(e.active_count(), 0);
        let a = e.alerts();
        assert_eq!(a.history[0].rule_id, "fuel.h2.low");
        assert_eq!(a.history[0].status, "resolved");
    }

    #[test]
    fn missing_values_never_raise_alerts() {
        let mut e = engine();
        let mut s = snapshot_with_ship();
        s.ship.as_mut().unwrap().flight.as_mut().unwrap().instruments = None;
        s.ship.as_mut().unwrap().health = None;
        s.ship.as_mut().unwrap().shields = None;
        e.tick(1_000, &s);
        e.tick(5_000, &s);
        assert_eq!(e.active_count(), 0);
    }

    #[test]
    fn shield_disabled_is_suppressed_when_landed_and_resolves_when_powered() {
        let mut e = engine();
        let mut s = snapshot_with_ship();
        let power = s.ship.as_mut().unwrap().power.as_mut().unwrap();
        power.shield_generators = false;
        power.shield_emitters = false;
        e.tick(0, &s);
        e.tick(1_000, &s);
        let a = e.alerts();
        assert_eq!(a.active.len(), 1);
        assert_eq!(a.active[0].rule_id, "shield.disabled");
        assert_eq!(a.active[0].severity, "critical");
        assert!(a.active[0].detail.contains("Generators and emitters"));

        // Landed: context no longer matches, the alert resolves.
        s.ship.as_mut().unwrap().flight.as_mut().unwrap().landed = Some(true);
        e.tick(2_000, &s);
        assert_eq!(e.active_count(), 0);

        // Back in flight, but now powered: no new alert.
        s.ship.as_mut().unwrap().flight.as_mut().unwrap().landed = Some(false);
        let power = s.ship.as_mut().unwrap().power.as_mut().unwrap();
        power.shield_generators = true;
        power.shield_emitters = true;
        e.tick(3_000, &s);
        e.tick(4_500, &s);
        assert_eq!(e.active_count(), 0);
    }

    #[test]
    fn ack_stops_reminders_and_escalation_rearms_the_alert() {
        let mut e = engine();
        let mut s = snapshot_with_ship();
        set_h2(&mut s, 0.20);
        e.tick(0, &s);
        e.tick(1_000, &s);
        let id = e.alerts().active[0].id.clone();
        assert!(e.ack(&id, 1_100));
        assert_eq!(e.alerts().active[0].status, "acknowledged");
        assert_eq!(e.alerts().active[0].notify_seq, 1);

        // After the reminder interval, an acknowledged alert does not notify again.
        e.tick(121_000, &s);
        assert_eq!(e.alerts().active[0].notify_seq, 1);

        // Dropping below the critical threshold re-arms and bumps notify_seq.
        set_h2(&mut s, 0.07);
        e.tick(122_000, &s);
        let a = e.alerts();
        assert_eq!(a.active[0].severity, "critical");
        assert_eq!(a.active[0].status, "active");
        assert_eq!(a.active[0].ack_at_ms, None);
        assert_eq!(a.active[0].notify_seq, 2);
        assert_eq!(a.active[0].title, "H2 7%");
    }

    #[test]
    fn reminders_repeat_only_before_ack() {
        let mut e = engine();
        let mut s = snapshot_with_ship();
        set_h2(&mut s, 0.18);
        e.tick(0, &s);
        e.tick(1_000, &s);
        assert_eq!(e.alerts().active[0].notify_seq, 1);
        e.tick(121_000, &s);
        assert_eq!(e.alerts().active[0].notify_seq, 2);
        e.tick(241_000, &s);
        assert_eq!(e.alerts().active[0].notify_seq, 3);
    }

    #[test]
    fn snooze_hides_notifications_until_it_expires() {
        let mut e = engine();
        let mut s = snapshot_with_ship();
        set_h2(&mut s, 0.18);
        e.tick(0, &s);
        e.tick(1_000, &s);
        let id = e.alerts().active[0].id.clone();
        assert!(e.snooze(&id, 2, 1_100));
        let a = e.alerts();
        assert_eq!(a.active[0].snoozed_until_ms, Some(121_100));
        assert_eq!(a.active[0].notify_seq, 1);
        e.tick(121_000, &s);
        assert_eq!(e.alerts().active[0].notify_seq, 1);
        e.tick(121_200, &s);
        let a = e.alerts();
        assert_eq!(a.active[0].snoozed_until_ms, None);
        assert_eq!(a.active[0].notify_seq, 2);
    }

    #[test]
    fn stale_suspends_rules_and_creates_a_system_alert() {
        let mut e = engine();
        let mut s = snapshot_with_ship();
        set_h2(&mut s, 0.18);
        e.tick(0, &s);
        // Pending alert is cleared by stale telemetry and must not fire on the next fresh tick.
        e.set_stale(500, "Gioco non raggiungibile");
        let a = e.alerts();
        assert_eq!(a.active.len(), 1);
        assert!(a.active[0].system);
        assert_eq!(a.active[0].rule_id, "system.link");
        e.tick(900, &s);
        assert_eq!(e.active_count(), 0, "enter delay restarts after a fresh tick");
        assert!(e.alerts().history.iter().any(|h| h.rule_id == "system.restored"));
        assert!(e.alerts().history.iter().any(|h| h.rule_id == "system.link"));
        e.tick(1_900, &s);
        assert!(e.alerts().active.iter().any(|h| h.rule_id == "fuel.h2.low"));
    }

    #[test]
    fn menu_suppresses_all_rule_contexts() {
        let mut e = engine();
        let mut s = snapshot_with_ship();
        set_h2(&mut s, 0.18);
        s.game.as_mut().unwrap().menu_open = true;
        for t in [0, 1_000, 2_000, 3_000] {
            e.tick(t, &s);
        }
        assert_eq!(e.active_count(), 0);
    }

    #[test]
    fn combat_rules_use_combat_context_and_handle_missing_countermeasures() {
        let mut e = engine();
        let mut s = snapshot_with_ship();
        s.actor.as_mut().unwrap().operator_mode = Some("COMBAT".into());
        s.weapons = Some(WeaponsInfo {
            preset_name: "All Weapons".into(),
            items: vec![WeaponItemInfo {
                name: "Gun".into(),
                is_powered: true,
                ready_to_fire: false,
                contained_in_preset: true,
            }],
            decoy: Some(0),
            noise: None,
            ..Default::default()
        });
        for t in [0, 1_000, 1_500, 2_000] {
            e.tick(t, &s);
        }
        let a = e.alerts();
        let ids: Vec<&str> = a.active.iter().map(|x| x.rule_id.as_str()).collect();
        assert!(ids.contains(&"combat.weapons_not_ready"));
        assert!(ids.contains(&"combat.countermeasures_empty"));
        // noise == None is unknown, not zero: detail must mention only decoy.
        let cm = a.active.iter().find(|x| x.rule_id == "combat.countermeasures_empty").unwrap();
        assert_eq!(cm.detail, "Decoys depleted");
    }

    #[test]
    fn update_rule_is_sanitized_and_unknown_rules_are_rejected() {
        let mut e = engine();
        let mut r = e.rules().iter().find(|r| r.id == "fuel.h2.low").unwrap().clone();
        r.warning_threshold = Some(0.4);
        r.critical_threshold = Some(0.2);
        r.contexts = vec!["inFlight".into(), "nope".into()];
        let saved = e.update_rule(&r).unwrap();
        assert_eq!(saved.warning_threshold, Some(0.4));
        assert_eq!(saved.contexts, vec!["inFlight"]);
        r.id = "nope".into();
        assert!(e.update_rule(&r).is_err());
    }
}

