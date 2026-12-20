# Architecture

**English** | [Italiano](ARCHITECTURE.it.md)

## 1. Overview

```text
┌──────────────────────── Player's PC ─────────────────────────┐
│  Star Citizen (native or under Wine/Proton)                  │
│       │ local gRPC, 127.0.0.1:2942, ~20 Hz, Bearer passphrase │
│       ▼                                                      │
│  StarPanels Host (Rust, one binary for Windows and Linux)    │
│   • pinned CIG SDK (sc-telemetry-proto, sc-telemetry-client) │
│   • frame normalisation → Snapshot JSON (null ≠ 0)           │
│   • Alert Engine (rules, hysteresis, ack, snooze, reminders) │
│   • Action Engine (live allowlist, 200 ms limit, hold, RO)   │
│   • WSS/TLS server on the LAN + pairing + token hashes       │
│   • admin HTTP dashboard on 127.0.0.1:4780 only              │
│       │ local WSS, self-signed certificate pinned by SHA-256 │
└───────┼──────────────────────────────────────────────────────┘
        ▼
┌──────────────────── Android tablet ─────────────────────────┐
│  StarPanels (Kotlin + Jetpack Compose, one APK)             │
│   • StarPanelsRepository: WSS, pairing, reconnect, watchdog │
│   • AlertNotifier: local sound, vibration, TTS via notifySeq │
│   • MonitorService: connectedDevice foreground service      │
│   • UI: Flight, MFD, Systems, Weapons, Quantum, Utility, Log│
│   • runtime localisation: English default, Italian on IT OS │
└─────────────────────────────────────────────────────────────┘
```

There is no cloud service. Host and tablet only communicate on the LAN; the tablet never talks to the game port.

## 2. Rust Host

### 2.1 Modules

| File | Responsibility |
|---|---|
| `main.rs` | CLI (`clap`, English help), WSS bind `0.0.0.0:4747`, admin bind `127.0.0.1:4780`, localised startup banner, task startup. |
| `i18n.rs` | Runtime language: English source/default, Italian when the OS locale starts with `it` (`sys-locale`; `LANG`/`LC_ALL` on Linux, OS API on Windows). Tests always use English. `t()` and the `lfmt!` macro pick the right text. |
| `config.rs` | `config.json` (pairing code, token hashes, read-only flag, saved rules), private permissions `0600` on Unix. No passphrase. |
| `secrets.rs` | Remembered-passphrase storage: separate `passphrase` file in the data directory (`0600` on Unix, user profile on Windows), opt-out with `--no-remember-passphrase`, clear on refusal or on admin request. Never logged or sent to tablets. |
| `tls.rs` | Self-signed certificate generation/loading (`cert.pem`, `key.pem`), SHA-256 fingerprint, rustls acceptor. |
| `protocol.rs` | Client messages, `starpanels://pair?…` invite URLs, QR SVG, server messages, LAN IP detection. |
| `server.rs` | TLS + WebSocket accept, `hello` handshake, pairing-code or token auth, broadcast, admin dashboard/API (serves English or Italian page based on Host language). |
| `engine.rs` | 10 Hz main loop: demo/live, commands, ack/snooze, rule edits, snapshot and catalogue construction, admin status, capability probe (`probe_actions`) of the live allowlist. |
| `game.rs` | Live session: CIG SDK `stream::spawn`, forwarding status, frames, allowlist and RPC `Link` to the engine. |
| `normalize.rs` | Pure conversion `TelemetryStreamResponse` → `Snapshot`; optional fields stay `Option`. |
| `demo.rs` | Demo ship, demo allowlist (including Flight Ready), simulated commands, instruments and quantum progression. |
| `model.rs` | Wire models shared with the app. |
| `alert_engine.rs` | Alarm state machine; no network or SDK dependency. Localised titles/details/TTS. |
| `rules.rs` | Default 14-rule pack (English canonical titles/descriptions), sanitisation, merge with saved rules, Italian text overlay for catalogues. |
| `admin/index.html` | Italian admin page, embedded with `include_str!`. |
| `admin/index.en.html` | English admin page (default outside Italian OS locales), embedded with `include_str!`. |

