//! Converts the official protobuf telemetry frame into the normalized wire snapshot. Nothing is
//! invented here: absent optional fields stay `None`, and unknown enum values become `None`.

use sc_telemetry_proto::v1::{self as pb};

use crate::model::*;

macro_rules! norm_enum {
    ($ty:path, $raw:expr, $prefix:expr) => {
        <$ty>::try_from($raw)
            .ok()
            .and_then(|v| enum_suffix(v.as_str_name(), $prefix))
    };
}


fn opt_string(value: &str) -> Option<String> {
    let t = value.trim();
    if t.is_empty() {
        None
    } else {
        Some(t.to_owned())
    }
}

fn avail(value: &Option<pb::Availability>) -> AvailabilityInfo {
    value
        .as_ref()
        .map(|a| AvailabilityInfo {
            enabled: a.enabled,
            active: a.active,
        })
        .unwrap_or_default()
}

fn gauge_ratio(value: &Option<pb::Gauge>) -> Option<f32> {
    let g = value.as_ref()?;
    (g.max.is_finite() && g.max > 0.0 && g.current.is_finite()).then_some((g.current / g.max).clamp(0.0, 1.0))
}

pub fn from_frame(frame: &pb::TelemetryStreamResponse) -> Snapshot {
    Snapshot {
        v: PROTOCOL_VERSION,
        seq: 0,
        ts_ms: 0,
        frame_seq: frame.header.as_ref().map(|h| h.sequence),
        link: LinkInfo::default(),
        game: frame.game.as_ref().map(game_info),
        ship: frame.vehicle.as_ref().and_then(|v| v.state.as_ref()).map(ship_info),
        actor: frame.actor.as_ref().map(actor_info),
        weapons: frame.weapons.as_ref().map(weapons_info),
        debug: frame.game.as_ref().and_then(|g| g.debug.as_ref()).map(debug_info),
        alerts: AlertsInfo::default(),
    }
}

/// Snapshot used when there is no live frame yet. All telemetry blocks are absent so the tablet
/// shows placeholders instead of invented zeros.
pub fn placeholder() -> Snapshot {
    Snapshot {
        v: PROTOCOL_VERSION,
        ..Default::default()
    }
}

fn game_info(game: &pb::GameFrame) -> GameInfo {
    GameInfo {
        state: norm_enum!(pb::GameState, game.state, "GAME_STATE_"),
        menu_open: game.menu_open,
        mode: opt_string(&game.game_mode),
    }
}

