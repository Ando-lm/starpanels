# StarPanels

**English** | [Italiano](README.it.md)

An Android flight console for **Star Citizen**, backed by a local Host that runs on the same PC as the game, on **Windows** or **Linux** (including Star Citizen under Wine/Proton).

> **Unofficial and independent project.** Not approved, sponsored or supported by Roberts Space Industries or Cloud Imperium Games. “Star Citizen” and related marks belong to their respective owners. StarPanels uses its own name, artwork and icons and contains no CIG or GameGlass assets.

![Flight](docs/mockups/01-volo.png)

| Weapons | Alarm centre |
|---|---|
| ![Weapons](docs/mockups/02-armi.png) | ![Alarm centre](docs/mockups/03-allarmi.png) |

## Download and installation

Latest public release: **[github.com/Ando-lm/starpanels/releases/latest](https://github.com/Ando-lm/starpanels/releases/latest)**

| Platform | File | Notes |
|---|---|---|
| Windows 10/11 x64 | `starpanels-host-windows-x64.exe` | Host for native Star Citizen |
| Linux x64 | `starpanels-host-linux-x64` | Native Host, also with the game under Wine/Proton |
| Android 10+ | `StarPanels-android-0.1.3-debug.apk` | Alpha, signed with the Android debug key |

Step-by-step instructions (telemetry, firewall, pairing, first run, updates) are in **[INSTALL.md](INSTALL.md)**. The sections below cover features, architecture and development.

## Language

- **Source, documentation and repository default: English.**
- **Android app:** English by default; it automatically switches to Italian when the device operating system is Italian. It also honours Android 13+ per-app language preferences.
- **Host and admin dashboard:** English by default; they switch to Italian when the PC operating system is Italian. The admin page served by the Host matches the Host language.
- **Host-generated text** (alarm titles/details, rule titles/descriptions, system messages) follows the Host OS language. If a tablet is forced to a different language than the Host, those host-origin strings stay in the Host language; the rest of the app follows the tablet.

## What it does

- **Live telemetry** from Star Citizen's local service: speed, altitude, heading, hydrogen and quantum fuel, boost, shields and faces, hull, power groups, IFCS, quantum drive, weapons and countermeasures, annunciators, location, diagnostics.
- **MFD Deck**: an original four-panel MFD page (Power, Shields, Weapons, Damage Control) built only from ship telemetry and allowlisted actions. Each panel can be expanded to the full deck area. Power controls are limited to the telemetry-confirmed ON/OFF groups; shields show overall level and faces; weapons show readiness, list, countermeasures and sight settings; Damage Control is read-only. Unsupported controls are disabled or explained, never simulated.
- **Stateful alarms**: H2/QT fuel, shields disabled, shields below threshold, hull, incoming missile/hit/proximity, boost depleted, propulsion offline, pilot oxygen/health, weapons not ready and countermeasures depleted in combat. Every alarm has debounce, hysteresis, acknowledgement, snooze, reminders and local channels (sound, vibration, TTS).
- **Allowlisted commands** with telemetry confirmation (in Flight, MFD and Systems): **Flight Ready**, **Power on/off ship**, shield/weapon/engine power, IFCS, master mode, landing gear, lights, doors, quantum, sight/fire settings, radar/ATC/hail and emergency commands with a 1.5 s press-and-hold.
- **Local network only**: no account, no cloud, no telemetry leaving the LAN. The Host remembers the last game passphrase in a private file inside its data directory (mode `0600` on Unix) to reconnect automatically after a restart; it is never written to logs or sent to the tablet, and can be forgotten from the admin page or disabled with `--no-remember-passphrase`.
- **Single Android app** for both Windows and Linux Hosts: only the Host package differs.

### What the game API does not allow (and StarPanels does not fake)

Star Citizen's telemetry service is a local gRPC endpoint with roughly 150 fields and an allowlist of actions. It does not expose:

- radar, contacts, targets or coordinates;
- weapon firing, decoy/noise deployment or weapon-group switching;
- power-triangle distribution, per-system priority or power pips (only on/off booleans for system groups; the allowlisted `v_weapon_pip_*` actions are sight lead/lag settings, not power);
- component health, soft-death state, repair actions or **Repair All** (only overall `vehicle.health` and 10 subsystem annunciators);
- analog axes, throttle, keybinds, mouse or text input;
- ammunition counts, live mining/salvage data or route planning;
- automatic actions: the licence only allows commands deliberately started by the player.

That is why the Weapons page and Weapons MFD show state and configuration but have **no** Fire/Decoy buttons, the Damage Control MFD has **no Repair** button, and the Quantum page never promises route planning. The admin dashboard includes a read-only **API probe** section listing matching allowlist entries (power, shield, radar/sensor, repair, distribution/priority) to detect when the game starts exposing new capabilities. See [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) for details.

## Architecture

```text
[Star Citizen — PC]
   local gRPC 127.0.0.1:2942 · ~20 Hz frames · action allowlist
            │
[StarPanels Host — Rust, Windows or Linux]
   pinned CIG SDK crates (sc-5.0.4) · passphrase remembered in a private file (opt-out)
   normalisation (null ≠ 0) · Alert Engine · Action Engine
   QR pairing · self-signed TLS + pinning · LAN WSS
            │ local Wi-Fi · 10 Hz snapshots + alert events + heartbeat
            ▼
[Android tablet — Kotlin + Jetpack Compose]
   UI · sound/vibration/TTS · foreground service · ack/snooze/explicit commands
```

- The **Host** is the only process talking to the game. On Linux it runs natively and reaches Star Citizen under Wine/Proton through the shared loopback interface; on Windows it runs next to the native game.
- The **tablet** never knows the passphrase and never opens the game port: it connects to the Host over WSS with a self-signed certificate whose SHA-256 fingerprint is pinned from the QR code.
- **Built-in demo mode**: the Host generates an invented demo ship, so the app, alarms, commands and pairing can be tried without launching Star Citizen.

## Repository layout

```text
host/                  Rust Host (binary + library + tests + embedded admin page)
  src/                 model, protocol, alert_engine, rules, demo, game, normalize, i18n, engine, server, tls, config
  admin/index.html     Italian admin page (served on 127.0.0.1 only)
  admin/index.en.html  English admin page (default)
app/                   Android project (Kotlin + Compose, single module)
  src/main/java/gg/starpanels/app/
    data/              wire models, WSS repository, pairing, TLS pinning
    alerts/            local notifications (tone, vibration, TTS)
    service/           monitoring foreground service
    ui/                theme, components, screens, runtime localisation (t / ItStrings)
docs/                  bilingual architecture/alerts docs, mockups, font licences
.github/workflows/     CI: Host tests and release builds for Linux and Windows
LICENSE                Star Citizen Developer Terms and Licence
NOTICE.md              trademarks, third parties, independence notice
```

## Requirements

- **Game:** Star Citizen Alpha 5.0.x with the telemetry service (`sc.game.telemetry.v1`). The CIG SDK dependency is pinned to tag `sc-5.0.4`; update it in `host/Cargo.toml` when the game patch changes.
- **Host:** recent stable Rust (CIG SDK requires Rust 1.88+), `protoc` in `PATH`. Windows needs the MSVC toolchain and Build Tools; Linux normally needs `build-essential`, `pkg-config` and `protobuf-compiler`.
- **Tablet:** Android 10 or later (minSdk 29), preferably a 16:10 tablet in landscape. The app is locked to landscape.
- **Network:** PC and tablet on the same Wi-Fi/LAN without client isolation. The Host WSS port (default `4747/tcp`) must be reachable from the tablet.
- **App build only:** JDK 17, Android SDK platform 35 and build-tools; Gradle 8.9 is fetched by the wrapper.

## Quick start — Linux (native Host, game under Wine/Proton)

### 1. Enable telemetry in Star Citizen

In game: **Options → Comms, FOIP, VR & Head Tracking**, at the bottom:

- **Game Telemetry** → `Yes`
- **Game Telemetry Actions** → `Yes` (needed for buttons; read-only alarms only need the first option)
- **Game Telemetry Debug Info** → `Yes` (optional: FPS, ping and server statistics)
- **Game Telemetry Passphrase** → copy the passphrase

Alternatively, add these lines to `user.cfg` in the channel folder (for example `…/StarCitizen/LIVE/user.cfg`, including inside a Wine prefix) and restart the game client:

```text
server.game.telemetry.enabled = 1
server.game.telemetry.trigger.actions.enabled = 1
server.game.telemetry.debug.displayinfo = 1
```

Do not set `grpc.client.server.external`: the service must listen on `127.0.0.1:2942` only. Never share the passphrase in chat, screenshots or repositories.

### 2. Start the Host

```bash
cd host
cargo run --release
```

Open the admin panel at **http://127.0.0.1:4780**, paste the passphrase under **Game** and press **Connect to game**. When the status becomes **Connected · data streaming**, the Host is receiving frames.

Main options:

```text
--demo                       demo ship, no game or passphrase required
--advertise-host <IP>        PC address placed in the QR code (default: first private LAN IPv4)
--port <PORT>                tablet WSS port (default 4747)
--admin-port <PORT>          local admin port (default 4780, 127.0.0.1 only)
--game-addr <HOST:PORT>      game gRPC endpoint (default 127.0.0.1:2942)
--data-dir <DIR>             configuration, TLS certificate, token hashes (default: user data dir/starpanels)
--read-only                  reject every tablet command (monitoring only)
--no-remember-passphrase     do not save the passphrase between Host restarts
```

The Host remembers the last passphrase entered in a separate private file (`passphrase`, mode `0600` on Unix; protected by the user profile on Windows) inside its data directory, so it reconnects automatically after a restart. It is never written to `config.json`, logs or the admin page, and never sent to the tablet. Use **Forget passphrase** in the admin page or start with `--no-remember-passphrase` to disable persistence. If the game regenerates the passphrase, the stored copy is cleared after the refusal and the Host asks for the new one.

### 3. Build and install the Android app

```bash
cd app
# Make sure JAVA_HOME points to JDK 17 and the Android SDK is configured:
#   export ANDROID_HOME="$HOME/Android/Sdk"   or create app/local.properties with sdk.dir=…
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk
./gradlew assembleDebug
adb install -r build/outputs/apk/debug/StarPanels-debug.apk
```

Open **StarPanels** on the tablet. The pairing screen lets you:

1. tap **Scan the Host QR code** and frame the QR code shown in the admin panel; or
2. paste the `starpanels://pair?…` link from the admin panel.

On first launch Android asks for notification permission (needed for the persistent monitoring notification and background alarms). After pairing, the tablet only stores host, port, TLS fingerprint, device token and host name in the app's private preferences; the token can be revoked from the admin panel.

If the tablet does not connect: check that the QR link contains the correct LAN IP (restart with `--advertise-host 192.168.x.x`), allow inbound TCP 4747 on the private network (ufw/firewalld on Linux, Windows Defender Firewall on Windows), and make sure Wi-Fi client isolation is disabled.

### 4. Try without the game (demo)

```bash
cd host
cargo run --release -- --demo
```

It generates a demo Aurora MR with instruments, slow fuel consumption, alarms and simulated commands. Useful to explore the console, rule editor and pairing.

For USB development without Wi-Fi:

```bash
./target/release/starpanels-host --demo --advertise-host 127.0.0.1 --port 4747 &
adb reverse tcp:4747 tcp:4747
INVITE=$(curl -s http://127.0.0.1:4780/api/status | python3 -c 'import sys,json; print(json.load(sys.stdin)["inviteUrl"])')
adb shell am start -a android.intent.action.VIEW -d "'$INVITE'"
```

## Quick start — Windows

1. Install Rust (MSVC toolchain), `protoc` and Visual Studio Build Tools; add `protoc` to `PATH`.
2. Start Star Citizen and enable telemetry as above.
3. In PowerShell:

```powershell
cd host
cargo build --release
.\target\release\starpanels-host.exe
```

4. On first launch allow `starpanels-host.exe` on **private networks** in the Windows Defender Firewall prompt.
5. Open `http://127.0.0.1:4780`, enter the passphrase and start the Android app as above.

No WSL or Wine is needed on Windows: the Host is the same Rust code built for MSVC. The Android app is identical; game behaviour (loopback `127.0.0.1:2942`, ~20 Hz stream, allowlist) is the same.

## Admin dashboard (http://127.0.0.1:4780)

- **Game:** connection status, frames received, last frame age, allowlisted actions, active alarms, ship, API capability probe; passphrase form (live mode only). The page is English by default and Italian on an Italian Host OS.
- **Paired devices:** tablet list, connected/disconnected state, last seen, immediate revoke.
- **Read only:** the tablet keeps receiving state and alarms but every command is rejected with `READ_ONLY`; the app mirrors the flag live (top-bar chip and disabled controls).
- **Remembered passphrase:** the Game card shows whether the last passphrase is saved and offers **Forget passphrase** to delete it without interrupting the current session.
- **Pair a tablet:** QR, pairing link, code, detected LAN IPs, TLS fingerprint. **New pairing code** invalidates the old QR without disconnecting already paired tablets.
- Binds to `127.0.0.1` only and is not reachable from the LAN.

## Security and privacy

- **Game passphrase:** remembered by default in a separate private file (`passphrase`, mode `0600` on Unix) inside the Host data directory so the Host can reconnect after a restart; it is not encrypted at rest beyond OS file permissions, so protect your user account. It is never written to `config.json` or logs, never shown by the admin page and never sent to the tablet. Delete it with **Forget passphrase** in the admin page or disable persistence with `--no-remember-passphrase`; a refused passphrase is cleared automatically.
- **Tablet–Host channel:** WSS with a self-signed certificate generated on first run and pinned by SHA-256 fingerprint in the QR code. During pairing, the QR code is exchanged for a random 256-bit device token; the Host stores only the SHA-256 hash, the tablet keeps the token in private preferences. Devices can be revoked.
- **Data:** telemetry stays on the PC, loopback and local network. No servers, accounts, analytics or cloud. The alarm log lives in memory only and resets when the Host restarts.
- **Game:** the Host does not modify game files. Telemetry is enabled by the player in the game options or `user.cfg`. No keybind, mouse or macro emulation.
- **Tablet:** the app keeps a persistent monitoring notification via a `connectedDevice` foreground service; disable aggressive vendor battery optimisation for reliable background use.

## Alarms

The default pack has 14 rules: H2, QT fuel, shields disabled, shields below threshold, hull, incoming missile, hit, proximity, boost depleted, propulsion offline, pilot oxygen and health, weapons not ready and countermeasures depleted in combat. Rules are edited on the tablet's **Log** screen (thresholds, hysteresis, contexts, delay, reminders, channels) and persisted by the Host.

Every rule is a state machine: **Inactive → Pending (debounce) → Active → Acknowledged → reminder → Resolved**. Acknowledging stops audio but keeps the banner until the condition clears; a severity escalation re-arms the alarm. Missing data is never treated as zero, and stale telemetry suspends rules and raises a system alarm. No rule ever sends a command.

Details, default thresholds and limits: [docs/ALERTS.md](docs/ALERTS.md).

## Verification and tests

```bash
cd host && cargo test --lib        # 32 tests: normalisation, alarms, demo, protocol, TLS, config, secrets, capability probe, rate limit
cd app  && ./gradlew assembleDebug # Android APK build
```

- **Host:** unit tests cover the alarm engine (debounce, hysteresis, escalation, ack, snooze, reminders, missing data, contexts, stale telemetry, rule updates), proto frame normalisation, demo, configuration/pairing, remembered-passphrase storage, capability probe, TLS and protocol.
- **End-to-end verified in demo:** demo Host → WSS/TLS with pinning → real Android 16 tablet (HONOR HEY3-W00, 1600×2560) → link pairing, automatic reconnect after Host restart, commands (re-arm shields, toggles, quantum, MFD shields switch, rules), rule save reflected in `config.json`, foreground service notification. MFD Deck checked in the grid and expanded views, including live shield-face changes after a command.
- **Live path verified:** with Star Citizen running under Wine the Host received real frames on `127.0.0.1:2942` (allowlist of 191 actions, `RSI Aurora Mk II` shown on the tablet). Real-session fixes included live read-only flag synchronisation and adding **Flight Ready** and **Power on/off ship**. The live allowlist probe found **no** repair/restore, radar/sensor, power-distribution/allocation/priority actions: only `v_flightready`, `v_power_set_*`/`v_power_toggle*` and `v_weapon_pip_*` sight settings.
- **Localisation:** app checked in English (per-app `en-US`) and Italian (OS `it-IT`); the Host binary and admin dashboard were checked in both languages via `LANG=en_US.UTF-8` / `LANG=it_IT.UTF-8`.

## Known limits and next steps

- The app is designed for landscape; portrait layout is not implemented yet.
- Power distribution/priority, radar power, component repairs, Repair All and soft-death state are not available in the official telemetry API; the MFD Deck does not simulate them.
- The Host is a console daemon with a local web dashboard: tray icon, system-service autostart and signed installers are not included yet. The Windows executable is unsigned (SmartScreen may warn).
- QR scanning uses embedded ZXing; pairing was verified with link/deep link. Camera scanning should be tested on physical hardware.
- Alarm thresholds are initial proposals to tune in flight; MISL/HIT/PROX annunciators should be validated against live builds and ships.
- Telemetry schema may change with each game patch: update the CIG crates in `host/Cargo.toml` and re-run the tests.
- Future work: per-ship profiles, tray/installers, optional local log export, shareable rule packs, portrait support, stable release signing.

## Licence and third parties

The code in this repository is distributed under the **Star Citizen Developer Terms and Licence** (`LICENSE`): free use, adaptation and sharing for non-commercial Star Citizen projects; no prices, advertising, sponsorship or paywalls. CIG crates are not vendored: Cargo downloads them from the official `cig-oss/starcitizen-sdk` repository at tag `sc-5.0.4`. Fonts (Barlow Condensed, IBM Plex Sans, IBM Plex Mono) are under the SIL Open Font License 1.1 (`docs/licenses/`). See [NOTICE.md](NOTICE.md).
