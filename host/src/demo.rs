//! Built-in demo ship. It speaks the same protocol as a live game session so the tablet can be
//! developed, installed and tested without Star Citizen running. Demo values are invented.

use std::time::Instant;

use crate::model::*;

pub const DEMO_ACTIONS: &[(&str, &str, bool)] = &[
    // power
    ("v_power_set_shields_on", "spaceship_power", false),
    ("v_power_set_shields_off", "spaceship_power", false),
    ("v_power_set_weapons_on", "spaceship_power", false),
    ("v_power_set_weapons_off", "spaceship_power", false),
    ("v_power_set_thrusters_on", "spaceship_power", false),
    ("v_power_set_thrusters_off", "spaceship_power", false),
    ("v_power_set_on", "spaceship_power", false),
    ("v_power_set_off", "spaceship_power", false),
    ("v_power_toggle", "spaceship_power", false),
    ("v_power_toggle_shields", "spaceship_power", false),
    ("v_power_toggle_weapons", "spaceship_power", false),
    ("v_power_toggle_thrusters", "spaceship_power", false),
    // IFCS
    ("v_ifcs_vector_decoupling_on", "spaceship_movement", false),
    ("v_ifcs_vector_decoupling_off", "spaceship_movement", false),
    ("v_ifcs_vector_decoupling_toggle", "spaceship_movement", false),
    ("v_ifcs_toggle_esp", "spaceship_movement", false),
    ("v_ifcs_gsafe_on", "spaceship_movement", false),
    ("v_ifcs_gsafe_off", "spaceship_movement", false),
    ("v_ifcs_gsafe_toggle", "spaceship_movement", false),
    ("v_ifcs_gravity_compensation_on", "spaceship_movement", false),
    ("v_ifcs_gravity_compensation_off", "spaceship_movement", false),
    ("v_ifcs_gravity_compensation_toggle", "spaceship_movement", false),
    ("v_ifcs_speed_limiter_on", "spaceship_movement", false),
    ("v_ifcs_speed_limiter_off", "spaceship_movement", false),
    ("v_ifcs_speed_limiter_toggle", "spaceship_movement", false),
    ("v_ifcs_proximity_assist_on", "spaceship_movement", false),
    ("v_ifcs_proximity_assist_off", "spaceship_movement", false),
    ("v_ifcs_proximity_assist_toggle", "spaceship_movement", false),
    ("v_ifcs_stability_on", "spaceship_movement", false),
    ("v_ifcs_stability_off", "spaceship_movement", false),
    ("v_ifcs_stability_toggle", "spaceship_movement", false),
    ("v_ifcs_core_on", "spaceship_movement", false),
    ("v_ifcs_core_off", "spaceship_movement", false),
    ("v_ifcs_core_toggle", "spaceship_movement", false),
    ("v_ifcs_wind_compensation_on", "spaceship_movement", false),
    ("v_ifcs_wind_compensation_off", "spaceship_movement", false),
    ("v_ifcs_wind_compensation_toggle", "spaceship_movement", false),
    // modes, gear, ATC
    ("v_master_mode_set_scm", "spaceship_movement", false),
    ("v_master_mode_set_nav", "spaceship_movement", false),
    ("v_master_mode_cycle", "spaceship_movement", false),
    ("v_toggle_landing_system", "spaceship_movement", false),
    ("v_deploy_landing_system", "spaceship_movement", false),
    ("v_retract_landing_system", "spaceship_movement", false),
    ("v_atc_request", "spaceship_movement", false),
    ("v_atc_loading_area_request", "spaceship_movement", false),
    // lights & doors
    ("v_lights", "lights_controller", false),
    ("v_lights_on", "lights_controller", false),
    ("v_lights_off", "lights_controller", false),
    ("v_open_all_doors", "seat_general", false),
    ("v_close_all_doors", "seat_general", false),
    ("v_lock_all_doors", "seat_general", false),
    ("v_unlock_all_doors", "seat_general", false),
    ("v_toggle_all_doors", "seat_general", false),
    ("v_toggle_all_doorlocks", "seat_general", false),
    // flight ready, quantum & operator modes
    ("v_flightready", "spaceship_general", false),
    ("v_toggle_qdrive_engagement", "spaceship_quantum", false),
    ("v_set_flight_mode", "seat_general", false),
    ("v_set_quantum_mode", "seat_general", false),
    ("v_set_guns_mode", "seat_general", false),
    ("v_set_mining_mode", "seat_general", false),
    ("v_set_salvage_mode", "seat_general", false),
    ("v_set_scan_mode", "seat_general", false),
    ("v_set_refuel_mode", "seat_general", false),
    // weapons settings
    ("v_weapon_gimbals_state_set_locked", "spaceship_weapons", false),
    ("v_weapon_gimbals_state_set_unlocked", "spaceship_weapons", false),
    ("v_weapon_gimbals_state_toggle", "spaceship_weapons", false),
    ("v_weapon_staggered_fire_on", "spaceship_weapons", false),
    ("v_weapon_staggered_fire_off", "spaceship_weapons", false),
    ("v_weapon_staggered_fire_toggle", "spaceship_weapons", false),
    ("v_weapon_pip_set_lag", "spaceship_weapons", false),
    ("v_weapon_pip_set_lead", "spaceship_weapons", false),
    ("v_weapon_pip_toggle_lead_lag", "spaceship_weapons", false),
    ("v_weapon_pip_fade_on", "spaceship_weapons", false),
    ("v_weapon_pip_fade_off", "spaceship_weapons", false),
    ("v_weapon_pip_fade_toggle", "spaceship_weapons", false),
    ("v_weapon_pip_combination_type_set_combined_weapon_group", "spaceship_weapons", false),
    ("v_weapon_pip_combination_type_set_single", "spaceship_weapons", false),
    ("v_weapon_pip_combination_type_toggle", "spaceship_weapons", false),
    ("v_weapon_pip_prec_line_on", "spaceship_weapons", false),
    ("v_weapon_pip_prec_line_off", "spaceship_weapons", false),
    ("v_weapon_pip_prec_line_toggle", "spaceship_weapons", false),
    ("v_weapon_ui_scale_on", "spaceship_weapons", false),
    ("v_weapon_ui_scale_off", "spaceship_weapons", false),
    ("v_weapon_ui_scale_toggle", "spaceship_weapons", false),
    // utility
    ("v_invoke_ping", "spaceship_radar", true),
    ("v_target_hail", "spaceship_target_hailing", false),
    // emergency commands
    ("v_eject", "seat_general", false),
    ("v_emergency_exit", "seat_general", false),
    ("v_self_destruct", "spaceship_general", false),
];

