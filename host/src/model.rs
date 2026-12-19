//! Wire model shared with the Android app. All payloads are camelCase JSON.
//! Unknown/missing telemetry is represented by `Option::None`; it is never turned into a zero.

use serde::{Deserialize, Serialize};

pub const PROTOCOL_VERSION: u32 = 1;

#[derive(Clone, Debug, Serialize, Deserialize, Default, PartialEq)]
#[serde(rename_all = "camelCase")]
pub struct LinkInfo {
    pub demo: bool,
    pub read_only: bool,
    pub game_connected: bool,
    pub stale: bool,
    pub frame_age_ms: u64,
    pub last_error: Option<String>,
}

#[derive(Clone, Debug, Serialize, Deserialize, Default, PartialEq)]
#[serde(rename_all = "camelCase")]
pub struct GameInfo {
    pub state: Option<String>,
    pub menu_open: bool,
    pub mode: Option<String>,
}

#[derive(Clone, Debug, Serialize, Deserialize, Default, PartialEq)]
#[serde(rename_all = "camelCase")]
pub struct AvailabilityInfo {
    pub enabled: bool,
    pub active: bool,
}

#[derive(Clone, Debug, Serialize, Deserialize, Default, PartialEq)]
#[serde(rename_all = "camelCase")]
pub struct PowerInfo {
    pub powerplants: bool,
    pub engines: bool,
    pub weapons: bool,
    pub coolers: bool,
    pub life_support: bool,
    pub gravity_generators: bool,
    pub sensors: bool,
    pub shield_generators: bool,
    pub shield_emitters: bool,
}

#[derive(Clone, Debug, Serialize, Deserialize, Default, PartialEq)]
#[serde(rename_all = "camelCase")]
pub struct IfcsInfo {
    pub coupled: AvailabilityInfo,
    pub esp: AvailabilityInfo,
    pub gravity_compensation: AvailabilityInfo,
    pub g_safe: AvailabilityInfo,
    pub cruise_mode: AvailabilityInfo,
    pub spacebrake_boost: bool,
    pub speed_limiter: AvailabilityInfo,
    pub proximity_assist: AvailabilityInfo,
    pub proximity_assist_landing: AvailabilityInfo,
    pub stability: AvailabilityInfo,
    pub core: AvailabilityInfo,
    pub wind_compensation: AvailabilityInfo,
    pub command_behaviour: AvailabilityInfo,
    pub g_safe_disabled_by_boost: bool,
    pub advanced_hud_scm: bool,
    pub advanced_hud_nav: bool,
    pub hud_labels: bool,
    pub course_prediction: bool,
}

#[derive(Clone, Debug, Serialize, Deserialize, Default, PartialEq)]
#[serde(rename_all = "camelCase")]
pub struct InstrumentsInfo {
    /// km/h (the game sends m/s; converted for display).
    pub speed_kmh: f32,
    pub h2_fuel: f32,
    pub qt_fuel: Option<f32>,
    pub boost_reserves: f32,
    pub boost_output: f32,
    pub boost_engaged: bool,
    pub boost_critical: bool,
    pub g_current: Option<f32>,
    pub g_max: Option<f32>,
    pub altitude_m: Option<f32>,
    pub radar_altitude_m: f32,
    pub vertical_speed_ms: f32,
    pub atmo_density: f32,
    pub heading_deg: f32,
}

#[derive(Clone, Debug, Serialize, Deserialize, Default, PartialEq)]
#[serde(rename_all = "camelCase")]
pub struct FlightInfo {
    pub landed: Option<bool>,
    pub gear: Option<String>,
    pub vtol: Option<String>,
    pub transformation: Option<String>,
    pub ifcs: Option<IfcsInfo>,
    pub instruments: Option<InstrumentsInfo>,
    pub light_amplification: Option<bool>,
}

#[derive(Clone, Debug, Serialize, Deserialize, Default, PartialEq)]
#[serde(rename_all = "camelCase")]
pub struct ShieldsInfo {
    /// 0.0..=1.0
    pub level: f32,
    /// Front, Back, Left, Right (length 1, 2 or 4 depending on the ship).
    pub faces: Vec<f32>,
}

#[derive(Clone, Debug, Serialize, Deserialize, Default, PartialEq)]
#[serde(rename_all = "camelCase")]
pub struct MasterModeInfo {
    pub mode: Option<String>,
    pub spooled: bool,
}

