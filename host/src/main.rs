use std::net::SocketAddr;
use std::path::PathBuf;
use std::sync::Arc;

use anyhow::Context;
use clap::Parser;
use tokio::net::TcpListener;
use tracing_subscriber::EnvFilter;

use starpanels_host::config::ConfigStore;
use starpanels_host::i18n::t;
use starpanels_host::protocol::local_ipv4_addresses;
use starpanels_host::secrets::SecretStore;
use starpanels_host::server::{admin_router, run_ws_server, Shared};
use starpanels_host::{engine, tls};

#[derive(Parser, Debug)]
#[command(
    name = "starpanels-host",
    version,
    about = "Bridges Star Citizen's local telemetry service to the StarPanels tablet (Windows and Linux)."
)]
struct Args {
    /// Start the demo ship without connecting to the game (no passphrase required).
    #[arg(long)]
    demo: bool,
    /// Address of the game's local telemetry service.
    #[arg(long, default_value = "127.0.0.1:2942")]
    game_addr: String,
    /// WSS port for the tablet (listening on the LAN).
    #[arg(long, default_value_t = 4747)]
    port: u16,
    /// Local admin dashboard port (127.0.0.1 only).
    #[arg(long, default_value_t = 4780)]
    admin_port: u16,
    /// PC address placed in the pairing QR code. Default: first private LAN IPv4 address found.
    #[arg(long)]
    advertise_host: Option<String>,
    /// Data directory (configuration, TLS certificate). Default: user data directory/starpanels.
    #[arg(long)]
    data_dir: Option<PathBuf>,
    /// Reject every command from the tablet (read-only monitoring mode).
    #[arg(long)]
    read_only: bool,
    /// Do not remember the last telemetry passphrase between Host restarts.
    #[arg(long)]
    no_remember_passphrase: bool,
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
        Arc::new(ConfigStore::load_or_create(&data_dir).context("failed to initialise configuration")?);
    if args.read_only {
        config.set_read_only(true);
    }
    let tls_material = tls::load_or_create(&data_dir).context("TLS initialisation failed")?;

    let ws_addr: SocketAddr = format!("0.0.0.0:{}", args.port)
        .parse()
        .context("invalid WSS listen address")?;
    let ws_listener = TcpListener::bind(ws_addr)
        .await
        .with_context(|| format!("cannot bind WSS port {}", args.port))?;
    let admin_listener = TcpListener::bind(("127.0.0.1", args.admin_port))
        .await
        .with_context(|| format!("cannot bind local admin port {}", args.admin_port))?;

    let addresses = local_ipv4_addresses();
    let advertise_host = args
        .advertise_host
        .clone()
        .unwrap_or_else(|| addresses.first().cloned().unwrap_or_else(|| "127.0.0.1".to_owned()));

    let secrets = Arc::new(SecretStore::new(&data_dir, !args.no_remember_passphrase));

    let (shared, events_rx) = Shared::new(
        Arc::clone(&config),
        tls_material.fingerprint.clone(),
        host_name(),
        args.demo,
        advertise_host.clone(),
        args.port,
        args.admin_port,
        args.game_addr.clone(),
        secrets,
    );

    let admin_app = admin_router(Arc::clone(&shared));
    tokio::spawn(async move {
        if let Err(err) = axum::serve(admin_listener, admin_app).await {
            tracing::error!("admin dashboard stopped: {err}");
        }
    });

    let ws_shared = Arc::clone(&shared);
    let ws_tls = tls_material.acceptor;
    tokio::spawn(async move {
        if let Err(err) = run_ws_server(ws_listener, ws_tls, ws_shared).await {
            tracing::error!("WSS server stopped: {err}");
        }
    });

    if starpanels_host::i18n::italian() {
        println!("StarPanels Host {}", env!("CARGO_PKG_VERSION"));
        println!(
            "  Modalità:       {}",
            if args.demo { "DEMO (nave dimostrativa)" } else { "LIVE (Star Citizen)" }
        );
        println!("  Pannello admin: http://127.0.0.1:{}", args.admin_port);
        println!("  Tablet WSS:     wss://{}:{} (certificato autocertificato con pinning)", advertise_host, args.port);
        println!("  Gioco (gRPC):   {}", args.game_addr);
        println!("  Dati:           {}", data_dir.display());
        if !addresses.is_empty() {
            println!("  IP LAN:         {}", addresses.join(", "));
        }
        if args.advertise_host.is_none() && advertise_host == "127.0.0.1" && !args.demo {
            println!("  Nota: nessun IP LAN privato trovato; usa --advertise-host <ip> per il QR.");
        }
        println!("Apri il pannello admin nel browser per QR, passphrase e dispositivi. Ctrl+C per uscire.");
    } else {
        println!("StarPanels Host {}", env!("CARGO_PKG_VERSION"));
        println!(
            "  Mode:           {}",
            if args.demo { "DEMO (demo ship)" } else { "LIVE (Star Citizen)" }
        );
        println!("  Admin panel:    http://127.0.0.1:{}", args.admin_port);
        println!("  Tablet WSS:     wss://{}:{} (self-signed certificate with pinning)", advertise_host, args.port);
        println!("  Game (gRPC):    {}", args.game_addr);
        println!("  Data:           {}", data_dir.display());
        if !addresses.is_empty() {
            println!("  LAN IPs:        {}", addresses.join(", "));
        }
        if args.advertise_host.is_none() && advertise_host == "127.0.0.1" && !args.demo {
            println!("  Note: no private LAN IP found; use --advertise-host <ip> for the QR code.");
        }
        println!("Open the admin panel in a browser for QR, passphrase and devices. Ctrl+C to exit.");
    }
    let _ = t; // keep the import explicit for readers: all runtime text goes through i18n.

    engine::run_engine(shared, events_rx, args.demo, args.game_addr).await
}