pub fn demo_allowlist() -> Vec<ActionInfo> {
    DEMO_ACTIONS
        .iter()
        .map(|(name, category, holdable)| ActionInfo {
            name: (*name).to_owned(),
            category: (*category).to_owned(),
            holdable: *holdable,
        })
        .collect()
}

pub fn demo_snapshot() -> Snapshot {
    Snapshot {
        v: PROTOCOL_VERSION,
        seq: 0,
        ts_ms: 0,
        frame_seq: Some(0),
        link: LinkInfo {
            demo: true,
            read_only: false,
            game_connected: true,
            stale: false,
            frame_age_ms: 40,
            last_error: None,
        },
        game: Some(GameInfo {
            state: Some("IN_GAME".into()),
            menu_open: false,
            mode: Some("SC_Default".into()),
        }),
        ship: Some(ShipInfo {
            name: Some("RSI Aurora Mk I MR".into()),
            class_name: Some("RSI_Aurora_MR".into()),
            manufacturer: Some("Roberts Space Industries".into()),
            vehicle_type: Some("SPACESHIP".into()),
            lights_enabled: true,
            doors: Some(DoorsInfo {
                open: Some("CLOSED".into()),
                lock: Some("UNLOCKED".into()),
            }),
            annunciators: Some(AnnunciatorsInfo {
                pwr: Some("NOMINAL".into()),
                wpn: Some("NOMINAL".into()),
                thr: Some("NOMINAL".into()),
                shld: Some("OFF".into()),
                cool: Some("NOMINAL".into()),
                qdrv: Some("NOMINAL".into()),
                radr: Some("NOMINAL".into()),
                prox: Some("NOMINAL".into()),
                hit: Some("NOMINAL".into()),
                misl: Some("NOMINAL".into()),
            }),
            flight: Some(FlightInfo {
                landed: Some(false),
                gear: Some("RETRACTED".into()),
                vtol: None,
                transformation: None,
                ifcs: Some(IfcsInfo {
                    coupled: AvailabilityInfo { enabled: true, active: true },
                    esp: AvailabilityInfo { enabled: true, active: true },
                    gravity_compensation: AvailabilityInfo { enabled: true, active: true },
                    g_safe: AvailabilityInfo { enabled: true, active: true },
                    cruise_mode: AvailabilityInfo { enabled: true, active: false },
                    spacebrake_boost: false,
                    speed_limiter: AvailabilityInfo { enabled: true, active: false },
                    proximity_assist: AvailabilityInfo { enabled: true, active: true },
                    proximity_assist_landing: AvailabilityInfo { enabled: true, active: true },
                    stability: AvailabilityInfo { enabled: true, active: true },
                    core: AvailabilityInfo { enabled: true, active: true },
                    wind_compensation: AvailabilityInfo { enabled: true, active: true },
                    command_behaviour: AvailabilityInfo { enabled: true, active: true },
                    g_safe_disabled_by_boost: false,
                    advanced_hud_scm: true,
                    advanced_hud_nav: false,
                    hud_labels: true,
                    course_prediction: false,
                }),
                instruments: Some(InstrumentsInfo {
                    speed_kmh: 428.0,
                    h2_fuel: 0.18,
                    qt_fuel: Some(0.64),
                    boost_reserves: 0.84,
                    boost_output: 0.0,
                    boost_engaged: false,
                    boost_critical: false,
                    g_current: Some(1.2),
                    g_max: Some(2.8),
                    altitude_m: Some(12_400.0),
                    radar_altitude_m: 3_200.0,
                    vertical_speed_ms: 12.0,
                    atmo_density: 0.6,
                    heading_deg: 274.0,
                }),
                light_amplification: Some(false),
            }),
            power: Some(PowerInfo {
                powerplants: true,
                engines: true,
                weapons: true,
                coolers: true,
                life_support: true,
                gravity_generators: true,
                sensors: true,
                shield_generators: false,
                shield_emitters: false,
            }),
            shields: Some(ShieldsInfo {
                level: 0.0,
                faces: Vec::new(),
            }),
            health: Some(1.0),
            master_mode: Some(MasterModeInfo {
                mode: Some("SCM".into()),
                spooled: true,
            }),
            quantum_travel: Some(QuantumInfo {
                state: Some("IDLE".into()),
                spool: 0.0,
                calibration: 0.0,
                destination: None,
                eta_seconds: None,
                remaining_distance_m: None,
            }),
        }),
        actor: Some(ActorInfo {
            player_name: Some("Pilot".into()),
            locomotion: Some("SEATED".into()),
            crew_role: Some("PILOT".into()),
            seat_name: Some("Pilot Seat".into()),
            operator_mode: Some("FLIGHT".into()),
            location: Some("Port Tressler".into()),
            location_system: Some("Stanton".into()),
            jurisdiction: Some("UEE".into()),
            armistice_zone: true,
            crime_stat: 0,
            vitals: Some(VitalsInfo {
                health: Some(0.97),
                oxygen: Some(0.98),
                hunger: Some(0.72),
                thirst: Some(0.68),
                body_temp_c: Some(36.8),
                heart_rate: Some(78.0),
                gravity_g: Some(1.0),
                pressure_atm: Some(1.0),
                intoxication_level: Some(0),
            }),
        }),
        weapons: Some(weapons_info()),
        debug: Some(DebugInfo {
            fps: Some(60.0),
            frame_time_ms: Some(16.6),
            main_thread_ms: Some(8.2),
            render_thread_ms: Some(4.1),
            gpu_ms: None,
            vram_used_mb: Some(5_600),
            vram_budget_mb: Some(8_192),
            ping_ms: Some(27.0),
            packet_loss_percent: Some(0.0),
            server_fps: Some(30.0),
        }),
        alerts: AlertsInfo::default(),
    }
}

