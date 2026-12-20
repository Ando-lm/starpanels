//! LAN WebSocket/TLS endpoint for the tablet and the loopback-only admin dashboard.

use std::collections::HashMap;
use std::net::SocketAddr;
use std::sync::atomic::{AtomicU64, Ordering};
use std::sync::{Arc, Mutex, RwLock};
use std::time::Duration;

use axum::extract::State;
use axum::http::StatusCode;
use axum::response::{Html, IntoResponse, Response};
use axum::routing::{get, post};
use axum::{Json, Router};
use futures_util::{SinkExt, StreamExt};
use sc_telemetry_client::Passphrase;
use serde::Deserialize;
use serde_json::{json, Value};
use tokio::net::{TcpListener, TcpStream};
use tokio::sync::mpsc::{self, UnboundedReceiver, UnboundedSender};
use tokio::time::timeout;
use tokio_rustls::TlsAcceptor;
use tokio_tungstenite::tungstenite::Message;
use tokio_tungstenite::accept_async_with_config;
use tokio_tungstenite::tungstenite::protocol::WebSocketConfig;

use crate::config::{now_ms, ConfigStore, DeviceRecord};
use crate::secrets::SecretStore;
use crate::protocol::{
    build_invite_url, catalog_json, error_json, local_ipv4_addresses, qr_svg, snapshot_json, welcome_json,
    ClientMessage, EngineEvent,
};

const WS_MAX_MESSAGE: usize = 64 * 1024;
const HELLO_TIMEOUT: Duration = Duration::from_secs(10);

#[derive(Clone, Debug, Default, serde::Serialize)]
#[serde(rename_all = "camelCase")]
pub struct GameAdminStatus {
    /// demo | awaiting_passphrase | connecting | connected | disconnected | unauthenticated
    pub phase: String,
    pub connected: bool,
    pub streaming: bool,
    pub detail: Option<String>,
    pub frames: u64,
    pub last_frame_age_ms: Option<u64>,
    pub actions: usize,
    pub ship: Option<String>,
    pub alerts_active: usize,
    pub alerts_critical: usize,
    pub alerts_warning: usize,
    /// Power/repair/radar-related allowlist entries exposed by the running game build (capability probe).
    pub probe_actions: Vec<String>,
    pub demo: bool,
}

struct ClientEntry {
    device_id: String,
    #[allow(dead_code)]
    device_name: String,
    tx: UnboundedSender<Message>,
}

pub struct Shared {
    pub config: Arc<ConfigStore>,
    pub tls_fingerprint: String,
    pub host_name: String,
    pub demo: bool,
    pub advertise_host: String,
    pub ws_port: u16,
    pub admin_port: u16,
    pub game_addr: String,
    pub engine_tx: UnboundedSender<EngineEvent>,
    pub secrets: Arc<SecretStore>,
    game: RwLock<GameAdminStatus>,
    clients: Mutex<HashMap<u64, ClientEntry>>,
    next_client_id: AtomicU64,
}

impl Shared {
    #[allow(clippy::too_many_arguments)]
    pub fn new(
        config: Arc<ConfigStore>,
        tls_fingerprint: String,
        host_name: String,
        demo: bool,
        advertise_host: String,
        ws_port: u16,
        admin_port: u16,
        game_addr: String,
        secrets: Arc<SecretStore>,
    ) -> (Arc<Self>, UnboundedReceiver<EngineEvent>) {
        let (engine_tx, engine_rx) = mpsc::unbounded_channel();
        let shared = Arc::new(Self {
            config,
            tls_fingerprint,
            host_name,
            demo,
            advertise_host,
            ws_port,
            admin_port,
            game_addr,
            engine_tx,
            secrets,
            game: RwLock::new(GameAdminStatus {
                phase: if demo { "demo" } else { "awaiting_passphrase" }.to_owned(),
                demo,
                ..Default::default()
            }),
            clients: Mutex::new(HashMap::new()),
            next_client_id: AtomicU64::new(1),
        });
        (shared, engine_rx)
    }

    pub fn set_game_status(&self, status: GameAdminStatus) {
        if let Ok(mut guard) = self.game.write() {
            *guard = status;
        }
    }

