# Alarms

**English** | [Italiano](ALERTS.it.md)

Alarms are evaluated by the Host's Alert Engine at each 10 Hz tick. The app receives already-computed alarm state inside each snapshot and is responsible only for presentation, acknowledgement, snoozing and local notifications. Alarm titles, details, rule titles/descriptions and TTS text follow the Host operating-system language (English default, Italian when the Host OS is Italian).

## 1. State machine

For each rule:

```text
Inactive ──condition true──▶ Pending (enterDelayMs) ──condition still true──▶ Active
   ▲                                  │                                        │
   └─────────── condition false ──────┴────────── condition false ─────────────┘
                                                                                │
Active ──ack──▶ Acknowledged ──(no reminders)──▶ ... ──condition false──▶ Resolved (history)
Active ──snooze N min──▶ Snoozed ──expiry──▶ Active with a new notification
Active warning ──value below critical threshold──▶ Active critical, re-armed, new notification
```

- **Debounce:** the condition must stay true for `enterDelayMs` before an alarm is created. Returning to normal clears the timer.
- **Hysteresis:** for threshold rules, an active rule resolves only when the value rises above `warningThreshold + hysteresis`. Between the critical threshold and the warning threshold the alarm downgrades from critical to warning without resolving.
- **Escalation:** if an active or acknowledged alarm goes from warning to critical, it is re-armed (ack and snooze cleared), `notifySeq` increases and the tablet rings again.
- **Acknowledgement:** `ack` stops reminders and sets state `acknowledged`; the banner stays visible until the condition clears.
- **Snooze:** `snooze` (1–60 minutes, the app uses 2) hides the banner and stops reminders; when it expires the alarm becomes active again and `notifySeq` increases.
- **Reminders:** if `notify.repeatAudio` is true and `reminderSecs > 0`, the Host bumps `notifySeq` every interval while the alarm is active, unacknowledged and not snoozed.
- **Missing data:** a rule never fires when a required value is `None`. Absent data is not zero.
- **Contexts:** rules fire only when at least one configured context is active in the current snapshot:
  - `inFlight`: ship present, `landed == false`, game `IN_GAME`, menu closed;
  - `landed`: ship present, `landed == true`, game `IN_GAME`, menu closed;
  - `onFoot`: actor on foot or EVA, game `IN_GAME`, menu closed;
  - `combat`: `inFlight` and (`operatorMode` in `COMBAT`/`MISSILE`/`TURRET` or `crewRole == GUNNER`).

  Open menu, front-end and loading satisfy no context and suspend every rule.

### Stale telemetry

If the Host receives no fresh frames (no session, SDK state not `connected`, last frame older than 2 s), rules are not evaluated: pending timers are cleared, rule reminders are paused and a system alarm `Telemetry out of date` (warning, Italian: `Telemetria non aggiornata`) appears. When frames return:

1. the system alarm moves to history as resolved;
2. an information entry `Telemetry restored` is added (no sound);
3. rules restart from their activation delays.

Independently, the app shows a local banner if the WSS socket delivers no snapshot for more than 2.3 s and forces reconnect after 4.8 s.

## 2. Default pack

Thresholds and timings are initial proposals to tune in flight. They can be edited from the tablet's **Log** screen (Italian: **Log**) and are persisted by the Host in `config.json`.