fn weapons_info() -> WeaponsInfo {
    let items = vec![
        ("CF-227 Badger Laser Repeater", true),
        ("CF-227 Badger Laser Repeater", true),
        ("M3A Laser Cannon", true),
        ("M3A Laser Cannon", true),
    ]
    .into_iter()
    .map(|(name, ready)| WeaponItemInfo {
        name: name.to_owned(),
        is_powered: true,
        ready_to_fire: ready,
        contained_in_preset: true,
    })
    .collect();
    WeaponsInfo {
        preset_index: 0,
        preset_name: "All Weapons".into(),
        settings: WeaponsSettingsInfo {
            fallback_convergence_distance: false,
            magnified_ui: false,
            precision_lines: true,
            staggered_fire: false,
            use_lag_pips: false,
            use_single_pips: false,
            use_fading_pips: true,
            gimbals_locked: true,
        },
        items,
        decoy: Some(4),
        noise: Some(2),
    }
}

pub struct DemoState {
    snapshot: Snapshot,
    last_tick: Option<Instant>,
    last_now_ms: i64,
    phase: f32,
    quantum_phase_started_ms: Option<i64>,
}

impl DemoState {
    pub fn new(now_ms: i64) -> Self {
        Self {
            snapshot: demo_snapshot(),
            last_tick: None,
            last_now_ms: now_ms,
            phase: 0.0,
            quantum_phase_started_ms: None,
        }
    }

