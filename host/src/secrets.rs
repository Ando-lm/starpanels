//! Optional "remember passphrase" storage.
//!
//! The game passphrase is stored outside `config.json`, in a separate private file inside the Host
//! data directory (`passphrase`, mode 0600 on Unix; protected by the user profile on Windows).
//! It is never written to logs and never sent to tablets. Users can disable persistence with
//! `--no-remember-passphrase` or delete the stored copy from the admin dashboard.

use std::fs;
use std::path::{Path, PathBuf};

use crate::config::write_private;

pub struct SecretStore {
    path: PathBuf,
    enabled: bool,
}

impl SecretStore {
    pub fn new(data_dir: &Path, enabled: bool) -> Self {
        Self {
            path: data_dir.join("passphrase"),
            enabled,
        }
    }

    pub fn enabled(&self) -> bool {
        self.enabled
    }

    /// Returns the saved passphrase, if persistence is enabled and a non-empty value is stored.
    pub fn load(&self) -> Option<String> {
        if !self.enabled {
            return None;
        }
        let raw = fs::read_to_string(&self.path).ok()?;
        let trimmed = raw.trim();
        if trimmed.is_empty() {
            None
        } else {
            Some(trimmed.to_owned())
        }
    }

    /// Persists the last passphrase entered in the admin dashboard.
    pub fn save(&self, passphrase: &str) -> std::io::Result<()> {
        if !self.enabled {
            return Ok(());
        }
        write_private(&self.path, passphrase.trim().as_bytes())
    }

    /// Removes the stored copy. Missing files are ignored.
    pub fn clear(&self) {
        if self.path.exists() {
            let _ = fs::remove_file(&self.path);
        }
    }

    /// True when a non-empty passphrase is currently stored.
    pub fn has(&self) -> bool {
        self.load().is_some()
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn temp_dir(name: &str) -> PathBuf {
        std::env::temp_dir().join(format!(
            "starpanels-secrets-{name}-{}-{}",
            std::process::id(),
            crate::config::now_ms()
        ))
    }

    #[test]
    fn saves_loads_and_clears_when_enabled() {
        let dir = temp_dir("enabled");
        let store = SecretStore::new(&dir, true);
        assert!(!store.has());
        store.save("  pilot test words  ").unwrap();
        assert!(store.has());
        assert_eq!(store.load().as_deref(), Some("pilot test words"));
        store.clear();
        assert!(!store.has());
        assert_eq!(store.load(), None);
    }

    #[test]
    fn disabled_store_never_reads_or_writes() {
        let dir = temp_dir("disabled");
        let store = SecretStore::new(&dir, false);
        store.save("pilot test words").unwrap();
        assert!(!store.has());
        assert_eq!(store.load(), None);
        assert!(!dir.join("passphrase").exists());
    }

    #[cfg(unix)]
    #[test]
    fn stored_file_is_private_on_unix() {
        use std::os::unix::fs::PermissionsExt;
        let dir = temp_dir("mode");
        let store = SecretStore::new(&dir, true);
        store.save("pilot test words").unwrap();
        let mode = fs::metadata(dir.join("passphrase")).unwrap().permissions().mode() & 0o777;
        assert_eq!(mode, 0o600);
        store.clear();
        let _ = fs::remove_dir_all(&dir);
    }
}