#[derive(Clone, Debug, Serialize, Deserialize, Default, PartialEq)]
#[serde(rename_all = "camelCase")]
pub struct QuantumInfo {
    pub state: Option<String>,
    pub spool: f32,
    pub calibration: f32,
    pub destination: Option<String>,
    pub eta_seconds: Option<f32>,
    pub remaining_distance_m: Option<f64>,
}

#[derive(Clone, Debug, Serialize, Deserialize, Default, PartialEq)]
#[serde(rename_all = "camelCase")]
pub struct DoorsInfo {
    pub open: Option<String>,
    pub lock: Option<String>,
}

#[derive(Clone, Debug, Serialize, Deserialize, Default, PartialEq)]
#[serde(rename_all = "camelCase")]
pub struct AnnunciatorsInfo {
    pub pwr: Option<String>,
    pub wpn: Option<String>,
    pub thr: Option<String>,
    pub shld: Option<String>,
    pub cool: Option<String>,
    pub qdrv: Option<String>,
    pub radr: Option<String>,
    pub prox: Option<String>,
    pub hit: Option<String>,
    pub misl: Option<String>,
}

#[derive(Clone, Debug, Serialize, Deserialize, Default, PartialEq)]
#[serde(rename_all = "camelCase")]
pub struct ShipInfo {
    pub name: Option<String>,
    pub class_name: Option<String>,
    pub manufacturer: Option<String>,
    pub vehicle_type: Option<String>,
    pub lights_enabled: bool,
    pub doors: Option<DoorsInfo>,
    pub annunciators: Option<AnnunciatorsInfo>,
    pub flight: Option<FlightInfo>,
    pub power: Option<PowerInfo>,
    /// Present when the vehicle has a shield controller. When it is `None` the ship has no shields
    /// (or the game sent no shield data): shield alerts are not evaluated.
    pub shields: Option<ShieldsInfo>,
    pub health: Option<f32>,
    pub master_mode: Option<MasterModeInfo>,
    pub quantum_travel: Option<QuantumInfo>,
}

#[derive(Clone, Debug, Serialize, Deserialize, Default, PartialEq)]
#[serde(rename_all = "camelCase")]
pub struct WeaponsSettingsInfo {
    pub fallback_convergence_distance: bool,
    pub magnified_ui: bool,
    pub precision_lines: bool,
    pub staggered_fire: bool,
    pub use_lag_pips: bool,
    pub use_single_pips: bool,
    pub use_fading_pips: bool,
    pub gimbals_locked: bool,
}

#[derive(Clone, Debug, Serialize, Deserialize, Default, PartialEq)]
#[serde(rename_all = "camelCase")]
pub struct WeaponItemInfo {
    pub name: String,
    pub is_powered: bool,
    pub ready_to_fire: bool,
    pub contained_in_preset: bool,
}

#[derive(Clone, Debug, Serialize, Deserialize, Default, PartialEq)]
#[serde(rename_all = "camelCase")]
pub struct WeaponsInfo {
    pub preset_index: u32,
    pub preset_name: String,
    pub settings: WeaponsSettingsInfo,
    pub items: Vec<WeaponItemInfo>,
    pub decoy: Option<u32>,
    pub noise: Option<u32>,
}

#[derive(Clone, Debug, Serialize, Deserialize, Default, PartialEq)]
#[serde(rename_all = "camelCase")]
pub struct VitalsInfo {
    /// All gauge values are normalised to 0.0..=1.0 (current / max).
    pub health: Option<f32>,
    pub oxygen: Option<f32>,
    pub hunger: Option<f32>,
    pub thirst: Option<f32>,
    pub body_temp_c: Option<f32>,
    pub heart_rate: Option<f32>,
    pub gravity_g: Option<f32>,
    pub pressure_atm: Option<f32>,
    pub intoxication_level: Option<i32>,
}

#[derive(Clone, Debug, Serialize, Deserialize, Default, PartialEq)]
#[serde(rename_all = "camelCase")]
pub struct ActorInfo {
    pub player_name: Option<String>,
    pub locomotion: Option<String>,
    pub crew_role: Option<String>,
    pub seat_name: Option<String>,
    pub operator_mode: Option<String>,
    pub location: Option<String>,
    pub location_system: Option<String>,
    pub jurisdiction: Option<String>,
    pub armistice_zone: bool,
    pub crime_stat: u32,
    pub vitals: Option<VitalsInfo>,
}

#[derive(Clone, Debug, Serialize, Deserialize, Default, PartialEq)]
#[serde(rename_all = "camelCase")]
pub struct DebugInfo {
    pub fps: Option<f32>,
    pub frame_time_ms: Option<f32>,
    pub main_thread_ms: Option<f32>,
    pub render_thread_ms: Option<f32>,
    pub gpu_ms: Option<f32>,
    pub vram_used_mb: Option<u32>,
    pub vram_budget_mb: Option<u32>,
    pub ping_ms: Option<f32>,
    pub packet_loss_percent: Option<f32>,
    pub server_fps: Option<f32>,
}

