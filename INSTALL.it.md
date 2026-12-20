# Installazione di StarPanels

[English](INSTALL.md) | **Italiano**

Questa guida copre l'installazione degli eseguibili pubblicati nelle Release GitHub, senza compilare nulla. Per compilare dai sorgenti vedi la sezione finale e il [README.it.md](README.it.md).

> **Progetto indipendente e non ufficiale.** Non approvato, sponsorizzato o supportato da Roberts Space Industries né da Cloud Imperium Games. “Star Citizen” è un marchio dei rispettivi titolari.

## File pubblicati

Nella pagina delle release — **https://github.com/Ando-lm/starpanels/releases/latest** — trovi:

| File | A cosa serve | Dove va |
|---|---|---|
| `starpanels-host-windows-x64.exe` | Host per Windows 10/11 a 64 bit | Sul PC dove gira Star Citizen |
| `starpanels-host-linux-x64` | Host per Linux a 64 bit (gioco nativo o in Wine/Proton) | Sul PC dove gira Star Citizen |
| `StarPanels-android-0.1.3-debug.apk` | App per tablet Android (alpha, firmata con chiave di debug) | Sul tablet |
| `SHA256SUMS.txt` | Impronte SHA-256 dei file | Per verifica facoltativa |

L'Host è un programma compagno che gira **sullo stesso PC del gioco**: legge la telemetria dal servizio locale di Star Citizen, calcola gli allarmi e la espone al tablet sulla rete locale. Il tablet non si collega mai direttamente alla porta del gioco e non contiene la passphrase.

Requisiti:

- Star Citizen Alpha 5.0.x con il servizio telemetry (spento di default: vedi sotto).
- Windows 10/11 x64 oppure una distribuzione Linux x64 (gioco nativo o via Wine/Proton).
- Tablet Android 10 o successivo, in orizzontale, sulla **stessa rete Wi-Fi/LAN** del PC.
- Nessun account, nessun server esterno, nessun dato inviato a Internet.

### Lingua

L'Host e il pannello admin sono in **inglese di default** e passano all'**italiano** quando il sistema operativo è in italiano (su Linux valgono `LANG`/`LC_ALL`, per esempio `LANG=it_IT.UTF-8 starpanels-host`). L'app Android è in **inglese di default** e si apre in **italiano** quando il sistema operativo del tablet è in italiano; rispetta anche la lingua per-app di Android 13+.

## 1. Abilita la telemetria in Star Citizen

La telemetria è disattivata di default. Apri Star Citizen, entra nelle opzioni e vai su **Options → Comms, FOIP, VR & Head Tracking**, in fondo alla lista:

