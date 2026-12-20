//! Wire protocol, invite URLs and QR generation shared by the WebSocket server and the admin UI.

use std::net::{IpAddr, Ipv4Addr};

use qrcode::render::svg;
use qrcode::{EcLevel, QrCode};
use serde::Deserialize;
use serde_json::json;

use crate::model::{Catalog, RuleConfig, Snapshot, PROTOCOL_VERSION};

#[derive(Debug, Deserialize)]
#[serde(tag = "type")]
pub enum ClientMessage {
    #[serde(rename = "hello")]
    Hello {
        #[serde(default)]
        protocol: Option<u32>,
        #[serde(default, rename = "deviceName")]
        device_name: String,
        #[serde(default, rename = "pairingCode")]
        pairing_code: Option<String>,
        #[serde(default)]
        token: Option<String>,
    },
    #[serde(rename = "command")]
    Command {
        #[serde(default, rename = "requestId")]
        request_id: String,
        action: String,
        #[serde(default, rename = "holdMs")]
        hold_ms: Option<u32>,
    },
    #[serde(rename = "ack")]
    Ack {
        #[serde(rename = "alertId")]
        alert_id: String,
    },
    #[serde(rename = "snooze")]
    Snooze {
        #[serde(rename = "alertId")]
        alert_id: String,
        #[serde(default = "default_snooze_minutes")]
        minutes: u32,
    },
    #[serde(rename = "updateRule")]
    UpdateRule {
        #[serde(default, rename = "requestId")]
        request_id: String,
        rule: RuleConfig,
    },
}

fn default_snooze_minutes() -> u32 {
    2
}

/// Events consumed by the engine loop. The WebSocket tasks translate tablet messages and the local
/// admin API into these events; the engine remains the single owner of state.
#[derive(Debug)]
pub enum EngineEvent {
    ClientReady {
        client_id: u64,
    },
    Command {
        request_id: String,
        action: String,
        hold_ms: Option<u32>,
    },
    Ack {
        alert_id: String,
    },
    Snooze {
        alert_id: String,
        minutes: u32,
    },
    UpdateRule {
        request_id: String,
        rule: RuleConfig,
    },
    /// Completion of a live-game `TriggerGameAction` RPC, sent back by the async trigger task.
    CommandFinished {
        request_id: String,
        action: String,
        status: String,
        message: Option<String>,
    },
    /// Passphrase typed in the local-only admin UI or loaded from the remembered copy.
    AdminConnect {
        passphrase: String,
    },
    /// Delete the remembered passphrase. An already running game session is left untouched.
    ForgetPassphrase,
}

pub fn welcome_json(token: Option<&str>, device_id: &str, host_name: &str, demo: bool, read_only: bool) -> String {
    json!({
        "type": "welcome",
        "protocol": PROTOCOL_VERSION,
        "token": token,
        "deviceId": device_id,
        "hostName": host_name,
        "demo": demo,
        "readOnly": read_only,
    })
    .to_string()
}

pub fn catalog_json(catalog: &Catalog) -> String {
    json!({ "type": "catalog", "data": catalog }).to_string()
}

pub fn snapshot_json(snapshot: &Snapshot) -> String {
    json!({ "type": "snapshot", "data": snapshot }).to_string()
}

pub fn error_json(code: &str, message: &str) -> String {
    json!({ "type": "error", "code": code, "message": message }).to_string()
}

pub fn command_result_json(request_id: &str, action: &str, status: &str, message: Option<&str>) -> String {
    json!({
        "type": "commandResult",
        "requestId": request_id,
        "action": action,
        "status": status,
        "message": message,
    })
    .to_string()
}

pub fn rule_result_json(request_id: &str, ok: bool, message: Option<&str>) -> String {
    json!({
        "type": "ruleResult",
        "requestId": request_id,
        "ok": ok,
        "message": message,
    })
    .to_string()
}

pub fn build_invite_url(host: &str, port: u16, fingerprint: &str, pairing_code: &str, demo: bool) -> String {
    format!(
        "starpanels://pair?host={}&port={}&fp={}&code={}&demo={}",
        percent_encode(host),
        port,
        fingerprint,
        pairing_code,
        if demo { 1 } else { 0 }
    )
}

pub fn percent_encode(value: &str) -> String {
    let mut out = String::with_capacity(value.len());
    for b in value.bytes() {
        if b.is_ascii_alphanumeric() || matches!(b, b'-' | b'_' | b'.' | b'~') {
            out.push(b as char);
        } else {
            out.push_str(&format!("%{b:02X}"));
        }
    }
    out
}

pub fn qr_svg(text: &str) -> anyhow::Result<String> {
    let code = QrCode::with_error_correction_level(text.as_bytes(), EcLevel::M)?;
    Ok(code
        .render::<svg::Color>()
        .min_dimensions(232, 232)
        .quiet_zone(true)
        .dark_color(svg::Color("#08100f"))
        .light_color(svg::Color("#eef2ea"))
        .build())
}