#[derive(Clone, Debug, Serialize, Deserialize, PartialEq)]
#[serde(rename_all = "camelCase")]
pub struct NotifyConfig {
    pub sound: bool,
    pub vibration: bool,
    pub tts: bool,
    pub repeat_audio: bool,
}

#[derive(Clone, Debug, Serialize, Deserialize, Default, PartialEq)]
#[serde(rename_all = "camelCase")]
pub struct Alert {
    pub id: String,
    pub rule_id: String,
    pub title: String,
    pub detail: String,
    /// "critical" | "warning" | "info"
    pub severity: String,
    /// "active" | "acknowledged" | "resolved"
    pub status: String,
    pub created_at_ms: i64,
    pub resolved_at_ms: Option<i64>,
    pub ack_at_ms: Option<i64>,
    pub snoozed_until_ms: Option<i64>,
    /// Bumped whenever the tablet should notify again (new alert, escalation, reminder, snooze end).
    pub notify_seq: u64,
    pub notify: NotifyConfig,
    pub tts_text: String,
    pub system: bool,
}

#[derive(Clone, Debug, Serialize, Deserialize, Default, PartialEq)]
#[serde(rename_all = "camelCase")]
pub struct AlertsInfo {
    pub active: Vec<Alert>,
    pub history: Vec<Alert>,
}

#[derive(Clone, Debug, Serialize, Deserialize, Default, PartialEq)]
#[serde(rename_all = "camelCase")]
pub struct Snapshot {
    pub v: u32,
    pub seq: u64,
    pub ts_ms: i64,
    pub frame_seq: Option<u64>,
    pub link: LinkInfo,
    pub game: Option<GameInfo>,
    pub ship: Option<ShipInfo>,
    pub actor: Option<ActorInfo>,
    pub weapons: Option<WeaponsInfo>,
    pub debug: Option<DebugInfo>,
    pub alerts: AlertsInfo,
}

#[derive(Clone, Debug, Serialize, Deserialize, Default, PartialEq)]
#[serde(rename_all = "camelCase")]
pub struct ActionInfo {
    pub name: String,
    pub category: String,
    pub holdable: bool,
}

#[derive(Clone, Debug, Serialize, Deserialize, Default, PartialEq)]
#[serde(rename_all = "camelCase")]
pub struct Catalog {
    pub v: u32,
    pub actions: Vec<ActionInfo>,
    pub rules: Vec<RuleConfig>,
}

/// Editable alert rule. Thresholds are stored as 0..1 ratios (displayed as percentages).
#[derive(Clone, Debug, Serialize, Deserialize, PartialEq)]
#[serde(rename_all = "camelCase")]
pub struct RuleConfig {
    pub id: String,
    pub title: String,
    pub description: String,
    /// fuel | shields | hull | threat | systems | pilot | combat
    pub family: String,
    /// "threshold" (warning/critical sliders) or "special" (boolean condition)
    pub kind: String,
    pub enabled: bool,
    /// Default/static severity for special rules; threshold rules derive warning vs critical.
    pub severity: String,
    pub warning_threshold: Option<f32>,
    pub critical_threshold: Option<f32>,
    pub hysteresis: Option<f32>,
    /// "percent" for threshold rules, absent for special rules.
    pub value_unit: Option<String>,
    pub enter_delay_ms: u64,
    pub reminder_secs: u64,
    pub contexts: Vec<String>,
    pub notify: NotifyConfig,
}

impl Default for NotifyConfig {
    fn default() -> Self {
        Self {
            sound: true,
            vibration: true,
            tts: false,
            repeat_audio: false,
        }
    }
}

impl Catalog {
    pub fn new(actions: Vec<ActionInfo>, rules: Vec<RuleConfig>) -> Self {
        Self {
            v: PROTOCOL_VERSION,
            actions,
            rules,
        }
    }
}

/// Text for the admin dashboard and tests: strips enum prefixes so both the raw i32 field and
/// generated enum names can be normalised in one place.
pub fn enum_suffix(raw_name: &str, prefix: &str) -> Option<String> {
    let trimmed = raw_name.strip_prefix(prefix).unwrap_or(raw_name);
    if trimmed.is_empty() || trimmed == "UNSPECIFIED" {
        None
    } else {
        Some(trimmed.to_owned())
    }
}