fn ship_info(vehicle: &pb::VehicleState) -> ShipInfo {
    ShipInfo {
        name: opt_string(&vehicle.name).or_else(|| opt_string(&vehicle.class_name)),
        class_name: opt_string(&vehicle.class_name),
        manufacturer: opt_string(&vehicle.manufacturer),
        vehicle_type: norm_enum!(pb::VehicleType, vehicle.r#type, "VEHICLE_TYPE_"),
        lights_enabled: vehicle.lights_enabled,
        doors: vehicle.doors.as_ref().map(|d| DoorsInfo {
            open: norm_enum!(pb::vehicle_door_state::DoorOpenState, d.open_state, "DOOR_OPEN_STATE_"),
            lock: norm_enum!(pb::vehicle_door_state::DoorLockState, d.lock_state, "DOOR_LOCK_STATE_"),
        }),
        annunciators: vehicle.annunciators.as_ref().map(annunciators_info),
        flight: vehicle.flight.as_ref().map(flight_info),
        power: vehicle.power.as_ref().map(power_info),
        shields: vehicle.shields.as_ref().map(|s| ShieldsInfo {
            level: s.level.clamp(0.0, 1.0),
            faces: s.faces.iter().map(|f| f.clamp(0.0, 1.0)).collect(),
        }),
        health: vehicle.health.filter(|h| h.is_finite()).map(|h| h.clamp(0.0, 1.0)),
        master_mode: vehicle.master_mode.as_ref().map(|m| MasterModeInfo {
            mode: norm_enum!(pb::VehicleMasterMode, m.mode, "VEHICLE_MASTER_MODE_"),
            spooled: m.spooled,
        }),
        quantum_travel: vehicle.quantum_travel.as_ref().map(|q| QuantumInfo {
            state: norm_enum!(pb::QuantumTravelState, q.state, "QUANTUM_TRAVEL_STATE_"),
            spool: q.spool_ratio.clamp(0.0, 1.0),
            calibration: q.calibration_ratio.clamp(0.0, 1.0),
            destination: q
                .destination
                .as_ref()
                .and_then(|d| opt_string(&d.display_name).or_else(|| opt_string(&d.id))),
            eta_seconds: q.eta_seconds.filter(|v| v.is_finite() && *v >= 0.0),
            remaining_distance_m: q.remaining_distance_m.filter(|v| v.is_finite() && *v >= 0.0),
        }),
    }
}

fn power_info(p: &pb::VehiclePowerState) -> PowerInfo {
    PowerInfo {
        powerplants: p.powerplants,
        engines: p.engines,
        weapons: p.weapons,
        coolers: p.coolers,
        life_support: p.life_support,
        gravity_generators: p.gravity_generators,
        sensors: p.sensors,
        shield_generators: p.shield_generators,
        shield_emitters: p.shield_emitters,
    }
}

fn annunciators_info(a: &pb::VehicleAnnunciator) -> AnnunciatorsInfo {
    macro_rules! ann {
        ($field:ident) => {
            norm_enum!(pb::vehicle_annunciator::AnnunciatorState, a.$field, "ANNUNCIATOR_STATE_")
        };
    }
    AnnunciatorsInfo {
        pwr: ann!(pwr),
        wpn: ann!(wpn),
        thr: ann!(thr),
        shld: ann!(shld),
        cool: ann!(cool),
        qdrv: ann!(qdrv),
        radr: ann!(radr),
        prox: ann!(prox),
        hit: ann!(hit),
        misl: ann!(misl),
    }
}

fn flight_info(f: &pb::VehicleFlight) -> FlightInfo {
    let (landed, gear, vtol, transformation) = match f.state.as_ref() {
        Some(s) => (
            Some(s.is_landed),
            s.gear.and_then(|g| {
                enum_suffix(
                    pb::VehicleComponentDeploymentState::try_from(g)
                        .ok()?
                        .as_str_name(),
                    "VEHICLE_COMPONENT_DEPLOYMENT_STATE_",
                )
            }),
            s.vtol.and_then(|g| {
                enum_suffix(
                    pb::VehicleComponentDeploymentState::try_from(g)
                        .ok()?
                        .as_str_name(),
                    "VEHICLE_COMPONENT_DEPLOYMENT_STATE_",
                )
            }),
            s.transformation.and_then(|g| {
                enum_suffix(
                    pb::VehicleComponentDeploymentState::try_from(g)
                        .ok()?
                        .as_str_name(),
                    "VEHICLE_COMPONENT_DEPLOYMENT_STATE_",
                )
            }),
        ),
        None => (None, None, None, None),
    };
    let (ifcs, light_amplification) = match f.settings.as_ref() {
        Some(s) => (
            Some(IfcsInfo {
                coupled: avail(&s.ifcs_coupled),
                esp: avail(&s.ifcs_esp),
                gravity_compensation: avail(&s.ifcs_gravity_compensation),
                g_safe: avail(&s.ifcs_g_safe),
                cruise_mode: avail(&s.ifcs_cruise_mode),
                spacebrake_boost: s.ifcs_spacebreak_enables_boost,
                speed_limiter: avail(&s.ifcs_speed_limiter),
                proximity_assist: avail(&s.ifcs_proximity_assist),
                proximity_assist_landing: avail(&s.ifcs_proximity_assist_landing),
                stability: avail(&s.ifcs_stability),
                core: avail(&s.ifcs_core),
                wind_compensation: avail(&s.ifcs_wind_compensation),
                command_behaviour: avail(&s.ifcs_command_behaviour),
                g_safe_disabled_by_boost: s.ifcs_g_safe_disabled_by_boost,
                advanced_hud_scm: s.advanced_hud_enabled_scm,
                advanced_hud_nav: s.advanced_hud_enabled_nav,
                hud_labels: s.advanced_hud_labels,
                course_prediction: s.course_prediction,
            }),
            Some(s.flight_light_amplification),
        ),
        None => (None, None),
    };
    FlightInfo {
        landed,
        gear,
        vtol,
        transformation,
        ifcs,
        instruments: f.instruments.as_ref().map(instruments_info),
        light_amplification,
    }
}

fn instruments_info(i: &pb::VehicleFlightInstruments) -> InstrumentsInfo {
    let g = i.g_meter.as_ref();
    InstrumentsInfo {
        speed_kmh: i.speed * 3.6,
        h2_fuel: i.hydrogen_fuel.clamp(0.0, 1.0),
        qt_fuel: i.quantum_fuel.filter(|v| v.is_finite()).map(|v| v.clamp(0.0, 1.0)),
        boost_reserves: i.boost.as_ref().map(|b| b.reserves.clamp(0.0, 1.0)).unwrap_or(0.0),
        boost_output: i.boost.as_ref().map(|b| b.output.clamp(0.0, 1.0)).unwrap_or(0.0),
        boost_engaged: i.boost.as_ref().map(|b| b.engaged).unwrap_or(false),
        boost_critical: i.boost.as_ref().map(|b| b.critical).unwrap_or(false),
        g_current: g.and_then(|g| g.current.is_finite().then_some(g.current)),
        g_max: g.and_then(|g| g.max.is_finite().then_some(g.max)),
        altitude_m: i.altitude.filter(|v| v.is_finite()),
        radar_altitude_m: i.radar_altitude,
        vertical_speed_ms: i.vertical_speed_indicator,
        atmo_density: i.atmospheric_density,
        heading_deg: i.heading,
    }
}

fn weapons_info(w: &pb::WeaponsFrame) -> WeaponsInfo {
    let s = w.settings.clone().unwrap_or_default();
    let items = w
        .weapons
        .iter()
        .map(|item| WeaponItemInfo {
            name: item.name.clone(),
            is_powered: item.is_powered,
            ready_to_fire: item.ready_to_fire,
            contained_in_preset: item.contained_in_preset,
        })
        .collect();
    let mut decoy_seen = false;
    let mut noise_seen = false;
    let mut decoy = 0u32;
    let mut noise = 0u32;
    for pod in &w.countermeasures {
        match pb::countermeasures::CountermeasureType::try_from(pod.r#type).ok() {
            Some(pb::countermeasures::CountermeasureType::Decoy) => {
                decoy_seen = true;
                decoy = decoy.saturating_add(pod.amount);
            }
            Some(pb::countermeasures::CountermeasureType::Noise) => {
                noise_seen = true;
                noise = noise.saturating_add(pod.amount);
            }
            _ => {}
        }
    }
    WeaponsInfo {
        preset_index: w.preset_index,
        preset_name: w.preset_name.trim().to_owned(),
        settings: WeaponsSettingsInfo {
            fallback_convergence_distance: s.fallback_convergence_distance,
            magnified_ui: s.magnified_ui,
            precision_lines: s.precision_lines,
            staggered_fire: s.staggered_fire,
            use_lag_pips: s.use_lag_pips,
            use_single_pips: s.use_single_pips,
            use_fading_pips: s.use_fading_pips,
            gimbals_locked: s.gimbals_locked,
        },
        items,
        decoy: decoy_seen.then_some(decoy),
        noise: noise_seen.then_some(noise),
    }
}

fn actor_info(frame: &pb::ActorFrame) -> ActorInfo {
    let state = frame.state.as_ref();
    let (player_name, locomotion, crew_role, seat_name, operator_mode, location, system, jurisdiction, armistice, crime_stat) =
        match state {
            Some(s) => {
                let (location, system, jurisdiction, armistice) = match s.location.as_ref() {
                    Some(loc) => {
                        let local = loc
                            .hierarchy
                            .last()
                            .and_then(|n| opt_string(&n.display_name).or_else(|| opt_string(&n.id)));
                        let sys = loc
                            .hierarchy
                            .first()
                            .and_then(|n| opt_string(&n.display_name).or_else(|| opt_string(&n.id)));
                        let juris = loc.jurisdiction.as_ref().and_then(|j| opt_string(&j.display_name).or_else(|| opt_string(&j.id)));
                        (local, sys, juris, loc.armistice_zone)
                    }
                    None => (None, None, None, false),
                };
                (
                    opt_string(&s.player_name),
                    norm_enum!(pb::ActorLocomotionState, s.locomotion, "ACTOR_LOCOMOTION_STATE_"),
                    norm_enum!(pb::ActorCrewRole, s.crew_role, "ACTOR_CREW_ROLE_"),
                    opt_string(&s.seat_name),
                    s.operator_mode.and_then(|m| {
                        enum_suffix(
                            pb::ActorOperatorMode::try_from(m).ok()?.as_str_name(),
                            "ACTOR_OPERATOR_MODE_",
                        )
                    }),
                    location,
                    system,
                    jurisdiction,
                    armistice,
                    s.crime_stat,
                )
            }
            None => (None, None, None, None, None, None, None, None, false, 0),
        };
    ActorInfo {
        player_name,
        locomotion,
        crew_role,
        seat_name,
        operator_mode,
        location,
        location_system: system,
        jurisdiction,
        armistice_zone: armistice,
        crime_stat,
        vitals: frame.vitals.as_ref().map(|v| VitalsInfo {
            health: gauge_ratio(&v.health),
            oxygen: gauge_ratio(&v.oxygen),
            hunger: gauge_ratio(&v.hunger),
            thirst: gauge_ratio(&v.thirst),
            body_temp_c: v.body_temperature.as_ref().map(|g| g.current),
            heart_rate: Some(v.heart_rate),
            gravity_g: Some(v.gravity),
            pressure_atm: Some(v.pressure),
            intoxication_level: Some(v.intoxication_level),
        }),
    }
}

fn debug_info(d: &pb::GameDebugInfo) -> DebugInfo {
    DebugInfo {
        fps: Some(d.fps),
        frame_time_ms: Some(d.frame_time_ms),
        main_thread_ms: Some(d.main_thread_ms),
        render_thread_ms: Some(d.render_thread_ms),
        gpu_ms: d.gpu_ms,
        vram_used_mb: d.vram.as_ref().map(|v| v.used_mb),
        vram_budget_mb: d.vram.as_ref().map(|v| v.budget_mb),
        ping_ms: d.network.as_ref().map(|n| n.ping_ms),
        packet_loss_percent: d.network.as_ref().map(|n| n.packet_loss_percent),
        server_fps: d.server.as_ref().map(|s| s.fps),
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use sc_telemetry_proto::v1::{
        vehicle_annunciator::AnnunciatorState,
        ActorFrame, ActorLocomotionState, ActorState, Availability, FrameHeader, GameFrame, GameState, Gauge,
        TelemetryStreamResponse, VehicleAnnunciator, VehicleComponentDeploymentState, VehicleDoorState, VehicleFlight,
        VehicleFlightInstruments, VehicleFlightState, VehicleFrame, VehicleMasterMode, VehicleMasterModeState,
        VehiclePowerState, VehicleShields, VehicleState, VehicleThrusterBoost, VehicleType,
    };

    fn sample() -> TelemetryStreamResponse {
        TelemetryStreamResponse {
            header: Some(FrameHeader {
                sequence: 42,
                game_time_unix_ms: 1_700_000_000_000,
            }),
            vehicle: Some(VehicleFrame {
                state: Some(VehicleState {
                    name: "RSI Aurora Mk I MR".into(),
                    class_name: "RSI_Aurora_MR".into(),
                    manufacturer: "Roberts Space Industries".into(),
                    r#type: VehicleType::Spaceship as i32,
                    lights_enabled: true,
                    doors: Some(VehicleDoorState {
                        open_state: 2,
                        lock_state: 1,
                    }),
                    annunciators: Some(VehicleAnnunciator {
                        pwr: AnnunciatorState::Nominal as i32,
                        shld: AnnunciatorState::MajorOn as i32,
                        ..Default::default()
                    }),
                    flight: Some(VehicleFlight {
                        state: Some(VehicleFlightState {
                            is_landed: false,
                            gear: Some(VehicleComponentDeploymentState::Retracted as i32),
                            ..Default::default()
                        }),
                        settings: Some(pb::VehicleFlightSettings {
                            ifcs_coupled: Some(Availability { enabled: true, active: true }),
                            ..Default::default()
                        }),
                        instruments: Some(VehicleFlightInstruments {
                            speed: 100.0,
                            hydrogen_fuel: 0.18,
                            quantum_fuel: Some(0.64),
                            g_meter: Some(Gauge { current: 1.2, max: 9.0 }),
                            boost: Some(VehicleThrusterBoost {
                                engaged: false,
                                output: 0.0,
                                reserves: 0.84,
                                critical: false,
                            }),
                            altitude: Some(12_400.0),
                            radar_altitude: 3_200.0,
                            vertical_speed_indicator: 12.0,
                            atmospheric_density: 0.6,
                            heading: 274.0,
                        }),
                    }),
                    power: Some(VehiclePowerState {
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
                    shields: Some(VehicleShields {
                        level: 0.0,
                        faces: vec![0.0, 0.0, 0.0, 0.0],
                    }),
                    health: Some(0.75),
                    master_mode: Some(VehicleMasterModeState {
                        mode: VehicleMasterMode::Scm as i32,
                        spooled: true,
                    }),
                    quantum_travel: None,
                }),
            }),
            weapons: None,
            events: None,
            actor: Some(ActorFrame {
                vitals: Some(pb::ActorVitals {
                    health: Some(Gauge { current: 90.0, max: 100.0 }),
                    oxygen: Some(Gauge { current: 45.0, max: 100.0 }),
                    ..Default::default()
                }),
                state: Some(ActorState {
                    locomotion: ActorLocomotionState::Seated as i32,
                    crew_role: 1,
                    operator_mode: Some(2),
                    crime_stat: 0,
                    ..Default::default()
                }),
                environment: None,
            }),
            force_feedback: None,
            turret: None,
            game: Some(GameFrame {
                state: GameState::InGame as i32,
                menu_open: false,
                game_mode: "SC_Default".into(),
                debug: None,
            }),
        }
    }

    #[test]
    fn normalizes_units_and_enum_names() {
        let s = from_frame(&sample());
        assert_eq!(s.frame_seq, Some(42));
        assert_eq!(s.game.as_ref().unwrap().state.as_deref(), Some("IN_GAME"));
        let ship = s.ship.as_ref().unwrap();
        assert_eq!(ship.master_mode.as_ref().unwrap().mode.as_deref(), Some("SCM"));
        assert_eq!(ship.vehicle_type.as_deref(), Some("SPACESHIP"));
        assert_eq!(ship.flight.as_ref().unwrap().gear.as_deref(), Some("RETRACTED"));
        assert_eq!(ship.flight.as_ref().unwrap().landed, Some(false));
        assert_eq!(ship.flight.as_ref().unwrap().ifcs.as_ref().unwrap().coupled.active, true);
        assert_eq!(ship.flight.as_ref().unwrap().instruments.as_ref().unwrap().speed_kmh, 360.0);
        assert_eq!(ship.annunciators.as_ref().unwrap().shld.as_deref(), Some("MAJOR_ON"));
        assert_eq!(ship.annunciators.as_ref().unwrap().hit, None);
        assert_eq!(ship.power.as_ref().unwrap().shield_generators, false);
        let actor = s.actor.as_ref().unwrap();
        assert_eq!(actor.locomotion.as_deref(), Some("SEATED"));
        assert_eq!(actor.operator_mode.as_deref(), Some("FLIGHT"));
        assert_eq!(actor.vitals.as_ref().unwrap().health, Some(0.9));
        assert_eq!(actor.vitals.as_ref().unwrap().oxygen, Some(0.45));
    }

    #[test]
    fn empty_frame_yields_absent_blocks() {
        let s = from_frame(&TelemetryStreamResponse::default());
        assert!(s.game.is_none());
        assert!(s.ship.is_none());
        assert!(s.actor.is_none());
        assert!(s.weapons.is_none());
        assert!(placeholder().ship.is_none());
    }
}
