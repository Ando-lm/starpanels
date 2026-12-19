use std::net::SocketAddr;
use std::path::PathBuf;
use std::sync::Arc;

use anyhow::Context;
use clap::Parser;
use tokio::net::TcpListener;
use tracing_subscriber::EnvFilter;

use starpanels_host::config::ConfigStore;
use starpanels_host::protocol::local_ipv4_addresses;
use starpanels_host::server::{admin_router, run_ws_server, Shared};
use starpanels_host::{engine, tls};

#[derive(Parser, Debug)]
#[command(
    name = "starpanels-host",
    version,
    about = "Collega la telemetria locale di Star Citizen al tablet StarPanels (Windows e Linux)."
)]
struct Args {
    /// Avvia la nave dimostrativa senza collegarsi al gioco (nessuna passphrase richiesta).
    #[arg(long)]
    demo: bool,
    /// Indirizzo del servizio telemetry locale del gioco.
    #[arg(long, default_value = "127.0.0.1:2942")]
    game_addr: String,
    /// Porta WSS per il tablet (in ascolto sulla LAN).
    #[arg(long, default_value_t = 4747)]
    port: u16,
    /// Porta del pannello amministrativo locale (solo 127.0.0.1).
    #[arg(long, default_value_t = 4780)]
    admin_port: u16,
    /// Indirizzo del PC inserito nel QR. Default: primo IP LAN privato trovato.
    #[arg(long)]
    advertise_host: Option<String>,
    /// Cartella dati (configurazione, certificato TLS). Default: cartella dati utente/starpanels.
    #[arg(long)]
    data_dir: Option<PathBuf>,
    /// Blocca tutti i comandi del tablet (modalità solo lettura).
    #[arg(long)]
    read_only: bool,
}

fn default_data_dir() -> PathBuf {
    dirs::data_dir()
        .or_else(dirs::home_dir)
        .unwrap_or_else(|| PathBuf::from("."))
        .join("starpanels")
}

fn host_name() -> String {
    if let Ok(name) = std::env::var("HOSTNAME").or_else(|_| std::env::var("COMPUTERNAME")) {
        let trimmed = name.trim();
        if !trimmed.is_empty() {
            return trimmed.to_owned();
        }
    }
    if let Ok(name) = std::fs::read_to_string("/etc/hostname") {
        let trimmed = name.trim();
        if !trimmed.is_empty() {
            return trimmed.to_owned();
        }
    }
    "StarPanels Host".to_owned()
}

#[tokio::main]
async fn main() -> anyhow::Result<()> {
    tracing_subscriber::fmt()
        .with_env_filter(EnvFilter::try_from_default_env().unwrap_or_else(|_| EnvFilter::new("info")))
        .with_target(false)
        .compact()
        .init();

    let args = Args::parse();
    let data_dir = args.data_dir.clone().unwrap_or_else(default_data_dir);
    let config =
        Arc::new(ConfigStore::load_or_create(&data_dir).context("inizializzazione della configurazione fallita")?);
    if args.read_only {
        config.set_read_only(true);
    }
    let tls_material = tls::load_or_create(&data_dir).context("inizializzazione TLS fallita")?;

    let ws_addr: SocketAddr = format!("0.0.0.0:{}", args.port)
        .parse()
        .context("indirizzo di ascolto WSS non valido")?;
    let ws_listener = TcpListener::bind(ws_addr)
        .await
        .with_context(|| format!("impossibile aprire la porta WSS {}", args.port))?;
    let admin_listener = TcpListener::bind(("127.0.0.1", args.admin_port))
        .await
        .with_context(|| format!("impossibile aprire la porta admin locale {}", args.admin_port))?;

    let addresses = local_ipv4_addresses();
    let advertise_host = args
        .advertise_host
        .clone()
        .unwrap_or_else(|| addresses.first().cloned().unwrap_or_else(|| "127.0.0.1".to_owned()));

    let (shared, events_rx) = Shared::new(
        Arc::clone(&config),
        tls_material.fingerprint.clone(),
        host_name(),
        args.demo,
        advertise_host.clone(),
        args.port,
        args.admin_port,
        args.game_addr.clone(),
    );

    let admin_app = admin_router(Arc::clone(&shared));
    tokio::spawn(async move {
        if let Err(err) = axum::serve(admin_listener, admin_app).await {
            tracing::error!("pannello admin terminato: {err}");
        }
    });

    let ws_shared = Arc::clone(&shared);
    let ws_tls = tls_material.acceptor;
    tokio::spawn(async move {
        if let Err(err) = run_ws_server(ws_listener, ws_tls, ws_shared).await {
            tracing::error!("server WSS terminato: {err}");
        }
    });

    println!("StarPanels Host {}", env!("CARGO_PKG_VERSION"));
    println!(
        "  Modalità:       {}",
        if args.demo {
            "DEMO (nave dimostrativa)"
        } else {
            "LIVE (Star Citizen)"
        }
    );
    println!("  Pannello admin: http://127.0.0.1:{}", args.admin_port);
    println!(
        "  Tablet WSS:     wss://{}:{} (certificato autofirmato con pinning)",
        advertise_host, args.port
    );
    println!("  Gioco (gRPC):   {}", args.game_addr);
    println!("  Dati:           {}", data_dir.display());
    if !addresses.is_empty() {
        println!("  IP LAN:         {}", addresses.join(", "));
    }
    if args.advertise_host.is_none() && advertise_host == "127.0.0.1" && !args.demo {
        println!("  Nota: nessun IP LAN privato trovato; usa --advertise-host <ip> per il QR.");
    }
    println!("Apri il pannello admin nel browser per QR, passphrase e dispositivi. Ctrl+C per uscire.");

    engine::run_engine(shared, events_rx, args.demo, args.game_addr).await
}