    pub fn snapshot_mut(&mut self) -> &mut Snapshot {
        &mut self.snapshot
    }

    pub fn snapshot(&self) -> &Snapshot {
        &self.snapshot
    }

    /// Advances the invented flight: gently oscillating instruments, slow H2 consumption and the
    /// quantum travel phases. `now_ms` also drives alert timestamps in the host loop.
    pub fn advance(&mut self, now_ms: i64) {
        let dt_ms = if self.last_tick.is_some() {
            now_ms.saturating_sub(self.last_now_ms).clamp(0, 1_000)
        } else {
            100
        };
        self.last_now_ms = now_ms;
        self.last_tick = Some(Instant::now());
        if dt_ms == 0 {
            return;
        }
        let dt = dt_ms as f64 / 1000.0;
        self.phase += dt as f32 * 0.35;

        let Some(ship) = self.snapshot.ship.as_mut() else {
            return;
        };
        let mut flight = ship.flight.as_mut();
        if let Some(inst) = flight.as_mut().and_then(|f| f.instruments.as_mut()) {
            inst.speed_kmh = (428.0 + 3.0 * self.phase.sin()).max(0.0);
            inst.heading_deg = (274.0 + 0.4 * (self.phase * 0.5).sin()).rem_euclid(360.0);
            inst.g_current = Some(1.2 + 0.05 * self.phase.cos());
            inst.altitude_m = Some(12_400.0 + 80.0 * (self.phase * 0.3).sin());
            inst.radar_altitude_m = (3_200.0 + 40.0 * (self.phase * 0.3).cos()).max(0.0);
            // Slow demo consumption: 18% -> 10% in roughly two minutes. It stops at 6% so a long
            // demo stays in the critical state instead of reaching impossible values.
            inst.h2_fuel = (inst.h2_fuel - 0.0000007 * dt_ms as f32).max(0.06);
        }

        // Quantum phase machine.
        let Some(q) = ship.quantum_travel.as_mut() else {
            return;
        };
        let phase_started = *self.quantum_phase_started_ms.get_or_insert(now_ms);
        let elapsed = (now_ms.saturating_sub(phase_started)) as f32 / 1000.0;
        match q.state.as_deref() {
            Some("ALIGNING") => {
                q.spool = (elapsed / 2.0).clamp(0.0, 1.01);
                q.calibration = (elapsed / 1.2).clamp(0.0, 1.01);
                if q.spool >= 1.0 && q.calibration >= 1.0 {
                    q.spool = 1.0;
                    q.calibration = 1.0;
                    q.state = Some("TRAVELING".into());
                    q.destination = Some("Everus Harbor".into());
                    q.eta_seconds = Some(48.0);
                    q.remaining_distance_m = Some(8_600_000.0);
                    self.quantum_phase_started_ms = Some(now_ms);
                }
            }
            Some("TRAVELING") => {
                let eta = (48.0 - elapsed).max(0.0);
                q.eta_seconds = Some(eta);
                q.remaining_distance_m = Some(8_600_000.0 * f64::from(eta / 48.0));
                if eta <= 0.0 {
                    q.state = Some("COOLDOWN".into());
                    q.spool = 0.0;
                    q.calibration = 0.0;
                    q.eta_seconds = None;
                    q.remaining_distance_m = None;
                    self.quantum_phase_started_ms = Some(now_ms);
                }
            }
            Some("COOLDOWN") => {
                if elapsed >= 3.0 {
                    q.state = Some("IDLE".into());
                    q.destination = None;
                    self.quantum_phase_started_ms = None;
                }
            }
            _ => {}
        }
    }

