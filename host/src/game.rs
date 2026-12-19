//! Live game session built on the official CIG Rust SDK (`sc-telemetry-client`).
//! One task owns the SDK stream and forwards status, frames, the action allowlist and the RPC link
//! to the engine loop. The passphrase is only ever held by the SDK task and never logged.

use std::time::Duration;

use sc_telemetry_client::stream::{self, GameTask};
use sc_telemetry_client::{ConnectionStatus, Link, Passphrase};
use sc_telemetry_proto::v1::TelemetryStreamResponse;
use tokio::sync::mpsc::UnboundedSender;
use tokio::task::JoinHandle;

use crate::model::ActionInfo;

pub enum LiveEvent {
    Status {
        session_id: u64,
        kind: &'static str,
        last_error: Option<String>,
    },
    Frame {
        session_id: u64,
        frame: Box<TelemetryStreamResponse>,
    },
    Actions {
        session_id: u64,
        actions: Vec<ActionInfo>,
    },
    Link {
        session_id: u64,
        link: Option<Link>,
    },
}

pub struct LiveSession {
    forwarder: JoinHandle<()>,
    game_task: GameTask,
}

impl LiveSession {
    pub fn abort(&self) {
        self.forwarder.abort();
        self.game_task.abort();
    }
}

impl Drop for LiveSession {
    fn drop(&mut self) {
        self.abort();
    }
}

/// Starts the SDK stream task and a forwarder that publishes watch-channel changes to the engine.
/// `after_rejection` should be true when the previous passphrase was refused (the game throttles
/// calls for up to one second after a burst of bad passphrases).
pub fn start_session(
    addr: String,
    passphrase: Passphrase,
    after_rejection: bool,
    session_id: u64,
    tx: UnboundedSender<LiveEvent>,
) -> LiveSession {
    let (senders, mut receivers) = stream::channels();
    let fast_until = Some(tokio::time::Instant::now() + Duration::from_secs(20));
    let game_task = stream::spawn(
        stream::Dial {
            addr,
            passphrase: Some(passphrase),
            after_rejection,
            fast_until,
        },
        senders,
    );

    let forwarder = tokio::spawn(async move {
        let status_tx = tx.clone();
        loop {
            tokio::select! {
                changed = receivers.status.changed() => {
                    if changed.is_err() {
                        break;
                    }
                    let status = receivers.status.borrow_and_update().clone();
                    let (kind, last_error) = match status {
                        ConnectionStatus::Connecting => ("connecting", None),
                        ConnectionStatus::Connected => ("connected", None),
                        ConnectionStatus::Disconnected { last_error } => ("disconnected", last_error),
                        ConnectionStatus::Unauthenticated => ("unauthenticated", None),
                        ConnectionStatus::Stale => ("disconnected", Some("stato non gestito".to_owned())),
                    };
                    let terminal = kind == "unauthenticated";
                    if status_tx.send(LiveEvent::Status { session_id, kind, last_error }).is_err() {
                        break;
                    }
                    if terminal {
                        let _ = status_tx.send(LiveEvent::Link { session_id, link: None });
                        break;
                    }
                }
                changed = receivers.frames.changed() => {
                    if changed.is_err() {
                        break;
                    }
                    let frame = receivers.frames.borrow_and_update().clone();
                    if let Some(frame) = frame {
                        if tx.send(LiveEvent::Frame { session_id, frame: Box::new(frame) }).is_err() {
                            break;
                        }
                    }
                }
                changed = receivers.actions.changed() => {
                    if changed.is_err() {
                        break;
                    }
                    let actions = receivers.actions.borrow_and_update().clone();
                    if let Some(list) = actions {
                        let infos = list
                            .iter()
                            .map(|a| ActionInfo {
                                name: a.action_name.clone(),
                                category: a.category.clone(),
                                holdable: a.holdable,
                            })
                            .collect();
                        if tx.send(LiveEvent::Actions { session_id, actions: infos }).is_err() {
                            break;
                        }
                    }
                }
                changed = receivers.channel.changed() => {
                    if changed.is_err() {
                        break;
                    }
                    let link = receivers.channel.borrow_and_update().clone();
                    if tx.send(LiveEvent::Link { session_id, link }).is_err() {
                        break;
                    }
                }
            }
        }
    });

    LiveSession { forwarder, game_task }
}