- **Game Telemetry** → `Yes` (obbligatorio)
- **Game Telemetry Actions** → `Yes` (necessario per i pulsanti dell'app; per i soli allarmi basta la prima voce)
- **Game Telemetry Debug Info** → `Yes` (opzionale: fps, ping e statistiche server)
- clicca **Game Telemetry Passphrase** e copia la passphrase: ti servirà al passo 2. Non condividerla in chat, screenshot o repository.

In alternativa puoi usare il file `user.cfg` nella cartella del canale del gioco (per esempio `…/StarCitizen/LIVE/user.cfg`), aggiungendo queste righe e riavviando il client:

```text
server.game.telemetry.enabled = 1
server.game.telemetry.trigger.actions.enabled = 1
server.game.telemetry.debug.displayinfo = 1
```

Lascia `grpc.client.server.external` al valore predefinito `0`: il servizio deve restare in ascolto solo su `127.0.0.1:2942`. Non serve esporlo sulla rete.

Se la cartella del gioco è in un prefix Wine/Proton, `user.cfg` va nella stessa cartella del canale (accanto a `StarCitizen.exe`). L'Host Linux nativo raggiunge comunque il servizio su `127.0.0.1:2942` senza port forwarding.

## 2. Installa e avvia l'Host

### Windows 10/11

1. Scarica `starpanels-host-windows-x64.exe` dalla release e mettilo in una cartella a piacere (per esempio `Documenti\StarPanels\`).
2. Avvia **Star Citizen** e carica una partita, così il servizio telemetry del gioco è attivo.
3. Apri PowerShell nella cartella del file ed eseguilo:

   ```powershell
   .\starpanels-host-windows-x64.exe
   ```

4. Al primo avvio Windows Defender Firewall può chiedere l'autorizzazione: consenti l'accesso solo su **reti private**. La porta usata è TCP `4747` (modificabile con `--port`).
5. Se Windows mostra l'avviso SmartScreen è perché l'eseguibile non è firmato con un certificato commerciale: scegli **Ulteriori informazioni → Esegui comunque** solo se hai scaricato il file da questa release GitHub.
6. Apri nel browser **http://127.0.0.1:4780**.
7. Nella scheda **Gioco** incolla la passphrase copiata da Star Citizen e premi **Connetti al gioco**. La sezione **Probe API** nella stessa scheda elenca quali azioni di energia, scudi, riparazione, radar/sensori e distribuzione sono presenti nell'allowlist del gioco. Quando lo stato diventa **Collegata · dati in arrivo** l'Host sta ricevendo la telemetria. La passphrase viene ricordata in un file privato nella cartella dati dell'Host, così ai riavvii successivi l'Host si ricollega da solo; il badge **Passphrase ricordata** e il pulsante **Dimentica passphrase** nella stessa scheda mostrano e cancellano la copia salvata.
8. Lascia aperta la finestra dell'Host mentre giochi (Ctrl+C per uscire).

### Linux

1. Scarica `starpanels-host-linux-x64`, rendilo eseguibile e spostalo dove preferisci:

   ```bash
   chmod +x starpanels-host-linux-x64
   mkdir -p ~/.local/bin
   mv starpanels-host-linux-x64 ~/.local/bin/starpanels-host
   ```

2. Avvia Star Citizen (nativo o via Wine/Proton) e carica una partita.
3. Avvia l'Host:

   ```bash
   starpanels-host
   ```

   Se `~/.local/bin` non è nel `PATH`, usa `~/.local/bin/starpanels-host`.
4. Se hai un firewall attivo, apri la porta TCP `4747` solo sulla rete locale. Esempi:

   ```bash
   # ufw (Ubuntu/Mint/Pop!_OS)
   sudo ufw allow from 192.168.0.0/16 to any port 4747 proto tcp comment 'StarPanels tablet'
   # firewalld (Fedora/CachyOS/Arch con firewalld)
   sudo firewall-cmd --permanent --add-port=4747/tcp && sudo firewall-cmd --reload
   ```

5. Apri **http://127.0.0.1:4780** nel browser, incolla la passphrase nella scheda **Gioco** e premi **Connetti al gioco**.
6. Lascia il processo in esecuzione mentre giochi.

### Opzioni utili dell'Host

```text
--demo                       nave dimostrativa: nessun gioco o passphrase richiesti
--advertise-host <IP>        IP del PC inserito nel QR di abbinamento
--port <PORTA>               porta WSS per il tablet (default 4747)
--admin-port <PORTA>         porta del pannello admin locale (default 4780, solo 127.0.0.1)
--game-addr <HOST:PORTA>     endpoint gRPC del gioco (default 127.0.0.1:2942)
--data-dir <CARTELLA>        configurazione, certificato TLS e abbinamenti
--read-only                  blocca tutti i comandi del tablet (solo monitoraggio)
--no-remember-passphrase     non ricordare la passphrase tra un riavvio e l'altro
```

Per provare tutto senza avviare Star Citizen:

```bash
# Windows
.\starpanels-host-windows-x64.exe --demo
# Linux
starpanels-host --demo
```

In demo il pannello admin mostra “Modalità demo” e non chiede la passphrase.

## 3. Installa l'app sul tablet Android

Puoi installare l'APK in due modi.

### Con ADB (consigliato per sviluppatori)

1. Sul tablet abilita **Opzioni sviluppatore → Debug USB** e collegalo al PC.
2. Verifica che sia riconosciuto e installa:

   ```bash
   adb devices
   adb install -r StarPanels-android-0.1.3-debug.apk
   ```

3. Apri **StarPanels** sul tablet.

### Senza PC (download diretto sul tablet)

1. Apri la pagina della release dal browser del tablet e scarica `StarPanels-android-0.1.3-debug.apk`.
2. Quando Android chiede di consentire l'installazione di app da questa origine, abilitalo per il browser o il file manager e completa l'installazione.
3. Apri **StarPanels**.

> L'APK della prima alpha è firmato con la chiave di debug di Android e pesa circa 59 MB. Va bene per installazione manuale e test; aggiornamenti futuri con una chiave di firma diversa potrebbero richiedere la disinstallazione della versione precedente.

Al primo avvio Android chiede il permesso **Notifiche**: serve per la notifica persistente del monitoraggio e per gli allarmi in background. La fotocamera viene chiesta solo quando tocchi “Scansiona il QR”.

## 4. Abbina il tablet all'Host

1. Assicurati che PC e tablet siano sulla stessa rete Wi-Fi/LAN (evita reti ospiti con isolamento client).
2. Sul PC apri **http://127.0.0.1:4780**: nella scheda **Abbina un tablet** trovi QR, codice di abbinamento e link.
3. Controlla che l'indirizzo mostrato accanto al QR (`--advertise-host`) sia l'IP LAN del PC. Se non lo è, riavvia l'Host con l'indirizzo corretto:

   ```bash
   starpanels-host --advertise-host 192.168.1.50
   ```

   Puoi anche usare il link di abbinamento e incollarlo nell'app: l'IP è contenuto nel link.
4. Sul tablet, nella schermata di abbinamento:
   - tocca **Scansiona il QR dell'Host** e inquadra il QR sullo schermo del PC; oppure
   - copia il **link di abbinamento** dal pannello admin e incollalo nell'app, poi tocca **Associa**.
5. L'app salva l'abbinamento (host, porta, impronta TLS, token del dispositivo) e apre la console. Da quel momento si riconnette da sola all'avvio.

Se il tablet non si collega:

- controlla che l'IP nel QR/link sia raggiungibile dal tablet (`http://<IP>:4747` non deve necessariamente mostrare una pagina, ma la porta deve essere aperta);
- apri la porta TCP 4747 nel firewall del PC sulla rete privata;
- verifica che la Wi-Fi non isoli i client;
- rigenera il QR dal pannello admin con **Nuovo codice di abbinamento** se il codice è stato ruotato.

## 5. Primo utilizzo della console

- In alto trovi lo stato del collegamento: **LIVE** (dati reali), **DEMO** (nave dimostrativa), **NON COLLEGATO** / **IN ATTESA** (gioco non collegato o dati non aggiornati), **LINK PERSO** (tablet non raggiunge l'Host).
- Nella schermata **Volo** trovi strumenti, carburanti, scudi/scafo, quantum, sistemi e i pulsanti **FLIGHT READY** e **ACCENDI / SPEGNI NAVE**.
- **MFD** mostra il deck MFD: **Energia** (Flight Ready, accensione nave, gruppi scudi/armi/motori, stati in sola lettura di reattori/raffreddatori/supporto vitale/gravità/sensori), **Scudi** (livello complessivo e settori), **Armi** (prontezza, elenco, contromisure, configurazione mirino) e **Controllo danni** (scafo, 10 annunciatori di sottosistema, in sola lettura). Tocca **Espandi** per aprire un riquadro a schermo intero e **Torna al deck** per rientrare. Power pips di distribuzione, riparazioni e Ripara tutto non sono nell'API del gioco e non compaiono come pulsanti.
- **Sistemi** contiene alimentazione, gruppi di bordo e toggle IFCS.
- **Armi** mostra armi, contromisure e configurazione mirino (fuoco e lancio contromisure non sono esposti dall'API del gioco).
- **Quantum** mostra stato, target, ETA, distanza e modalità; **Utilità** luci, carrello, porte, radar/ATC/hail e comandi di emergenza con pressione prolungata; **Log** registro allarmi ed editor delle regole.
- Se un pulsante è grigio, può dipendere da: Host in **Solo lettura**, gioco non collegato, dato di stato assente, azione non presente nell'allowlist del sedile/nave, oppure comando in corso. L'app non cambia mai un toggle senza conferma della telemetria.
- Gli allarmi si riconoscono con **ACK / Riconosci** e si silenziano per 2 minuti con **Silenzia 2 min**; le soglie si modificano da **Log** e vengono salvate dall'Host.

## 6. Disinstallazione e aggiornamento

- **Host:** chiudi il processo (Ctrl+C) e cancella l'eseguibile. La configurazione si trova nella cartella dati utente/starpanels (`--data-dir` per cambiarla) e contiene codice di abbinamento, hash dei token, flag solo lettura, regole e — se non usi `--no-remember-passphrase` — la passphrase ricordata nel file privato separato `passphrase` (permessi `0600` su Unix). Per eliminarla cancella la cartella dati oppure premi **Dimentica passphrase** nel pannello admin.
- **Tablet:** tieni premuto sull'icona dell'app → **Disinstalla**. In alternativa, dal pannello admin revoca il dispositivo prima di dismetterlo.
- **Aggiornamento Host:** sostituisci il file eseguibile con quello della nuova release e riavvia. La passphrase ricordata viene riusata automaticamente; se è cambiata, inserisci la nuova nel pannello admin e diventa la nuova copia ricordata.
- **Aggiornamento app:** `adb install -r` con lo stesso APK di origine (stessa chiave di firma) conserva l'abbinamento; in caso di chiave diversa disinstalla e riabbina.
- **Revoca di un tablet:** pannello admin → **Dispositivi abbinati** → **Revoca**; il tablet perde il token e torna alla schermata di abbinamento.

## 7. Compilare dai sorgenti (facoltativo)

Servono Rust stable recente e `protoc` per l'Host; JDK 17 e Android SDK 35 per l'app.

```bash
# Host Linux
cd host
cargo test --lib
cargo build --release
./target/release/starpanels-host

# Host Windows (PowerShell con toolchain MSVC e protoc nel PATH)
cd host
cargo build --release
.\target\release\starpanels-host.exe

# App Android
cd app
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk   # o JDK 17 equivalente
./gradlew assembleDebug
adb install -r build/outputs/apk/debug/StarPanels-debug.apk
```

I binari Host per Windows e Linux vengono anche compilati automaticamente dai workflow GitHub Actions in `.github/workflows/build.yml` a ogni push. Maggiori dettagli su architettura, protocollo e allarmi in [docs/ARCHITECTURE.it.md](docs/ARCHITECTURE.it.md) e [docs/ALERTS.it.md](docs/ALERTS.it.md).

## Verifica dei file scaricati

Ogni release include `SHA256SUMS.txt`. Su Linux:

```bash
sha256sum -c SHA256SUMS.txt
```

Su Windows (PowerShell):

```powershell
Get-FileHash .\starpanels-host-windows-x64.exe -Algorithm SHA256
```

Confronta l'impronta con quella in `SHA256SUMS.txt`.

## Note su licenza e marchi

StarPanels è un progetto indipendente e non ufficiale, non approvato né supportato da Roberts Space Industries o Cloud Imperium Games. Il codice è distribuito sotto Star Citizen Developer Terms and Licence (`LICENSE`): uso gratuito e non commerciale per progetti Star Citizen. Vedi [NOTICE.md](NOTICE.md) e [LICENSE](LICENSE).
