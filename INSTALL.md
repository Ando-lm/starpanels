# Installing StarPanels

**English** | [Italiano](INSTALL.it.md)

This guide covers installing the executables published on GitHub Releases without building anything. To build from source see the last section and the [README](README.md).

> **Unofficial and independent project.** Not approved, sponsored or supported by Roberts Space Industries or Cloud Imperium Games. “Star Citizen” is a trademark of its respective owners.

## Published files

On the latest release page — **https://github.com/Ando-lm/starpanels/releases/latest** — you will find:

| File | Purpose | Where it goes |
|---|---|---|
| `starpanels-host-windows-x64.exe` | Host for Windows 10/11 64-bit | On the PC running Star Citizen |
| `starpanels-host-linux-x64` | Host for Linux 64-bit (native game or Wine/Proton) | On the PC running Star Citizen |
| `StarPanels-android-0.1.3-debug.apk` | Tablet app (alpha, signed with the Android debug key) | On the Android tablet |
| `SHA256SUMS.txt` | SHA-256 hashes of the files | For optional verification |

The Host is a companion program running **on the same PC as the game**: it reads telemetry from Star Citizen's local service, evaluates alarms and exposes them to the tablet on the local network. The tablet never talks to the game port directly and never stores the passphrase.

Requirements:

- Star Citizen Alpha 5.0.x with the telemetry service enabled (off by default; see below).
- Windows 10/11 x64 or a Linux x64 distribution (game native or via Wine/Proton).
- Android 10 or later tablet, landscape, on the **same Wi-Fi/LAN** as the PC.
- No account, no external server, no data sent to the Internet.

## 1. Enable telemetry in Star Citizen

Telemetry is disabled by default. Start Star Citizen, open **Options → Comms, FOIP, VR & Head Tracking** and scroll to the bottom:

- **Game Telemetry** → `Yes` (required)
- **Game Telemetry Actions** → `Yes` (required for app buttons; read-only alarms only need the first option)
- **Game Telemetry Debug Info** → `Yes` (optional: FPS, ping and server statistics)
- click **Game Telemetry Passphrase** and copy the passphrase: you will need it in step 2. Do not share it in chat, screenshots or repositories.

Alternatively, edit `user.cfg` in the game channel folder (for example `…/StarCitizen/LIVE/user.cfg`), add these lines and restart the client:

```text
server.game.telemetry.enabled = 1
server.game.telemetry.trigger.actions.enabled = 1
server.game.telemetry.debug.displayinfo = 1
```

Leave `grpc.client.server.external` at its default `0`: the service must stay on `127.0.0.1:2942` only. Do not expose it on the network.

If the game folder is inside a Wine/Proton prefix, `user.cfg` goes in the same channel folder (next to `StarCitizen.exe`). The native Linux Host still reaches the service on `127.0.0.1:2942` without port forwarding.

## 2. Install and start the Host

### Windows 10/11