    pub fn game_status(&self) -> GameAdminStatus {
        self.game.read().map(|g| g.clone()).unwrap_or_default()
    }

    pub fn invite_url(&self) -> String {
        build_invite_url(
            &self.advertise_host,
            self.ws_port,
            &self.tls_fingerprint,
            &self.config.pairing_code(),
            self.demo,
        )
    }

    pub fn connected_device_ids(&self) -> Vec<String> {
        let Ok(clients) = self.clients.lock() else {
            return Vec::new();
        };
        let mut ids: Vec<String> = clients.values().map(|c| c.device_id.clone()).collect();
        ids.sort();
        ids.dedup();
        ids
    }

    fn add_client(&self, client_id: u64, device: &DeviceRecord) -> UnboundedReceiver<Message> {
        let (tx, rx) = mpsc::unbounded_channel();
        if let Ok(mut clients) = self.clients.lock() {
            clients.insert(
                client_id,
                ClientEntry {
                    device_id: device.id.clone(),
                    device_name: device.name.clone(),
                    tx,
                },
            );
        }
        rx
    }

    fn remove_client(&self, client_id: u64) {
        if let Ok(mut clients) = self.clients.lock() {
            clients.remove(&client_id);
        }
    }

    pub fn send_to_client(&self, client_id: u64, text: &str) {
        let Ok(clients) = self.clients.lock() else {
            return;
        };
        if let Some(entry) = clients.get(&client_id) {
            let _ = entry.tx.send(Message::Text(text.to_owned().into()));
        }
    }

    /// Sends one text frame to every authenticated tablet. Closed channels are dropped lazily.
    pub fn broadcast_text(&self, text: &str) {
        let Ok(mut clients) = self.clients.lock() else {
            return;
        };
        let msg = Message::Text(text.to_owned().into());
        clients.retain(|_, entry| entry.tx.send(msg.clone()).is_ok());
    }

    fn kick_device(&self, device_id: &str) {
        let Ok(mut clients) = self.clients.lock() else {
            return;
        };
        clients.retain(|_, entry| {
            if entry.device_id == device_id {
                let _ = entry.tx.send(Message::Close(None));
                false
            } else {
                true
            }
        });
    }
}

pub async fn run_ws_server(listener: TcpListener, tls: TlsAcceptor, shared: Arc<Shared>) -> anyhow::Result<()> {
    loop {
        let (stream, peer) = match listener.accept().await {
            Ok(v) => v,
            Err(err) => {
                tracing::warn!("accept WebSocket fallito: {err}");
                tokio::time::sleep(Duration::from_millis(250)).await;
                continue;
            }
        };
        let _ = stream.set_nodelay(true);
        let tls = tls.clone();
        let shared = Arc::clone(&shared);
        tokio::spawn(async move {
            if let Err(err) = handle_ws_connection(stream, peer, tls, shared).await {
                tracing::debug!(peer = %peer, "connessione tablet terminata: {err}");
            }
        });
    }
}

async fn send_and_close(
    ws: &mut tokio_tungstenite::WebSocketStream<tokio_rustls::server::TlsStream<TcpStream>>,
    code: &str,
    message: &str,
) {
    let _ = ws.send(Message::Text(error_json(code, message).into())).await;
    let _ = ws.close(None).await;
}