### 2.2 Live mode

1. The admin page sends `POST /api/connect` with the passphrase. The server validates it with `Passphrase::parse` (printable ASCII, ≤128 bytes) and forwards it to the engine via an internal channel. It is never logged. Unless `--no-remember-passphrase` is set, the engine saves the submitted passphrase with `SecretStore` in a separate private `passphrase` file inside the data directory. On startup the engine loads that file and injects an `AdminConnect` event, so the Host reconnects automatically after a restart. A game refusal (`UNAUTHENTICATED`) clears the stored copy; **Forget passphrase** in the dashboard clears it on demand without interrupting the current session.
2. The engine creates a session with `sc_telemetry_client::stream::spawn(Dial { addr, passphrase, after_rejection, fast_until })`. After a refusal the next session uses `after_rejection = true` to respect the game's throttle.
3. A forwarder task maps SDK watch channels to events (`Status`, `Frame`, `Actions`, `Link`). Every event carries a `session_id`; events from aborted sessions are ignored.
4. At each tick (100 ms) the engine checks freshness: session present, SDK state `connected`, last frame received less than 2 s ago. Fresh frames are normalised, evaluated by the Alert Engine and published as a snapshot; otherwise `set_stale` runs with a stable localised reason and the snapshot has `link.stale = true` (the last known ship is kept as stale data).
5. Live commands are sent with `trigger_game_action(&link, action, hold_ms)` in a separate task; the result returns as `EngineEvent::CommandFinished` and is broadcast as `commandResult`.

SDK states are mapped to `connecting`, `connected`, `disconnected`, `unauthenticated`. After `UNAUTHENTICATED` the SDK stops reconnecting; the engine sets `lastError` and waits for a new passphrase. Regenerating the passphrase in game drops the stream with `UNAUTHENTICATED` and the dashboard asks for the new one.

### 2.3 Demo mode

`--demo` creates no gRPC session. `DemoState` keeps an invented Aurora MR snapshot and applies commands through the same allowlist and Action Gate as live mode. H2 slowly drops (18% → 10% in about two minutes, floor 6%) to show warning and critical states; quantum goes through `ALIGNING` (2 s), `TRAVELING` (48 s), `COOLDOWN` (3 s) and back to `IDLE`. Emergency commands are accepted without destroying the demo ship; `v_flightready` powers all systems up.

### 2.4 Tablet–Host protocol

Transport: WebSocket over TLS (`wss://host:port/ws`), default port 4747, JSON messages, 64 KiB frame limit. The certificate is self-signed; the app accepts it only if the SHA-256 fingerprint of the leaf certificate matches the one from the QR code.

First client message:

```json
{"type":"hello","protocol":1,"deviceName":"HEY3-W00","pairingCode":"ABCD2345"}
```

or, after the first pairing:

```json
{"type":"hello","protocol":1,"deviceName":"HEY3-W00","token":"<random 256-bit token>"}
```

The pairing code stays valid until rotated from the admin dashboard (up to 16 devices) and is meant to be read only from the local dashboard. With the code the Host creates a device, stores the token's SHA-256 hash and returns the raw token once inside `welcome`.

Host → tablet:

| `type` | Content |
|---|---|
| `welcome` | `protocol`, `token` (first pairing only), `deviceId`, `hostName`, `demo`, `readOnly`. |
| `catalog` | `Catalog { v, actions[], rules[] }`, localised by the Host. Sent on login and whenever the allowlist or rules change. |
| `snapshot` | `Snapshot` at 10 Hz (state, link, active alarms, history). |
| `commandResult` | `requestId`, `action`, `status`, `message`. |
| `ruleResult` | `requestId`, `ok`, `message`. |
| `error` | `code`, `message` (`UNAUTHORIZED`, `PAIRING_REJECTED`, `PAIRING_REQUIRED`, `PROTOCOL_UNSUPPORTED`, `BAD_MESSAGE`). |

Tablet → Host:

| `type` | Use |
|---|---|
| `command` | `requestId`, `action`, `holdMs?`. Only after an explicit tap. |
| `ack` | `alertId`. |
| `snooze` | `alertId`, `minutes` (1–60). |
| `updateRule` | `requestId`, full `rule`; the Host sanitises and keeps only editable fields. |

