//! Persistent host configuration: pairing code, device token hashes, read-only mode and rule
//! overrides. The game telemetry passphrase is deliberately NOT stored here.

use std::fs;
use std::path::{Path, PathBuf};
use std::sync::Mutex;

use base64::engine::general_purpose::URL_SAFE_NO_PAD;
use base64::Engine;
use rand::distributions::Alphanumeric;
use rand::Rng;
use serde::{Deserialize, Serialize};
use sha2::{Digest, Sha256};

use crate::model::RuleConfig;

const CODE_ALPHABET: &[u8] = b"ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
const CODE_LEN: usize = 8;
const MAX_DEVICES: usize = 16;

#[derive(Clone, Debug, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct DeviceRecord {
    pub id: String,
    pub name: String,
    pub token_sha256: String,
    pub created_at_ms: i64,
    pub last_seen_ms: i64,
}

#[derive(Clone, Debug, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct DevicePublic {
    pub id: String,
    pub name: String,
    pub created_at_ms: i64,
    pub last_seen_ms: i64,
    pub connected: bool,
}

#[derive(Clone, Debug, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
struct StoredConfig {
    #[serde(default)]
    pairing_code: String,
    #[serde(default)]
    devices: Vec<DeviceRecord>,
    #[serde(default)]
    read_only: bool,
    #[serde(default)]
    rules: Vec<RuleConfig>,
}

impl Default for StoredConfig {
    fn default() -> Self {
        Self {
            pairing_code: generate_pairing_code(),
            devices: Vec::new(),
            read_only: false,
            rules: Vec::new(),
        }
    }
}

pub struct ConfigStore {
    path: PathBuf,
    data_dir: PathBuf,
    inner: Mutex<StoredConfig>,
}

#[derive(Clone, Debug, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct ConfigPublic {
    pub pairing_code: String,
    pub read_only: bool,
    pub devices: Vec<DevicePublic>,
    pub data_dir: String,
}

impl ConfigStore {
    pub fn load_or_create(data_dir: &Path) -> anyhow::Result<Self> {
        fs::create_dir_all(data_dir)?;
        let path = data_dir.join("config.json");
        let stored = if path.exists() {
            match fs::read_to_string(&path).ok().and_then(|text| serde_json::from_str::<StoredConfig>(&text).ok()) {
                Some(mut cfg) => {
                    if cfg.pairing_code.len() != CODE_LEN || !cfg.pairing_code.bytes().all(|b| CODE_ALPHABET.contains(&b)) {
                        cfg.pairing_code = generate_pairing_code();
                    }
                    cfg
                }
                None => {
                    let backup = data_dir.join(format!("config.corrupt-{}.json", now_ms()));
                    let _ = fs::rename(&path, backup);
                    StoredConfig::default()
                }
            }
        } else {
            StoredConfig::default()
        };
        let store = Self {
            path,
            data_dir: data_dir.to_path_buf(),
            inner: Mutex::new(stored),
        };
        store.persist()?;
        Ok(store)
    }

    pub fn data_dir(&self) -> &Path {
        &self.data_dir
    }

    pub fn saved_rules(&self) -> Vec<RuleConfig> {
        self.inner.lock().map(|c| c.rules.clone()).unwrap_or_default()
    }

    pub fn save_rules(&self, rules: &[RuleConfig]) {
        if let Ok(mut c) = self.inner.lock() {
            c.rules = rules.to_vec();
            drop(c);
            let _ = self.persist();
        }
    }

    pub fn read_only(&self) -> bool {
        self.inner.lock().map(|c| c.read_only).unwrap_or(false)
    }

    pub fn set_read_only(&self, value: bool) {
        if let Ok(mut c) = self.inner.lock() {
            c.read_only = value;
            drop(c);
            let _ = self.persist();
        }
    }

    pub fn pairing_code(&self) -> String {
        self.inner.lock().map(|c| c.pairing_code.clone()).unwrap_or_default()
    }