async fn handle_ws_connection(stream: TcpStream, peer: SocketAddr, tls: TlsAcceptor, shared: Arc<Shared>) -> anyhow::Result<()> {
    let tls_stream = match timeout(Duration::from_secs(5), tls.accept(stream)).await {
        Ok(Ok(s)) => s,
        Ok(Err(err)) => {
            tracing::debug!(peer = %peer, "handshake TLS rifiutato: {err}");
            return Ok(());
        }
        Err(_) => {
            tracing::debug!(peer = %peer, "handshake TLS scaduto");
            return Ok(());
        }
    };
    let config = WebSocketConfig::default()
        .max_message_size(Some(WS_MAX_MESSAGE))
        .max_frame_size(Some(WS_MAX_MESSAGE));
    let mut ws = accept_async_with_config(tls_stream, Some(config)).await?;

    // ---- first frame: hello (with pairing code or stored token) ----
    let first = match timeout(HELLO_TIMEOUT, ws.next()).await {
        Ok(Some(Ok(Message::Text(text)))) => text.as_str().to_owned(),
        _ => {
            send_and_close(&mut ws, "HELLO_TIMEOUT", crate::i18n::t("No pairing message received", "Nessun messaggio di abbinamento ricevuto")).await;
            return Ok(());
        }
    };
    let hello = match serde_json::from_str::<ClientMessage>(&first) {
        Ok(ClientMessage::Hello {
            protocol,
            device_name,
            pairing_code,
            token,
        }) => (protocol, device_name, pairing_code, token),
        Ok(_) => {
            send_and_close(&mut ws, "HELLO_REQUIRED", crate::i18n::t("The first message must be hello", "Il primo messaggio deve essere hello")).await;
            return Ok(());
        }
        Err(_) => {
            send_and_close(&mut ws, "BAD_MESSAGE", crate::i18n::t("Invalid pairing message", "Messaggio di abbinamento non valido")).await;
            return Ok(());
        }
    };
    let (protocol, device_name, pairing_code, token) = hello;
    if protocol != Some(crate::model::PROTOCOL_VERSION) {
        send_and_close(&mut ws, "PROTOCOL_UNSUPPORTED", crate::i18n::t("Protocol version not supported: update the app", "Versione del protocollo non supportata: aggiorna l'app")).await;
        return Ok(());
    }

    let now = now_ms();
    let (device, raw_token) = if let Some(token) = token.as_deref().map(str::trim).filter(|t| !t.is_empty()) {
        match shared.config.authenticate_token(token, now) {
            Some(device) => (device, None),
            None => {
                send_and_close(
                    &mut ws,
                    "UNAUTHORIZED",
                    crate::i18n::t("Pairing is no longer valid: pair again with the Host QR code", "Abbinamento non più valido: esegui un nuovo abbinamento con il QR dell'Host"),
                )
                .await;
                return Ok(());
            }
        }
    } else if let Some(code) = pairing_code.as_deref().map(str::trim).filter(|c| !c.is_empty()) {
        match shared.config.pair(code, &device_name, now) {
            Ok((device, token)) => (device, Some(token)),
            Err(message) => {
                send_and_close(&mut ws, "PAIRING_REJECTED", &message).await;
                return Ok(());
            }
        }
    } else {
        send_and_close(&mut ws, "PAIRING_REQUIRED", crate::i18n::t("A pairing code or an existing token is required", "Serve un codice di abbinamento o un token già associato")).await;
        return Ok(());
    };

    let client_id = shared.next_client_id.fetch_add(1, Ordering::Relaxed);
    let (mut sink, mut stream) = ws.split();
    let mut rx = shared.add_client(client_id, &device);
    let device_id = device.id.clone();
    tracing::info!(peer = %peer, device = %device.name, "tablet abbinato");

    let welcome = welcome_json(
        raw_token.as_deref(),
        &device_id,
        &shared.host_name,
        shared.demo,
        shared.config.read_only(),
    );
    shared.send_to_client(client_id, &welcome);
    let _ = shared.engine_tx.send(EngineEvent::ClientReady { client_id });

    let writer = tokio::spawn(async move {
        while let Some(msg) = rx.recv().await {
            let is_close = matches!(msg, Message::Close(_));
            if sink.send(msg).await.is_err() {
                break;
            }
            if is_close {
                break;
            }
        }
        let _ = sink.close().await;
    });

    // ---- authenticated message loop ----
    while let Some(next) = stream.next().await {
        let Ok(message) = next else {
            break;
        };
        match message {
            Message::Text(text) => {
                if text.len() > WS_MAX_MESSAGE {
                    shared.send_to_client(client_id, &error_json("BAD_MESSAGE", crate::i18n::t("Message too large", "Messaggio troppo grande")));
                    continue;
                }
                match serde_json::from_str::<ClientMessage>(text.as_str()) {
                    Ok(ClientMessage::Command {
                        request_id,
                        action,
                        hold_ms,
                    }) => {
                        let action = action.trim().to_owned();
                        if action.is_empty() || action.len() > 128 {
                            shared.send_to_client(client_id, &error_json("BAD_MESSAGE", crate::i18n::t("Invalid action", "Azione non valida")));
                            continue;
                        }
                        let request_id = normalize_request_id(request_id, "cmd");
                        let _ = shared.engine_tx.send(EngineEvent::Command {
                            request_id,
                            action,
                            hold_ms,
                        });
                    }
                    Ok(ClientMessage::Ack { alert_id }) => {
                        if !alert_id.is_empty() && alert_id.len() <= 128 {
                            let _ = shared.engine_tx.send(EngineEvent::Ack { alert_id });
                        }
                    }
                    Ok(ClientMessage::Snooze { alert_id, minutes }) => {
                        if !alert_id.is_empty() && alert_id.len() <= 128 {
                            let _ = shared.engine_tx.send(EngineEvent::Snooze {
                                alert_id,
                                minutes: minutes.clamp(1, 60),
                            });
                        }
                    }
                    Ok(ClientMessage::UpdateRule { request_id, rule }) => {
                        let request_id = normalize_request_id(request_id, "rule");
                        let _ = shared.engine_tx.send(EngineEvent::UpdateRule { request_id, rule });
                    }
                    Ok(ClientMessage::Hello { .. }) => {
                        shared.send_to_client(client_id, &error_json("BAD_MESSAGE", crate::i18n::t("Session already authenticated", "Sessione già autenticata")));
                    }
                    Err(_) => {
                        shared.send_to_client(client_id, &error_json("BAD_MESSAGE", crate::i18n::t("Invalid message", "Messaggio non valido")));
                    }
                }
            }
            Message::Close(_) => break,
            // Ping/Pong are handled by tungstenite; binary frames are not part of the protocol.
            _ => {}
        }
    }

    shared.remove_client(client_id);
    writer.abort();
    tracing::info!(peer = %peer, device_id = %device_id, "tablet disconnesso");
    Ok(())
}