    /// Applies one demo command. Returns `(normalized_status, optional_message)`.
    pub fn apply_action(&mut self, action: &str, _hold_ms: Option<u32>, now_ms: i64) -> (String, Option<String>) {
        let handled = self.apply_inner(action, now_ms);
        if handled {
            ("OK".to_owned(), None)
        } else {
            (
                "UNKNOWN_ACTION".to_owned(),
                Some(crate::lfmt!("Action not available in the demo: {}", "Azione non disponibile nella demo: {}", action)),
            )
        }
    }

    fn apply_inner(&mut self, action: &str, now_ms: i64) -> bool {
        match action {
            // ---------- power ----------
            "v_power_set_shields_on" | "v_power_set_shields_off" | "v_power_toggle_shields" => {
                let on = action.ends_with("_on") || (action == "v_power_toggle_shields" && !self.shields_on());
                self.set_shields(on);
            }
            "v_power_set_weapons_on" | "v_power_set_weapons_off" | "v_power_toggle_weapons" => {
                let on = action.ends_with("_on") || (action == "v_power_toggle_weapons" && !self.weapons_on());
                self.set_weapons(on);
            }
            "v_power_set_thrusters_on" | "v_power_set_thrusters_off" | "v_power_toggle_thrusters" => {
                let Some(power) = self.snapshot.ship.as_mut().and_then(|s| s.power.as_mut()) else {
                    return true;
                };
                let on = action.ends_with("_on") || (action == "v_power_toggle_thrusters" && !power.engines);
                power.engines = on;
                if let Some(ann) = self.snapshot.ship.as_mut().and_then(|s| s.annunciators.as_mut()) {
                    ann.thr = Some(if on { "NOMINAL".into() } else { "OFF".into() });
                }
            }
            "v_power_set_on" => self.set_all_power(true),
            "v_power_set_off" => self.set_all_power(false),
            "v_power_toggle" => {
                let all_on = self
                    .snapshot
                    .ship
                    .as_ref()
                    .and_then(|s| s.power.as_ref())
                    .map(|p| {
                        p.powerplants
                            && p.engines
                            && p.weapons
                            && p.coolers
                            && p.life_support
                            && p.gravity_generators
                            && p.sensors
                            && p.shield_generators
                            && p.shield_emitters
                    })
                    .unwrap_or(false);
                self.set_all_power(!all_on);
            }

            // ---------- IFCS ----------
            a if a.starts_with("v_ifcs_") => {
                if !self.apply_ifcs_action(a) {
                    return false;
                }
            }

            // ---------- master mode / gear / atc ----------
            "v_master_mode_set_scm" => self.set_master_mode("SCM"),
            "v_master_mode_set_nav" => self.set_master_mode("NAVIGATION"),
            "v_master_mode_cycle" => {
                let current = self
                    .snapshot
                    .ship
                    .as_ref()
                    .and_then(|s| s.master_mode.as_ref())
                    .and_then(|m| m.mode.as_deref());
                let next = if current == Some("NAVIGATION") { "SCM" } else { "NAVIGATION" };
                self.set_master_mode(next);
            }
            "v_toggle_landing_system" | "v_deploy_landing_system" | "v_retract_landing_system" => {
                let Some(f) = self.snapshot.ship.as_mut().and_then(|s| s.flight.as_mut()) else {
                    return true;
                };
                let currently_deployed = f.gear.as_deref() == Some("DEPLOYED");
                let deploy = match action {
                    "v_deploy_landing_system" => true,
                    "v_retract_landing_system" => false,
                    _ => !currently_deployed,
                };
                f.gear = Some(if deploy { "DEPLOYED".into() } else { "RETRACTED".into() });
            }
            "v_atc_request" | "v_atc_loading_area_request" | "v_target_hail" | "v_invoke_ping" => {}
            "v_eject" | "v_emergency_exit" | "v_self_destruct" => {
                // Demo commands are acknowledged but deliberately do not fake a destroyed ship.
            }

            // ---------- lights / doors ----------
            "v_lights" => {
                if let Some(ship) = self.snapshot.ship.as_mut() {
                    ship.lights_enabled = !ship.lights_enabled;
                }
            }
            "v_lights_on" => self.set_lights(true),
            "v_lights_off" => self.set_lights(false),
            "v_open_all_doors" | "v_close_all_doors" | "v_toggle_all_doors" => {
                if let Some(doors) = self.snapshot.ship.as_mut().and_then(|s| s.doors.as_mut()) {
                    let opened = doors.open.as_deref() == Some("OPENED");
                    let open = match action {
                        "v_open_all_doors" => true,
                        "v_close_all_doors" => false,
                        _ => !opened,
                    };
                    doors.open = Some(if open { "OPENED".into() } else { "CLOSED".into() });
                }
            }
            "v_lock_all_doors" | "v_unlock_all_doors" | "v_toggle_all_doorlocks" => {
                if let Some(doors) = self.snapshot.ship.as_mut().and_then(|s| s.doors.as_mut()) {
                    let locked = doors.lock.as_deref() == Some("LOCKED");
                    let lock = match action {
                        "v_lock_all_doors" => true,
                        "v_unlock_all_doors" => false,
                        _ => !locked,
                    };
                    doors.lock = Some(if lock { "LOCKED".into() } else { "UNLOCKED".into() });
                }
            }

            // ---------- flight ready / quantum / operator mode ----------
            "v_flightready" => self.set_all_power(true),
            "v_toggle_qdrive_engagement" => {
                let Some(q) = self.snapshot.ship.as_mut().and_then(|s| s.quantum_travel.as_mut()) else {
                    return true;
                };
                let cancel = matches!(q.state.as_deref(), Some("ALIGNING" | "TRAVELING"));
                if cancel {
                    q.state = Some("IDLE".into());
                    q.spool = 0.0;
                    q.calibration = 0.0;
                    q.destination = None;
                    q.eta_seconds = None;
                    q.remaining_distance_m = None;
                    self.quantum_phase_started_ms = None;
                } else {
                    q.state = Some("ALIGNING".into());
                    q.spool = 0.0;
                    q.calibration = 0.0;
                    q.destination = Some("Everus Harbor".into());
                    q.eta_seconds = None;
                    q.remaining_distance_m = None;
                    self.quantum_phase_started_ms = Some(now_ms);
                }
            }
            "v_set_flight_mode" => self.set_operator_mode("FLIGHT"),
            "v_set_quantum_mode" => self.set_operator_mode("QUANTUM_NAVIGATION"),
            "v_set_guns_mode" => self.set_operator_mode("COMBAT"),
            "v_set_mining_mode" => self.set_operator_mode("MINING"),
            "v_set_salvage_mode" => self.set_operator_mode("SALVAGE"),
            "v_set_scan_mode" => self.set_operator_mode("SCANNING"),
            "v_set_refuel_mode" => self.set_operator_mode("REFUEL"),

            // ---------- weapons settings ----------
            a if a.starts_with("v_weapon_") => {
                if !self.apply_weapon_action(a) {
                    return false;
                }
            }
            _ => return false,
        }
        true
    }