The snapshot contains `v`, `seq`, `tsMs`, `frameSeq`, `link { demo, readOnly, gameConnected, stale, frameAgeMs, lastError }`, `game`, `ship` (identity, lights, doors, annunciators, flight/IFCS/instruments, power, shields, hull, master mode, quantum), `actor` (role, mode, location, jurisdiction, vitals), `weapons` (preset, settings, items, decoy/noise), `debug`, and `alerts { active[], history[] }`.

### 2.5 Authentication, pairing and security

- `config.json` holds `pairingCode` (8 characters, unambiguous alphabet), `devices[]` with `id`, `name`, `tokenSha256`, `createdAtMs`, `lastSeenMs`, `readOnly` and `rules[]`. Written privately (`0600` on Unix).
- The raw token is never stored by the Host. The admin dashboard shows only name, ID, state and last contact; never token or hash.
- `POST /api/devices/revoke` removes the device and closes active WebSocket connections. The app then receives `UNAUTHORIZED`, forgets its token and returns to the pairing screen with a clear message.
- `POST /api/pairing/rotate` creates a new code; already paired devices stay valid.
- `POST /api/readonly` takes effect immediately: `link.readOnly` changes in the snapshot and commands are rejected with `READ_ONLY`.
- **Remembered passphrase:** stored outside `config.json` in `passphrase` (mode `0600` on Unix) inside the data directory, never in logs or snapshots. `GET /api/status` exposes only `passphraseSaved`/`rememberPassphrase` booleans; `POST /api/passphrase/forget` deletes the file through the engine. It is not encrypted beyond OS file permissions, so the user account on the PC is the protection boundary.
- The dashboard is bound to `127.0.0.1` only, with no open CORS or LAN exposure.

### 2.6 Action Engine

For each `command`:

1. action is in the current allowlist (demo or live list from the game) → otherwise `UNKNOWN_ACTION`;
2. `holdMs > 0` only for `holdable` actions → otherwise `HOLD_NOT_ALLOWED`; value clamped to 10 s; `0` means tap;
3. read-only mode → `READ_ONLY`;
4. local 200 ms per-action rate limit → `RATE_LIMITED`;
5. demo: `DemoState::apply_action`; live: asynchronous `trigger_game_action`. Missing `Link` → `NOT_CONNECTED`; RPC errors → `FAILED`.

Game statuses are normalised without prefix: `OK`, `UNKNOWN_ACTION`, `MAP_INACTIVE`, `RATE_LIMITED`, `FAILED`, `HOLD_NOT_ALLOWED`, `FILTERED`. The client never flips a toggle optimistically: it shows telemetry-confirmed state and uses the command result only for messages and pending state.

For main ship power the app prefers the absolute setters `v_power_set_on` / `v_power_set_off` based on `power.powerplants`, falling back to `v_power_toggle` only if the setters are absent from the allowlist. `v_flightready` powers the ship for flight.

`probe_actions` filters the allowlist for keywords that would close current API gaps (`repair`, `power`, `shield`, `sensor`, `radar`, `energy`, `pip`, `mfd`, `flightready`, `distribut`, `allocat`, `priority`). The result is exposed as `game.probeActions` in `GET /api/status` and in the admin **API probe** details. Live check on the 191-action allowlist (sc-5.0.4 schema, Alpha 5.0.x) returned only `v_flightready`, `v_power_set_*`/`v_power_toggle*` and `v_weapon_pip_*`: no repair/restore, no radar/sensor, no power-distribution/allocation/priority actions. `v_weapon_pip_*` are sight lead/lag/combination settings, not power pips.

### 2.7 Cross-platform Windows/Linux

The core (engine, alarms, protocol, TLS, config, SDK) has no platform-specific code. Differences are limited to compilation/packaging (MSVC on Windows, glibc on Linux), private file permissions, firewall/installation instructions and the default data directory (`dirs::data_dir()/starpanels`). The GitHub Actions workflow builds and tests both targets, with static CRT on Windows.