fn normalize_request_id(request_id: String, prefix: &str) -> String {
    let trimmed = request_id.trim();
    if trimmed.is_empty() {
        format!("{prefix}-{}", now_ms())
    } else {
        trimmed.chars().take(80).collect()
    }
}

// ---------------------------------------------------------------------------------------------
// Local admin dashboard (bound to 127.0.0.1 only)
// ---------------------------------------------------------------------------------------------

pub fn admin_router(shared: Arc<Shared>) -> Router {
    Router::new()
        .route("/", get(admin_index))
        .route("/api/status", get(api_status))
        .route("/api/connect", post(api_connect))
        .route("/api/readonly", post(api_readonly))
        .route("/api/pairing/rotate", post(api_rotate_pairing))
        .route("/api/devices/revoke", post(api_revoke_device))
        .route("/api/passphrase/forget", post(api_forget_passphrase))
        .with_state(shared)
}

async fn admin_index() -> Html<&'static str> {
    if crate::i18n::italian() {
        Html(include_str!("../admin/index.html"))
    } else {
        Html(include_str!("../admin/index.en.html"))
    }
}

async fn api_status(State(shared): State<Arc<Shared>>) -> Json<Value> {
    let connected = shared.connected_device_ids();
    let cfg = shared.config.public(&connected);
    let invite = shared.invite_url();
    let qr = qr_svg(&invite).unwrap_or_default();
    let game = shared.game_status();
    Json(json!({
        "ok": true,
        "version": env!("CARGO_PKG_VERSION"),
        "hostName": shared.host_name,
        "demo": shared.demo,
        "mode": if shared.demo { "demo" } else { "live" },
        "adminPort": shared.admin_port,
        "wsPort": shared.ws_port,
        "gameAddr": shared.game_addr,
        "advertiseHost": shared.advertise_host,
        "fingerprint": shared.tls_fingerprint,
        "inviteUrl": invite,
        "qrSvg": qr,
        "pairingCode": cfg.pairing_code,
        "readOnly": cfg.read_only,
        "dataDir": cfg.data_dir,
        "addresses": local_ipv4_addresses(),
        "game": game,
        "devices": cfg.devices,
        "passphraseSaved": shared.secrets.has(),
        "rememberPassphrase": shared.secrets.enabled(),
    }))
}