    fn shields_on(&self) -> bool {
        self.snapshot
            .ship
            .as_ref()
            .and_then(|s| s.power.as_ref())
            .map(|p| p.shield_generators && p.shield_emitters)
            .unwrap_or(false)
    }

    fn weapons_on(&self) -> bool {
        self.snapshot
            .ship
            .as_ref()
            .and_then(|s| s.power.as_ref())
            .map(|p| p.weapons)
            .unwrap_or(false)
    }

    fn set_shields(&mut self, on: bool) {
        let Some(ship) = self.snapshot.ship.as_mut() else {
            return;
        };
        if let Some(power) = ship.power.as_mut() {
            power.shield_generators = on;
            power.shield_emitters = on;
        }
        if let Some(shields) = ship.shields.as_mut() {
            shields.level = if on { 1.0 } else { 0.0 };
            shields.faces = if on { vec![1.0, 1.0, 1.0, 1.0] } else { Vec::new() };
        }
        if let Some(ann) = ship.annunciators.as_mut() {
            ann.shld = Some(if on { "NOMINAL".into() } else { "OFF".into() });
        }
    }

    fn set_weapons(&mut self, on: bool) {
        if let Some(power) = self.snapshot.ship.as_mut().and_then(|s| s.power.as_mut()) {
            power.weapons = on;
        }
        if let Some(weapons) = self.snapshot.weapons.as_mut() {
            for item in &mut weapons.items {
                item.is_powered = on;
                item.ready_to_fire = on && item.contained_in_preset;
            }
        }
        if let Some(ann) = self.snapshot.ship.as_mut().and_then(|s| s.annunciators.as_mut()) {
            ann.wpn = Some(if on { "NOMINAL".into() } else { "OFF".into() });
        }
    }