On Linux the game under Wine/Proton shares the host network stack: a `127.0.0.1:2942` listener of the Windows process is visible to the native Linux Host without port forwarding. On Windows normal loopback applies. The same Android APK works with both.

### 2.8 Localisation

English is the source/default language for code, rules and messages. At runtime the Host checks `sys_locale::get_locale()`: if it starts with `it`, text is selected from the Italian side of `i18n::t` / `lfmt!` and `admin/index.html` is served; otherwise `admin/index.en.html` is served. Rules are stored with canonical English titles/descriptions; `rules::localized_rules` overlays the Italian text when needed for the catalogue.

## 3. Android app

### 3.1 Modules

| File | Responsibility |
|---|---|
| `data/Models.kt` | `@Serializable` models mirroring snapshot, catalogue, rules and alarms; safe defaults everywhere. |
| `data/Invite.kt` | Parsing of `starpanels://pair?host=…&port=…&fp=…&code=…&demo=…` and the stored profile. |
| `data/StarPanelsRepository.kt` | Single OkHttp WebSocket, TLS pinning, pairing, token persistence, reconnect backoff 1/2/4/6 s, snapshot watchdog, commands/ack/snooze/rules, `UiState` and toast flow. Mirrors `link.readOnly` on every snapshot. |
| `alerts/AlertNotifier.kt` | Dedupe by `alert.notifySeq`, sound (`ToneGenerator`), vibration, Italian/OS-locale TTS; local preview; mute state. |
| `service/MonitorService.kt` | `connectedDevice` foreground service, persistent notification (localised resources), `START_STICKY`, calls `ensureConnected`. |
| `StarPanelsApp.kt` | Application with `AppContainer` (notifier + repository); `start()` on process creation. |
| `MainActivity.kt` | Immersive landscape, `starpanels://pair` deep link, notification permission, starts/stops service based on pairing. |
| `ui/Localization.kt`, `ui/ItStrings.kt` | English-source runtime localisation: `t("English key", args…)`; if the OS/app locale is Italian the string is looked up in `ItStrings`, otherwise the English key is used. Android 13+ per-app language preferences are honoured because the check uses `Locale.getDefault()`. |
| `ui/theme/Theme.kt` | “Clean avionics” palette, Barlow/IBM Plex fonts, styles. |
| `ui/components/` | `Foundations.kt` (panels, chips, buttons, segmented, switches, gauges, slider, logo) and `Chrome.kt` (top bar, rail, alarm banners, settings dialog). |
| `ui/screens/` | `PairingScreen`, `MainShell`, `FlightScreen`, `MfdScreen`, `SystemsScreen`, `WeaponsScreen`, `QuantumScreen`, `UtilityScreen`, `LogScreen`. All UI literals are English source keys routed through `t()`; Italian translations live in `ItStrings.kt`. |

### 3.2 State flow

- `UiState`: `server`, `pairing`, `connected`, `localLinkLost`, `pairError`, `hostName`, `demo`, `readOnly`, `catalog`, `snapshot`, `pendingActions`.
- On startup the repository loads the saved profile and connects; without a profile it shows `PairingScreen`.
- A successful pairing saves the profile and shows `MainShell`. A network error during pairing returns to the screen with a message; an invalid/revoked token forgets the profile and returns to pairing with the Host error.
- With a saved profile the shell stays visible even while reconnecting: `offline = !connected || localLinkLost`. A local “PC connection lost” banner replaces game banners until snapshots return.
- Watchdog: no snapshot for 2.3 s marks `localLinkLost`; after 4.8 s the socket is cancelled to force a new connection. WebSocket pings every 6 s help detect dead links.
- `pendingActions` maps action → `requestId` until `commandResult` arrives; controls stay disabled while waiting.

### 3.3 Notifications and foreground service

- The Host decides *when* to notify by incrementing `alert.notifySeq` (creation, escalation, reminder, snooze expiry). The app compares it with the last seen value per `alertId` and plays enabled channels (`sound`, `vibration`, `tts`), skipping acknowledged or snoozed alarms.
- Sounds use `ToneGenerator` on the notification stream; vibration patterns differ for warning/critical; TTS initialises lazily in Italian with system-language fallback. Everything runs on the main looper.
- `MonitorService` starts when a profile exists and stops when pairing is cleared; it keeps the process alive for background alarms. Android 13+ requires notification permission; the app asks on first launch.