1. Download `starpanels-host-windows-x64.exe` from the release and put it in any folder (for example `Documents\StarPanels\`).
2. Start **Star Citizen** and load into a session so the telemetry service is running.
3. Open PowerShell in the file's folder and run:

   ```powershell
   .\starpanels-host-windows-x64.exe
   ```

4. On first launch Windows Defender Firewall may ask for permission: allow access on **private networks** only. The default port is TCP `4747` (change with `--port`).
5. Windows SmartScreen may warn because the executable is not signed with a commercial certificate: choose **More info → Run anyway** only if you downloaded the file from this GitHub release.
6. Open **http://127.0.0.1:4780** in a browser.
7. In the **Game** card, paste the passphrase copied from Star Citizen and press **Connect to game**. The **API probe** section in the same card lists which power, shield, repair, radar/sensor and distribution actions are currently in the game allowlist. When the status becomes **Connected · data streaming**, the Host is receiving telemetry. The passphrase is remembered in a private file inside the Host data directory so the Host reconnects by itself after the next restart; the **Passphrase remembered** pill and **Forget passphrase** button in the same card show and clear it.
8. Leave the Host window open while playing (Ctrl+C to exit).

### Linux

1. Download `starpanels-host-linux-x64`, make it executable and move it where you prefer:

   ```bash
   chmod +x starpanels-host-linux-x64
   mkdir -p ~/.local/bin
   mv starpanels-host-linux-x64 ~/.local/bin/starpanels-host
   ```

2. Start Star Citizen (native or via Wine/Proton) and load into a session.
3. Start the Host:

   ```bash
   starpanels-host
   ```

   If `~/.local/bin` is not in `PATH`, run `~/.local/bin/starpanels-host`.
4. If a firewall is active, allow TCP port `4747` on the local network only. Examples:

   ```bash
   # ufw (Ubuntu/Mint/Pop!_OS)
   sudo ufw allow from 192.168.0.0/16 to any port 4747 proto tcp comment 'StarPanels tablet'
   # firewalld (Fedora/CachyOS/Arch with firewalld)
   sudo firewall-cmd --permanent --add-port=4747/tcp && sudo firewall-cmd --reload
   ```

5. Open **http://127.0.0.1:4780**, paste the passphrase in the **Game** card and press **Connect to game**.
6. Leave the process running while playing.

### Useful Host options

```text
--demo                       demo ship: no game or passphrase required
--advertise-host <IP>        PC address placed in the pairing QR code
--port <PORT>                tablet WSS port (default 4747)
--admin-port <PORT>          local admin port (default 4780, 127.0.0.1 only)
--game-addr <HOST:PORT>      game gRPC endpoint (default 127.0.0.1:2942)
--data-dir <DIR>             configuration, TLS certificate and pairings
--read-only                  reject every tablet command (monitoring only)
--no-remember-passphrase     do not remember the passphrase between Host restarts
```

To try everything without starting Star Citizen:

```bash
# Windows
.\starpanels-host-windows-x64.exe --demo
# Linux
starpanels-host --demo
```

In demo mode the admin panel shows “Demo mode” and does not ask for a passphrase.

### Language

The Host and its admin dashboard are **English by default** and switch to **Italian** when the operating system is Italian. On Linux the usual `LANG`/`LC_ALL` locale variables are honoured (for example `LANG=en_US.UTF-8 starpanels-host` or `LANG=it_IT.UTF-8 starpanels-host`).

## 3. Install the app on the Android tablet

You can install the APK in two ways.

### With ADB (recommended for developers)

1. On the tablet enable **Developer options → USB debugging** and connect it to the PC.
2. Check that it is detected and install:

   ```bash
   adb devices
   adb install -r StarPanels-android-0.1.3-debug.apk
   ```

3. Open **StarPanels** on the tablet.

### Without a PC (direct download on the tablet)

1. Open the release page in the tablet browser and download `StarPanels-android-0.1.3-debug.apk`.
2. When Android asks to allow installing apps from this source, allow it for the browser or file manager and finish the installation.
3. Open **StarPanels**.

> The first-alpha APK is signed with the Android debug key and is about 59 MB. It is suitable for manual installation and testing; future updates signed with a different key may require uninstalling the previous version.
>
> The app is **English by default** and opens in **Italian** when the tablet operating system is Italian (Android 13+ per-app language preferences are also honoured).

On first launch Android asks for **Notifications** permission: it is used for the persistent monitoring notification and for background alarms. Camera permission is requested only when you tap **Scan the Host QR code**.

## 4. Pair the tablet with the Host

1. Make sure the PC and tablet are on the same Wi-Fi/LAN (avoid guest networks with client isolation).
2. On the PC open **http://127.0.0.1:4780**: the **Pair a tablet** card shows the QR code, pairing code and link.
3. Check that the address shown next to the QR code (`--advertise-host`) is the PC's LAN IP. If not, restart the Host with the right address:

   ```bash
   starpanels-host --advertise-host 192.168.1.50
   ```

   You can also use the pairing link and paste it into the app: the IP is included in the link.
4. On the tablet pairing screen:
   - tap **Scan the Host QR code** and frame the QR code on the PC screen; or
   - copy the **pairing link** from the admin panel, paste it into the app, then tap **Pair**.
5. The app stores the pairing (host, port, TLS fingerprint, device token) and opens the console. From then on it reconnects automatically at startup.

If the tablet does not connect:

- check that the IP in the QR/link is reachable from the tablet (opening `http://<IP>:4747` in a browser does not need to show a page, but the port must be open);
- allow inbound TCP port 4747 in the PC firewall on the private network;
- check that Wi-Fi client isolation is disabled;
- regenerate the QR code from the admin panel with **New pairing code** if the code was rotated.

## 5. First use of the console

- The top bar shows the link state: **LIVE** (real data), **DEMO** (demo ship), **NOT CONNECTED** / **WAITING** (game not connected or stale data), **LINK LOST** (tablet cannot reach the Host).
- **Flight** shows instruments, fuel, shields/hull, quantum, systems and the **FLIGHT READY** and **POWER ON/OFF SHIP** buttons.
- **MFD** shows the MFD Deck: **Power** (Flight Ready, ship power, shields/weapons/engines groups, read-only reactor/cooler/life support/gravity/sensor states), **Shields** (overall level and face sectors), **Weapons** (readiness, list, countermeasures, sight settings) and **Damage Control** (hull, 10 subsystem annunciators, read-only). Tap **Expand** to open one panel full screen and **Back to deck** to return. Power distribution pips, repair actions and Repair All are not in the game API and are not shown as buttons.
- **Systems** contains power groups, onboard systems and IFCS toggles.
- **Weapons** shows weapons, countermeasures and sight/fire settings (firing and countermeasure deployment are not exposed by the game API).
- **Quantum** shows state, target, ETA, distance and modes; **Utility** contains lights, landing gear, doors, radar/ATC/hail and emergency commands with press-and-hold; **Log** is the alarm log and rule editor.
- If a button is greyed out, it may be because: the Host is in **Read only** mode, the game is not connected, state data is missing, the action is not in the current seat/ship allowlist, or a command is in progress. The app never flips a toggle without telemetry confirmation.
- Alarms are acknowledged with **ACK / Acknowledge** and snoozed for 2 minutes with **Snooze 2 min**; thresholds are edited from **Log** and saved by the Host.

## 6. Uninstall and update

- **Host:** stop the process (Ctrl+C) and delete the executable. Configuration lives in the user data directory/starpanels (`--data-dir` to change it) and contains pairing code, token hashes, read-only flag, rules and — unless `--no-remember-passphrase` is used — the remembered passphrase in the separate private file `passphrase` (mode `0600` on Unix). Remove the data directory or press **Forget passphrase** in the admin page to delete it.
- **Tablet:** long-press the app icon → **Uninstall**. Alternatively revoke the device from the admin panel before disposing of it.
- **Host update:** replace the executable with the new release and restart. The remembered passphrase is reused automatically; if it changed, enter the new one in the admin panel and it becomes the new remembered copy.
- **App update:** `adb install -r` with an APK signed by the same key keeps the pairing; if the signing key differs, uninstall and pair again.
- **Revoke a tablet:** admin panel → **Paired devices** → **Revoke**; the tablet loses its token and returns to the pairing screen.

## 7. Build from source (optional)

You need recent stable Rust and `protoc` for the Host; JDK 17 and Android SDK 35 for the app.

```bash
# Host Linux
cd host
cargo test --lib
cargo build --release
./target/release/starpanels-host

# Host Windows (PowerShell with MSVC toolchain and protoc in PATH)
cd host
cargo build --release
.\target\release\starpanels-host.exe

# Android app
cd app
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk   # or an equivalent JDK 17
./gradlew assembleDebug
adb install -r build/outputs/apk/debug/StarPanels-debug.apk
```

Windows and Linux Host binaries are also built automatically by the GitHub Actions workflow in `.github/workflows/build.yml` on every push. More details on architecture, protocol and alarms are in [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) and [docs/ALERTS.md](docs/ALERTS.md).

## Verifying downloaded files

Each release includes `SHA256SUMS.txt`. On Linux:

```bash
sha256sum -c SHA256SUMS.txt
```

On Windows (PowerShell):

```powershell
Get-FileHash .\starpanels-host-windows-x64.exe -Algorithm SHA256
```

Compare the hash with the one in `SHA256SUMS.txt`.

## Licence and trademarks

StarPanels is an independent, unofficial project, not approved or supported by Roberts Space Industries or Cloud Imperium Games. Code is distributed under the Star Citizen Developer Terms and Licence (`LICENSE`): free, non-commercial use for Star Citizen projects. See [NOTICE.md](NOTICE.md) and [LICENSE](LICENSE).