/// IPv4 LAN candidates, best first. Virtual bridge/VPN interfaces are filtered out when at least
/// one physical private address exists.
pub fn local_ipv4_addresses() -> Vec<String> {
    let Ok(ifaces) = if_addrs::get_if_addrs() else {
        return Vec::new();
    };
    let mut physical: Vec<(u8, String)> = Vec::new();
    let mut other: Vec<(u8, String)> = Vec::new();
    for iface in ifaces {
        let IpAddr::V4(v4) = iface.ip() else {
            continue;
        };
        if v4.is_loopback() || v4.is_link_local() || v4.is_unspecified() || v4.is_broadcast() || v4.is_multicast() {
            continue;
        }
        let name = iface.name.to_ascii_lowercase();
        let virtual_iface = ["docker", "br-", "virbr", "veth", "tun", "tap", "wg", "tailscale", "zt", "podman", "cni", "vmnet", "vboxnet"]
            .iter()
            .any(|p| name.starts_with(p) || name.contains(p));
        let rank = iface_rank(v4, &name);
        let item = (rank, v4.to_string());
        if virtual_iface {
            other.push(item);
        } else {
            physical.push(item);
        }
    }
    let mut chosen = if physical.is_empty() { other } else { physical };
    chosen.sort_by(|a, b| a.0.cmp(&b.0).then_with(|| a.1.cmp(&b.1)));
    let mut out: Vec<String> = Vec::new();
    for (_, ip) in chosen {
        if !out.contains(&ip) {
            out.push(ip);
        }
    }
    out
}

fn iface_rank(ip: Ipv4Addr, iface_name: &str) -> u8 {
    let private = ip.is_private();
    if private && (iface_name.starts_with("wl") || iface_name.starts_with("en") || iface_name.starts_with("eth")) {
        0
    } else if private {
        1
    } else if iface_name.starts_with("wl") || iface_name.starts_with("en") || iface_name.starts_with("eth") {
        2
    } else {
        3
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::model::NotifyConfig;

    #[test]
    fn invite_url_contains_pinned_fingerprint_and_code() {
        let url = build_invite_url("192.168.1.20", 4747, "ab12", "K7M4P9QX", true);
        assert_eq!(url, "starpanels://pair?host=192.168.1.20&port=4747&fp=ab12&code=K7M4P9QX&demo=1");
    }

    #[test]
    fn qr_svg_renders() {
        let svg = qr_svg("starpanels://pair?host=127.0.0.1").unwrap();
        assert!(svg.contains("<svg"));
    }

    #[test]
    fn client_messages_parse_from_the_documented_wire_format() {
        let hello: ClientMessage =
            serde_json::from_str(r#"{"type":"hello","protocol":1,"deviceName":"Tablet","pairingCode":"ABCD2345"}"#).unwrap();
        assert!(matches!(hello, ClientMessage::Hello { protocol: Some(1), .. }));
        let command: ClientMessage =
            serde_json::from_str(r#"{"type":"command","requestId":"r1","action":"v_lights","holdMs":500}"#).unwrap();
        match command {
            ClientMessage::Command {
                request_id,
                action,
                hold_ms,
            } => {
                assert_eq!(request_id, "r1");
                assert_eq!(action, "v_lights");
                assert_eq!(hold_ms, Some(500));
            }
            _ => panic!("wrong variant"),
        }
        let ack: ClientMessage = serde_json::from_str(r#"{"type":"ack","alertId":"a-1"}"#).unwrap();
        assert!(matches!(ack, ClientMessage::Ack { alert_id } if alert_id == "a-1"));
        let snooze: ClientMessage = serde_json::from_str(r#"{"type":"snooze","alertId":"a-1"}"#).unwrap();
        assert!(matches!(snooze, ClientMessage::Snooze { minutes: 2, .. }));
        let rule = RuleConfig {
            id: "fuel.h2.low".into(),
            title: "x".into(),
            description: "x".into(),
            family: "fuel".into(),
            kind: "threshold".into(),
            enabled: true,
            severity: "critical".into(),
            warning_threshold: Some(0.25),
            critical_threshold: Some(0.1),
            hysteresis: Some(0.05),
            value_unit: Some("percent".into()),
            enter_delay_ms: 1000,
            reminder_secs: 120,
            contexts: vec!["inFlight".into()],
            notify: NotifyConfig::default(),
        };
        let text = serde_json::json!({"type":"updateRule","requestId":"rr1","rule": rule}).to_string();
        let parsed: ClientMessage = serde_json::from_str(&text).unwrap();
        assert!(matches!(parsed, ClientMessage::UpdateRule { rule, request_id } if rule.id == "fuel.h2.low" && request_id == "rr1"));
    }

    #[test]
    fn percent_encode_escapes_separators() {
        assert_eq!(percent_encode("a b&c"), "a%20b%26c");
    }
}
