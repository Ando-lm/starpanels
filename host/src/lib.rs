//! StarPanels Host: a local companion that bridges Star Citizen's telemetry service to the
//! StarPanels Android tablet app. See the repository README and docs/ for architecture notes.

pub mod alert_engine;
pub mod config;
pub mod demo;
pub mod engine;
pub mod game;
pub mod i18n;
pub mod model;
pub mod normalize;
pub mod protocol;
pub mod rules;
pub mod secrets;
pub mod server;
pub mod tls;
