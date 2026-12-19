//! Self-signed TLS material for the LAN WebSocket endpoint. The certificate is generated once per
//! host installation and pinned by the tablet through the QR/invite; no public CA is involved.

use std::fs;
use std::path::Path;
use std::sync::Arc;

use anyhow::{anyhow, Context};
use sha2::{Digest, Sha256};
use tokio_rustls::rustls::pki_types::{CertificateDer, PrivateKeyDer};
use tokio_rustls::rustls::ServerConfig;
use tokio_rustls::TlsAcceptor;

use crate::config::write_private;

pub struct TlsMaterial {
    pub fingerprint: String,
    pub acceptor: TlsAcceptor,
}

pub fn load_or_create(data_dir: &Path) -> anyhow::Result<TlsMaterial> {
    fs::create_dir_all(data_dir)?;
    let cert_path = data_dir.join("cert.pem");
    let key_path = data_dir.join("key.pem");

    if !(cert_path.exists() && key_path.exists()) {
        let subject_alt_names = vec![
            "starpanels.local".to_owned(),
            "localhost".to_owned(),
            "127.0.0.1".to_owned(),
        ];
        let certified = rcgen::generate_simple_self_signed(subject_alt_names)
            .context("generazione del certificato TLS fallita")?;
        let cert_pem = certified.cert.pem();
        let key_pem = certified.key_pair.serialize_pem();
        fs::write(&cert_path, cert_pem.as_bytes())?;
        write_private(&key_path, key_pem.as_bytes())?;
    }

    let cert_pem = fs::read_to_string(&cert_path).with_context(|| format!("lettura {}", cert_path.display()))?;
    let key_pem = fs::read_to_string(&key_path).with_context(|| format!("lettura {}", key_path.display()))?;
    let certs: Vec<CertificateDer<'static>> = rustls_pemfile::certs(&mut cert_pem.as_bytes())
        .collect::<Result<Vec<_>, _>>()
        .context("cert.pem non valido")?;
    let key: PrivateKeyDer<'static> = rustls_pemfile::private_key(&mut key_pem.as_bytes())
        .context("key.pem non valido")?
        .ok_or_else(|| anyhow!("key.pem non contiene una chiave privata"))?;
    if certs.is_empty() {
        return Err(anyhow!("cert.pem non contiene certificati"));
    }
    let fingerprint = fingerprint_of(certs[0].as_ref());
    let config = ServerConfig::builder()
        .with_no_client_auth()
        .with_single_cert(certs, key)
        .context("configurazione TLS non valida")?;
    Ok(TlsMaterial {
        fingerprint,
        acceptor: TlsAcceptor::from(Arc::new(config)),
    })
}

pub fn fingerprint_of(cert_der: &[u8]) -> String {
    let mut h = Sha256::new();
    h.update(cert_der);
    hex::encode(h.finalize())
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn cert_is_created_once_and_pinned_by_sha256_fingerprint() {
        let dir = std::env::temp_dir().join(format!("starpanels-tls-test-{}-{}", std::process::id(), crate::config::now_ms()));
        let first = load_or_create(&dir).unwrap();
        assert_eq!(first.fingerprint.len(), 64);
        let cert_before = fs::read(dir.join("cert.pem")).unwrap();
        let second = load_or_create(&dir).unwrap();
        assert_eq!(first.fingerprint, second.fingerprint);
        assert_eq!(cert_before, fs::read(dir.join("cert.pem")).unwrap());
        let _ = fs::remove_dir_all(&dir);
    }
}