    pub fn rotate_pairing_code(&self) -> String {
        let mut code = generate_pairing_code();
        if let Ok(mut c) = self.inner.lock() {
            while c.pairing_code == code {
                code = generate_pairing_code();
            }
            c.pairing_code = code.clone();
            drop(c);
            let _ = self.persist();
        }
        code
    }

    /// Public configuration for the local admin dashboard. Never includes token hashes or tokens.
    pub fn public(&self, connected_ids: &[String]) -> ConfigPublic {
        let c = self.inner.lock().unwrap_or_else(|e| e.into_inner());
        ConfigPublic {
            pairing_code: c.pairing_code.clone(),
            read_only: c.read_only,
            devices: c
                .devices
                .iter()
                .map(|d| DevicePublic {
                    id: d.id.clone(),
                    name: d.name.clone(),
                    created_at_ms: d.created_at_ms,
                    last_seen_ms: d.last_seen_ms,
                    connected: connected_ids.contains(&d.id),
                })
                .collect(),
            data_dir: self.data_dir.to_string_lossy().to_string(),
        }
    }

    /// Pairing via the one-time code visible in the local admin dashboard / QR. Returns the device
    /// record and the raw token; only the SHA-256 hash is stored.
    pub fn pair(&self, code: &str, device_name: &str, now_ms: i64) -> Result<(DeviceRecord, String), String> {
        let mut c = self.inner.lock().map_err(|_| crate::i18n::t("configuration unavailable", "configurazione non disponibile").to_owned())?;
        if !constant_time_eq(code.trim().as_bytes(), c.pairing_code.as_bytes()) {
            return Err(crate::i18n::t("Invalid or expired pairing code", "Codice di abbinamento non valido o scaduto").to_owned());
        }
        if c.devices.len() >= MAX_DEVICES {
            return Err(crate::i18n::t("Too many paired devices: revoke one from the Host", "Troppi dispositivi abbinati: revocane uno dall'Host").to_owned());
        }
        let token = generate_token();
        let record = DeviceRecord {
            id: generate_device_id(),
            name: sanitize_device_name(device_name),
            token_sha256: hash_token(&token),
            created_at_ms: now_ms,
            last_seen_ms: now_ms,
        };
        c.devices.push(record.clone());
        drop(c);
        self.persist().map_err(|e| format!("impossibile salvare la configurazione: {e}"))?;
        Ok((record, token))
    }

    /// Validates a stored device token. Returns the device on success.
    pub fn authenticate_token(&self, token: &str, now_ms: i64) -> Option<DeviceRecord> {
        let hash = hash_token(token);
        let mut c = self.inner.lock().ok()?;
        let Some(device) = c.devices.iter_mut().find(|d| constant_time_eq(d.token_sha256.as_bytes(), hash.as_bytes())) else {
            return None;
        };
        device.last_seen_ms = now_ms;
        let clone = device.clone();
        drop(c);
        let _ = self.persist();
        Some(clone)
    }

    pub fn revoke(&self, device_id: &str) -> bool {
        let removed = if let Ok(mut c) = self.inner.lock() {
            let before = c.devices.len();
            c.devices.retain(|d| d.id != device_id);
            let removed = c.devices.len() != before;
            drop(c);
            if removed {
                let _ = self.persist();
            }
            removed
        } else {
            false
        };
        removed
    }

    fn persist(&self) -> anyhow::Result<()> {
        let c = self.inner.lock().map_err(|_| anyhow::anyhow!("config lock poisoned"))?;
        let json = serde_json::to_string_pretty(&*c)?;
        write_private(&self.path, json.as_bytes())?;
        Ok(())
    }
}

pub fn hash_token(token: &str) -> String {
    let mut h = Sha256::new();
    h.update(token.as_bytes());
    hex::encode(h.finalize())
}

pub fn generate_pairing_code() -> String {
    let mut rng = rand::thread_rng();
    (0..CODE_LEN)
        .map(|_| CODE_ALPHABET[rng.gen_range(0..CODE_ALPHABET.len())] as char)
        .collect()
}