#[derive(Deserialize)]
#[serde(rename_all = "camelCase")]
struct ConnectRequest {
    #[serde(default)]
    passphrase: String,
}

async fn api_connect(State(shared): State<Arc<Shared>>, Json(req): Json<ConnectRequest>) -> Response {
    if shared.demo {
        return json_error(StatusCode::BAD_REQUEST, crate::i18n::t("The Host is in demo mode: restart it without --demo to connect the game.", "L'Host è in modalità demo: riavvialo senza --demo per collegare il gioco."));
    }
    let trimmed = req.passphrase.trim();
    if trimmed.is_empty() {
        return json_error(StatusCode::BAD_REQUEST, crate::i18n::t("Enter the passphrase copied from Options > Comms, FOIP, VR & Head Tracking.", "Inserisci la passphrase copiata da Options > Comms, FOIP, VR & Head Tracking."));
    }
    match Passphrase::parse(trimmed) {
        Ok(Some(_)) => {}
        Ok(None) => return json_error(StatusCode::BAD_REQUEST, crate::i18n::t("The passphrase is empty.", "La passphrase è vuota.")),
        Err(err) => {
            return json_error(
                StatusCode::BAD_REQUEST,
                &crate::lfmt!("Invalid passphrase: {}. It must be printable ASCII, at most 128 characters.", "Passphrase non valida: {}. Deve essere ASCII stampabile, massimo 128 caratteri.", err),
            )
        }
    }
    if shared
        .engine_tx
        .send(EngineEvent::AdminConnect {
            passphrase: trimmed.to_owned(),
        })
        .is_err()
    {
        return json_error(StatusCode::INTERNAL_SERVER_ERROR, crate::i18n::t("Host engine unavailable.", "Motore dell'Host non disponibile."));
    }
    Json(json!({ "ok": true, "message": crate::i18n::t("Game connection started.", "Connessione al gioco avviata.") })).into_response()
}

#[derive(Deserialize)]
#[serde(rename_all = "camelCase")]
struct ReadOnlyRequest {
    read_only: bool,
}

async fn api_readonly(State(shared): State<Arc<Shared>>, Json(req): Json<ReadOnlyRequest>) -> Response {
    shared.config.set_read_only(req.read_only);
    Json(json!({ "ok": true, "readOnly": req.read_only })).into_response()
}

async fn api_rotate_pairing(State(shared): State<Arc<Shared>>) -> Json<Value> {
    let code = shared.config.rotate_pairing_code();
    Json(json!({ "ok": true, "pairingCode": code }))
}

#[derive(Deserialize)]
#[serde(rename_all = "camelCase")]
struct RevokeRequest {
    device_id: String,
}

async fn api_revoke_device(State(shared): State<Arc<Shared>>, Json(req): Json<RevokeRequest>) -> Response {
    let device_id = req.device_id.trim();
    if device_id.is_empty() {
        return json_error(StatusCode::BAD_REQUEST, crate::i18n::t("missing deviceId", "deviceId mancante"));
    }
    let existed = shared.config.revoke(device_id);
    shared.kick_device(device_id);
    Json(json!({ "ok": true, "revoked": existed })).into_response()
}

async fn api_forget_passphrase(State(shared): State<Arc<Shared>>) -> Json<Value> {
    let _ = shared.engine_tx.send(EngineEvent::ForgetPassphrase);
    Json(json!({ "ok": true }))
}

fn json_error(status: StatusCode, message: &str) -> Response {
    (status, Json(json!({ "ok": false, "error": message }))).into_response()
}

/// Small helper used by tests and the admin UI: JSON message strings.
#[allow(dead_code)]
pub fn snapshot_example() -> String {
    snapshot_json(&crate::model::Snapshot::default())
}

#[allow(dead_code)]
pub fn catalog_example() -> String {
    catalog_json(&crate::model::Catalog::default())
}