### 3.4 UI

- Single landscape layout (`sensorLandscape`), optimised for 1138×711 dp (2560×1600 tablet at 360 density) with weights adapting to 16:10 screens.
- `MainShell`: top bar (link state, ship, master mode, context, clock, bell, audio, settings), alarm banners (hidden on the Log tab), navigation rail, toast, settings dialog.
- `FlightScreen`: instruments, fuel gauges using thresholds from the rule catalogue, shields/hull, quantum, systems, quick commands, **Flight Ready** and **Power on/off ship**.
- `MfdScreen`: original four-panel MFD Deck (Power, Shields, Weapons, Damage Control) with per-panel full-screen expansion. Commands reuse the same allowlist gate (`ActionContext`); read-only states and unsupported capabilities are explained instead of simulated. Works without a ship with dashes and disabled controls.
- `SystemsScreen`: **Flight Ready** and **Power on/off ship**, shield/weapon/engine power, onboard system state, 9 IFCS toggles.
- `WeaponsScreen`: weapon list, preset, 8 sight/fire setting cells, read-only countermeasures, integrity summary, API-limits note.
- `QuantumScreen`: drive state and progress, destination/ETA/distance, QT fuel, master mode, operator mode, API-limits note.
- `UtilityScreen`: lights, landing gear, doors/locks, radar/ATC/hail, identity/location, diagnostics, press-and-hold emergency commands.
- `LogScreen`: filterable session log, acknowledge/snooze, full rule editor (picker, sliders, contexts, delay, reminders, channels, preview, local test, save/cancel).
- `PairingScreen`: product intro, QR scan (ZXing), paste link, pairing state, errors. English and Italian via `t()`.

## 4. Tests and verification

- `cargo test --lib` in `host/`: 32 tests (alarm engine, rules, engine/demo, normalisation, configuration/pairing, remembered-passphrase storage, capability probe, protocol, TLS, rate limit). Tests run with English strings so assertions are deterministic.
- Android build: `./gradlew assembleDebug`.
- Manual verification on a real Android 16 tablet (HONOR HEY3-W00): pairing, all screens, commands, rule persistence, foreground service. UI verified in English (per-app `en-US`) and Italian (OS `it-IT`).
- Live verification with Star Citizen under Wine: real frames on `127.0.0.1:2942`, 191 allowlisted actions, `RSI Aurora Mk II` on the tablet; read-only sync, Flight Ready and ship power controls added during live testing. Live allowlist probe confirmed no repair, radar/sensor or power-distribution actions.
- MFD Deck verified on the physical tablet in demo mode (grid + expanded panel, shields switch updating level/faces and clearing the alarm) and with live telemetry awaiting a ship.
- Host/admin language verified on Linux via `LANG=en_US.UTF-8` and `LANG=it_IT.UTF-8`: English and Italian startup banners, admin pages and catalogue/alarm text.

## 5. Design choices and trade-offs

- **Separate Host instead of exposing the game gRPC:** keeps the game on loopback, avoids sending passphrase and commands unencrypted over the LAN, and centralises allowlist, rate limit, alarms and history.
- **Alert Engine on the Host:** single source of truth for multiple tablets in the future; the app duplicates no logic. The tablet only detects link loss locally.
- **Tap-only commands:** the CIG licence forbids automatic actions; alarm banners have at most an explicit shortcut (Re-arm shields) that requires another tap.
- **No `Game.log` parser:** data comes only from the official telemetry service; extra log-derived data is out of scope.
- **No cloud dependency:** pairing, tokens and configuration are local; the only persistent secret on the tablet is the device token.
- **Localisation trade-off:** Host-origin text (alarm titles/details, rule titles/descriptions, system messages) follows the Host OS language, while the rest of the app follows the tablet OS/app language. In the normal setup both are the same; if they differ, Host-origin strings remain in the Host language.