pub fn generate_token() -> String {
    let mut bytes = [0u8; 32];
    rand::thread_rng().fill(&mut bytes);
    URL_SAFE_NO_PAD.encode(bytes)
}

fn generate_device_id() -> String {
    let mut bytes = [0u8; 6];
    rand::thread_rng().fill(&mut bytes);
    hex::encode(bytes)
}

fn sanitize_device_name(name: &str) -> String {
    let cleaned: String = name
        .chars()
        .filter(|c| !c.is_control())
        .take(40)
        .collect::<String>()
        .trim()
        .to_owned();
    if cleaned.is_empty() {
        "Tablet".to_owned()
    } else {
        cleaned
    }
}

/// Simple constant-time comparison for short local secrets (pairing code and token hash).
fn constant_time_eq(a: &[u8], b: &[u8]) -> bool {
    if a.len() != b.len() {
        return false;
    }
    let mut diff = 0u8;
    for (x, y) in a.iter().zip(b.iter()) {
        diff |= x ^ y;
    }
    diff == 0
}

/// Writes a file readable only by the current user on Unix.
pub fn write_private(path: &Path, bytes: &[u8]) -> std::io::Result<()> {
    if let Some(parent) = path.parent() {
        fs::create_dir_all(parent)?;
    }
    #[cfg(unix)]
    {
        use std::io::Write;
        use std::os::unix::fs::OpenOptionsExt;
        let mut f = fs::OpenOptions::new()
            .create(true)
            .truncate(true)
            .write(true)
            .mode(0o600)
            .open(path)?;
        f.write_all(bytes)?;
    }
    #[cfg(not(unix))]
    {
        fs::write(path, bytes)?;
    }
    Ok(())
}

/// Cheap deterministic-looking suffix for random demo values in tests.
#[allow(dead_code)]
pub fn pseudo_alnum(len: usize) -> String {
    rand::thread_rng()
        .sample_iter(&Alphanumeric)
        .take(len)
        .map(char::from)
        .collect()
}

pub fn now_ms() -> i64 {
    std::time::SystemTime::now()
        .duration_since(std::time::UNIX_EPOCH)
        .map(|d| d.as_millis() as i64)
        .unwrap_or(0)
}

#[cfg(test)]
mod tests {
    use super::*;

    fn temp_store(name: &str) -> ConfigStore {
        let dir = std::env::temp_dir().join(format!("starpanels-test-{name}-{}-{}", std::process::id(), now_ms()));
        ConfigStore::load_or_create(&dir).unwrap()
    }

    #[test]
    fn pairing_issues_a_token_that_authenticates_once_and_survives_reload() {
        let store = temp_store("pair");
        let code = store.pairing_code();
        let (device, token) = store.pair(&code, "  Tablet di prova\u{0007}  ", 100).unwrap();
        assert_eq!(device.name, "Tablet di prova");
        assert_ne!(token, "");
        assert!(store.authenticate_token(&token, 200).is_some());
        assert!(store.authenticate_token("wrong", 200).is_none());
        assert!(store.pair(&code, "Altro", 300).is_ok());

        let reloaded = ConfigStore::load_or_create(store.data_dir()).unwrap();
        assert!(reloaded.authenticate_token(&token, 400).is_some());
        assert_eq!(reloaded.public(&[]).devices.len(), 2);
        let saved = fs::read_to_string(store.data_dir().join("config.json")).unwrap();
        assert!(!saved.contains(&token), "raw token must never be stored");
    }

    #[test]
    fn revoke_and_rotating_the_pairing_code() {
        let store = temp_store("revoke");
        let code = store.pairing_code();
        let (device, token) = store.pair(&code, "Tablet", 100).unwrap();
        let new_code = store.rotate_pairing_code();
        assert_ne!(new_code, code);
        assert!(store.pair(&code, "Vecchio codice", 200).is_err());
        assert!(store.authenticate_token(&token, 200).is_some(), "existing devices stay paired");
        assert!(store.revoke(&device.id));
        assert!(store.authenticate_token(&token, 300).is_none());
    }
}