    fn set_all_power(&mut self, on: bool) {
        if let Some(power) = self.snapshot.ship.as_mut().and_then(|s| s.power.as_mut()) {
            *power = PowerInfo {
                powerplants: on,
                engines: on,
                weapons: on,
                coolers: on,
                life_support: on,
                gravity_generators: on,
                sensors: on,
                shield_generators: on,
                shield_emitters: on,
            };
        }
        self.set_shields(on);
        self.set_weapons(on);
        let Some(ship) = self.snapshot.ship.as_mut() else {
            return;
        };
        if let Some(ann) = ship.annunciators.as_mut() {
            let normal = if on { "NOMINAL" } else { "OFF" };
            ann.pwr = Some(normal.into());
            ann.cool = Some(normal.into());
            ann.thr = Some(normal.into());
            ann.radr = Some(normal.into());
            ann.qdrv = Some(normal.into());
        }
    }

    fn set_master_mode(&mut self, mode: &str) {
        if let Some(mm) = self.snapshot.ship.as_mut().and_then(|s| s.master_mode.as_mut()) {
            mm.mode = Some(mode.to_owned());
            mm.spooled = true;
        }
    }

    fn set_lights(&mut self, on: bool) {
        if let Some(ship) = self.snapshot.ship.as_mut() {
            ship.lights_enabled = on;
        }
    }

    fn set_operator_mode(&mut self, mode: &str) {
        if let Some(actor) = self.snapshot.actor.as_mut() {
            actor.operator_mode = Some(mode.to_owned());
        }
    }

    fn apply_ifcs_action(&mut self, action: &str) -> bool {
        let Some(ifcs) = self
            .snapshot
            .ship
            .as_mut()
            .and_then(|s| s.flight.as_mut())
            .and_then(|f| f.ifcs.as_mut())
        else {
            return false;
        };
        if action == "v_ifcs_toggle_esp" {
            ifcs.esp.active = !ifcs.esp.active;
            return true;
        }
        let setting = if let Some(prefix) = action.strip_suffix("_toggle") {
            prefix
        } else if let Some(prefix) = action.strip_suffix("_on") {
            prefix
        } else if let Some(prefix) = action.strip_suffix("_off") {
            prefix
        } else {
            return false;
        };
        let on = action.ends_with("_on");
        let off = action.ends_with("_off");
        let toggle = action.ends_with("_toggle");
        let set = |a: &mut AvailabilityInfo| {
            if on {
                a.active = true;
            } else if off {
                a.active = false;
            } else if toggle {
                a.active = !a.active;
            }
        };
        match setting {
            "v_ifcs_vector_decoupling" => {
                // "decoupling on" means coupled = false.
                if on {
                    ifcs.coupled.active = false;
                } else if off {
                    ifcs.coupled.active = true;
                } else if toggle {
                    ifcs.coupled.active = !ifcs.coupled.active;
                }
            }
            "v_ifcs_toggle_esp" | "v_ifcs_esp" => {
                if toggle {
                    ifcs.esp.active = !ifcs.esp.active;
                } else {
                    set(&mut ifcs.esp);
                }
            }
            "v_ifcs_gsafe" => set(&mut ifcs.g_safe),
            "v_ifcs_gravity_compensation" => set(&mut ifcs.gravity_compensation),
            "v_ifcs_speed_limiter" => set(&mut ifcs.speed_limiter),
            "v_ifcs_proximity_assist" => set(&mut ifcs.proximity_assist),
            "v_ifcs_stability" => set(&mut ifcs.stability),
            "v_ifcs_core" => set(&mut ifcs.core),
            "v_ifcs_wind_compensation" => set(&mut ifcs.wind_compensation),
            _ => return false,
        }
        true
    }