| ID | Title (EN / IT) | Type | Thresholds / condition | Contexts | Delay | Reminder | Notes |
|---|---|---|---|---|---|---|---|
| `fuel.h2.low` | Hydrogen fuel / Carburante H2 | threshold | warning ≤25%, critical ≤10%, hysteresis +5% | in flight, landed | 1.0 s | 2 min | `hydrogen_fuel` 0..1 |
| `fuel.qt.low` | Quantum fuel / Carburante QT | threshold | warning ≤20%, critical ≤5%, hysteresis +5% | in flight, landed | 1.0 s | 3 min | skipped when `quantum_fuel` is absent (ships without QT drive) |
| `shield.disabled` | Shields disabled / Scudi disabilitati | boolean | shields present and (generators OFF or emitters OFF) | in flight | 1.0 s | 30 s | critical; absent if the frame has no shield block |
| `shield.low` | Shields below threshold / Scudi sotto soglia | threshold | warning ≤20%, critical ≤5%, hysteresis +5% | in flight | 0.5 s | 1 min | evaluated only with generators and emitters ON, so it never overlaps `shield.disabled` |
| `hull.low` | Hull below threshold / Scafo sotto soglia | threshold | warning ≤35%, critical ≤15%, hysteresis +5% | in flight | 1.0 s | 2 min | skipped when `vehicle.health` is absent |
| `threat.missile` | Incoming missile / Missile in arrivo | boolean | `misl` annunciator in major/minor alarm | in flight, landed | 0 s | — | critical |
| `threat.hit` | Under fire / Impatto subito | boolean | `hit` annunciator in major/minor alarm | in flight, landed | 0 s | — | warning |
| `threat.proximity` | Proximity / Prossimità | boolean | `prox` annunciator in major/minor alarm | in flight, landed | 0 s | — | warning |
| `boost.critical` | Boost depleted / Boost esaurito | boolean | `boost.critical == true` | in flight | 0 s | — | warning |
| `systems.off` | Propulsion offline / Propulsione offline | boolean | reactors OFF, engines OFF or IFCS core enabled but inactive | in flight | 1.0 s | 1 min | critical; detail lists causes |
| `pilot.oxygen.low` | Low oxygen / Ossigeno basso | threshold | warning ≤25%, critical ≤10%, hysteresis +5% | on foot | 1.0 s | 1 min | `current/max` ratio |
| `pilot.health.low` | Low health / Salute bassa | threshold | warning ≤30%, critical ≤15%, hysteresis +5% | on foot | 1.0 s | 2 min | `current/max` ratio |
| `combat.weapons_not_ready` | Weapons not ready / Armi non pronte | boolean | 0 ready weapons out of N>0 | combat | 1.0 s | 1 min | no sound by default |
| `combat.countermeasures_empty` | Countermeasures depleted / Contromisure esaurite | boolean | decoy == 0 or noise == 0 (present values only) | combat | 1.0 s | 1 min | no sound by default; an absent type is not zero |

Annunciator states treated as “in alarm”: `MINOR_FLASHING`, `MINOR_ON`, `MAJOR_FLASHING`, `MAJOR_ON`. `NOMINAL`, `OFF` and `UNSPECIFIED` are not alarms.

### Notification channels

Every rule has four switches: `sound` (notification tone), `vibration` (pattern), `tts` (voice), `repeatAudio` (enables periodic reminders; without it `reminderSecs` produces no new notifications). Defaults: sound and vibration on, TTS off, reminders on for fuel, shields, hull, propulsion and pilot vitals; threat and combat rules do not repeat.

### System alarms

- `system.link`: `Telemetry out of date` (Italian: `Telemetria non aggiornata`), warning, with the current reason (game not connected, connecting, game unreachable, waiting for frames, data no longer fresh, passphrase refused). Not editable in the rule editor.
- `system.restored`: informational resolved entry (Italian: `Telemetria ristabilita`), added to history when telemetry becomes fresh again.

## 3. Editing rules

The tablet editor sends `updateRule` with the whole rule. The Host applies `sanitize_rule`:

- identity, title, description, family, type and unit always come from the built-in default pack; unknown IDs are rejected;
- `warningThreshold` ∈ [0.01, 1.0]; `criticalThreshold` ∈ [0, warning]; `hysteresis` ∈ [0, 0.25]; rounded to 3 decimals;
- `enterDelayMs` ∈ [0, 10000]; `reminderSecs` ∈ [0, 3600];
- `contexts` is filtered to the four known contexts, duplicates removed;
- the four notification switches are copied.

Sanitised rules are saved in `config.json` and the updated catalogue is sent to all tablets. At startup `merge_saved` combines saved rules with the default pack, so new built-in rules are added automatically. Catalogue text is localised by the Host OS language (`rules::localized_rules`).

## 4. To validate in flight

The live session with real frames is active; these assumptions were designed from the proto schema and SDK documentation and still need tuning across ships and game builds:

- exact semantics of `MISL`, `HIT`, `PROX` annunciators (flashing/steady, persistence after a single event);
- inclusion of the `VehicleShields` block when generators or emitters are off: `shield.disabled` requires the block to exist to tell “shields off” from “ship without shields”;
- propagation delay between a command (`TriggerGameAction`) and the state update in the snapshot (the UI waits and never flips a toggle by itself);
- possible differences between `v_power_set_thrusters_*` and the `engines` group in `VehiclePowerState`;
- real `boost.critical` behaviour and H2/QT consumption to tune thresholds.

## 5. Future ideas

- per-ship-class threshold profiles (fighter vs freighter);
- rules for landing gear deployed in flight, temperature, radiation and hydration;
- grouping multiple rules into one visual family (e.g. “Shields” with an overall state);
- local sharing of rule packs between tablets through a signed file;
- optional log export only when requested by the player.