    fn apply_weapon_action(&mut self, action: &str) -> bool {
        let Some(weapons) = self.snapshot.weapons.as_mut() else {
            return false;
        };
        let s = &mut weapons.settings;
        match action {
            "v_weapon_gimbals_state_set_locked" => s.gimbals_locked = true,
            "v_weapon_gimbals_state_set_unlocked" => s.gimbals_locked = false,
            "v_weapon_gimbals_state_toggle" => s.gimbals_locked = !s.gimbals_locked,
            "v_weapon_staggered_fire_on" => s.staggered_fire = true,
            "v_weapon_staggered_fire_off" => s.staggered_fire = false,
            "v_weapon_staggered_fire_toggle" => s.staggered_fire = !s.staggered_fire,
            "v_weapon_pip_set_lag" => s.use_lag_pips = true,
            "v_weapon_pip_set_lead" => s.use_lag_pips = false,
            "v_weapon_pip_toggle_lead_lag" => s.use_lag_pips = !s.use_lag_pips,
            "v_weapon_pip_fade_on" => s.use_fading_pips = true,
            "v_weapon_pip_fade_off" => s.use_fading_pips = false,
            "v_weapon_pip_fade_toggle" => s.use_fading_pips = !s.use_fading_pips,
            "v_weapon_pip_combination_type_set_single" => s.use_single_pips = true,
            "v_weapon_pip_combination_type_set_combined_weapon_group" => s.use_single_pips = false,
            "v_weapon_pip_combination_type_toggle" => s.use_single_pips = !s.use_single_pips,
            "v_weapon_pip_prec_line_on" => s.precision_lines = true,
            "v_weapon_pip_prec_line_off" => s.precision_lines = false,
            "v_weapon_pip_prec_line_toggle" => s.precision_lines = !s.precision_lines,
            "v_weapon_ui_scale_on" => s.magnified_ui = true,
            "v_weapon_ui_scale_off" => s.magnified_ui = false,
            "v_weapon_ui_scale_toggle" => s.magnified_ui = !s.magnified_ui,
            _ => return false,
        }
        true
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn demo_allowlist_matches_handled_actions() {
        let mut demo = DemoState::new(0);
        for (name, _, holdable) in DEMO_ACTIONS {
            let (status, _) = demo.apply_action(name, if *holdable { Some(500) } else { None }, 0);
            assert_eq!(status, "OK", "action {name} listed but not handled");
        }
        let (status, _) = demo.apply_action("v_made_up", None, 13_000);
        assert_eq!(status, "UNKNOWN_ACTION");
    }

    #[test]
    fn shield_and_weapon_toggles_update_live_state() {
        let mut demo = DemoState::new(0);
        let (status, _) = demo.apply_action("v_power_set_shields_on", None, 0);
        assert_eq!(status, "OK");
        let ship = demo.snapshot().ship.as_ref().unwrap();
        assert!(ship.power.as_ref().unwrap().shield_generators);
        assert_eq!(ship.shields.as_ref().unwrap().level, 1.0);
        assert_eq!(ship.shields.as_ref().unwrap().faces.len(), 4);

        demo.apply_action("v_power_set_weapons_off", None, 0);
        let w = demo.snapshot().weapons.as_ref().unwrap();
        assert!(w.items.iter().all(|i| !i.is_powered && !i.ready_to_fire));

        demo.apply_action("v_power_toggle_weapons", None, 0);
        let w = demo.snapshot().weapons.as_ref().unwrap();
        assert!(w.items.iter().all(|i| i.is_powered && i.ready_to_fire));
    }

    #[test]
    fn quantum_command_runs_through_phases() {
        let mut demo = DemoState::new(1_000);
        demo.apply_action("v_toggle_qdrive_engagement", None, 1_000);
        assert_eq!(demo.snapshot().ship.as_ref().unwrap().quantum_travel.as_ref().unwrap().state.as_deref(), Some("ALIGNING"));
        demo.advance(1_100);
        demo.advance(1_300);
        demo.advance(2_300);
        demo.advance(3_400);
        let state = demo.snapshot().ship.as_ref().unwrap().quantum_travel.as_ref().unwrap().state.clone();
        assert_eq!(state.as_deref(), Some("TRAVELING"));
        // Cancel while travelling returns to idle.
        demo.apply_action("v_toggle_qdrive_engagement", None, 3_500);
        let q = demo.snapshot().ship.as_ref().unwrap().quantum_travel.as_ref().unwrap();
        assert_eq!(q.state.as_deref(), Some("IDLE"));
        assert!(q.destination.is_none());
    }

    #[test]
    fn gear_and_lights_follow_state() {
        let mut demo = DemoState::new(0);
        demo.apply_action("v_toggle_landing_system", None, 0);
        assert_eq!(demo.snapshot().ship.as_ref().unwrap().flight.as_ref().unwrap().gear.as_deref(), Some("DEPLOYED"));
        demo.apply_action("v_lights_off", None, 0);
        assert!(!demo.snapshot().ship.as_ref().unwrap().lights_enabled);
        demo.apply_action("v_lights", None, 0);
        assert!(demo.snapshot().ship.as_ref().unwrap().lights_enabled);
    }
}
