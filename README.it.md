# StarPanels

[English](README.md) | **Italiano**

Console di volo per **Star Citizen** su tablet Android, con un Host locale che gira sullo stesso PC del gioco, su **Windows** o **Linux** (incluse installazioni del gioco via Wine/Proton).

> **Progetto indipendente e non ufficiale.** Non è approvato, sponsorizzato o supportato da Roberts Space Industries né da Cloud Imperium Games. “Star Citizen” e i marchi correlati appartengono ai rispettivi titolari. StarPanels usa nome, grafica e icone propri e non include asset di CIG o di GameGlass.

![Volo](docs/mockups/01-volo.png)

| Armi | Centro allarmi |
|---|---|
| ![Armi](docs/mockups/02-armi.png) | ![Centro allarmi](docs/mockups/03-allarmi.png) |

## Download e installazione

Ultima release pubblica: **[github.com/Ando-lm/starpanels/releases/latest](https://github.com/Ando-lm/starpanels/releases/latest)**

| Piattaforma | File | Note |
|---|---|---|
| Windows 10/11 x64 | `starpanels-host-windows-x64.exe` | Host per Star Citizen nativo |
| Linux x64 | `starpanels-host-linux-x64` | Host nativo, anche con gioco in Wine/Proton |
| Android 10+ | `StarPanels-android-0.1.3-debug.apk` | Alpha, firmata con chiave di debug |

La guida passo passo (telemetria, firewall, abbinamento, primo utilizzo, aggiornamenti) è in **[INSTALL.it.md](INSTALL.it.md)**. Le sezioni successive spiegano configurazione, architettura e sviluppo.

## Lingua

- **Sorgenti, documentazione e repository: inglese di default**, con questa versione italiana dei documenti principali.
- **App Android:** inglese di default; passa automaticamente all'italiano quando il sistema operativo del dispositivo è in italiano. Rispetta anche la lingua per-app di Android 13+.
- **Host e pannello admin:** inglesi di default; passano all'italiano quando il sistema operativo del PC è in italiano. La pagina admin servita dall'Host segue la lingua dell'Host.
- **Testi generati dall'Host** (titoli/dettagli degli allarmi, titoli/descrizioni delle regole, messaggi di sistema) seguono la lingua del PC. Se il tablet viene forzato a una lingua diversa da quella dell'Host, questi testi restano nella lingua del PC; il resto dell'app segue il tablet.


## Cosa fa

- **Telemetria live** dal servizio locale di Star Citizen: velocità, altitudine, prua, carburante H2 e quantico, boost, scudi e settori, scafo, alimentazione, IFCS, quantum drive, armi e contromisure, annunciatori, posizione, contratto, diagnostica.
- **MFD Deck**: una pagina MFD originale a quattro riquadri (Energia, Scudi, Armi, Controllo danni) costruita solo con telemetria della nave e azioni allowlisted. Ogni riquadro può essere espanso a tutto il deck. I controlli energia sono limitati ai gruppi ON/OFF confermati dalla telemetria; gli scudi mostrano livello complessivo e settori; le armi mostrano prontezza, elenco, contromisure e configurazione mirino; Controllo danni è in sola lettura. I controlli non supportati sono disabilitati o spiegati, mai simulati.
- **Allarmi con stato**: carburante H2/QT, scudi disabilitati, scudi sotto soglia, scafo, missile/impatto/prossimità, boost esaurito, propulsione offline, ossigeno/salute del pilota, armi non pronte e contromisure esaurite in combattimento. Ogni allarme ha debounce, isteresi, riconoscimento, silenziamento, promemoria e canali locali (suono, vibrazione, TTS).
- **Comandi allowlisted** con conferma dello stato (in Volo, MFD e Sistemi): **Flight Ready** e **Accendi/Spegni nave**, alimentazione scudi/armi/motori, IFCS, master mode, carrello, luci, porte, quantum, configurazione mirino, radar/ATC/hail e comandi di emergenza con pressione prolungata di 1,5 s.
- **Solo rete locale**: nessun account, nessun cloud, nessuna telemetria fuori dalla LAN. L'Host ricorda l'ultima passphrase del gioco in un file privato della propria cartella dati (permessi `0600` su Unix) per ricollegarsi da solo al riavvio; non viene mai scritta nei log o inviata al tablet e può essere dimenticata dal pannello admin o disabilitata con `--no-remember-passphrase`.
- **Stessa app Android** per Host Windows e Linux: cambia solo il pacchetto dell'Host.

### Cosa l'API non permette (e che StarPanels non finge di fare)

Il servizio telemetry di Star Citizen è un gRPC locale con circa 150 campi e un elenco di azioni allowlisted. Non espone:

- radar, contatti, bersagli o coordinate;
- fuoco delle armi, lancio di decoy/noise, cambio del gruppo armi;
- distribuzione di energia a triangolo, priorità per sistema o power pips (solo booleani on/off dei gruppi; le azioni allowlisted `v_weapon_pip_*` sono impostazioni del mirino lead/lag, non di energia);
- salute dei componenti, stato soft-death, azioni di riparazione o **Ripara tutto** (solo `vehicle.health` complessivo e 10 annunciatori di sottosistema);
- assi analogici, throttle, keybind, mouse o testo;
- munizioni, mining/salvage in tempo reale, pianificazione rotta;
- azioni automatiche: la licenza consente solo comandi avviati deliberatamente dal giocatore.

Per questo la pagina Armi e l'MFD Armi mostrano stato e configurazione ma **non** hanno pulsanti Fuoco/Decoy, l'MFD Controllo danni **non** ha un pulsante Ripara, e la pagina Quantum non promette una pianificazione di rotta. Il pannello admin include una sezione **Probe API** in sola lettura con le voci allowlisted corrispondenti (energia, scudi, radar/sensori, riparazione, distribuzione/priorità) per rilevare quando il gioco esporrà nuove capacità. Vedi [docs/ARCHITECTURE.it.md](docs/ARCHITECTURE.it.md) per i dettagli.

## Architettura

```text
[Star Citizen — PC]
   gRPC locale 127.0.0.1:2942 · frame ~20 Hz · allowlist azioni
            │
[StarPanels Host — Rust, Windows o Linux]
   crate SDK CIG pinnati (sc-5.0.4) · passphrase ricordata in un file privato (opt-out)
   normalizzazione (null ≠ 0) · Alert Engine · Action Engine
   pairing QR · TLS autocertificato + pinning · WSS in LAN
            │ Wi-Fi locale · snapshot 10 Hz + eventi alert + heartbeat
            ▼
[Tablet Android — Kotlin + Jetpack Compose]
   UI · suoni/vibrazione/TTS · foreground service · ack/snooze/comandi espliciti
```

- L'**Host** è l'unico processo che parla con il gioco. Su Linux gira nativamente e raggiunge il gioco in Wine/Proton tramite il loopback condiviso; su Windows gira accanto al gioco nativo.
- Il **tablet** non conosce la passphrase e non apre la porta del gioco: si collega all'Host via WSS con certificato autocertificato e impronta SHA-256 fissata dal QR.
- **Modalità demo** integrata: l'Host genera una nave dimostrativa con valori inventati, così app, allarmi, comandi e pairing si possono provare senza avviare Star Citizen.

## Struttura del repository

```text
host/                  Host Rust (binario + libreria + test + pannello admin incorporato)
  src/                 model, protocol, alert_engine, rules, demo, game, normalize, engine, server, tls, config
  admin/index.html     pannello admin locale (servito solo su 127.0.0.1)
app/                   progetto Android (Kotlin + Compose, modulo unico)
  src/main/java/gg/starpanels/app/
    data/              modelli wire, repository WSS, pairing, TLS pinning
    alerts/            notifiche locali (tono, vibrazione, TTS)
    service/           foreground service di monitoraggio
    ui/                tema, componenti, schermate
docs/                  architettura, allarmi, mockup, licenze font
LICENSE                Star Citizen Developer Terms and Licence
NOTICE.md              marchi, terze parti, nota di indipendenza
```

## Requisiti

- **Gioco:** Star Citizen Alpha 5.0.x con il servizio telemetry (schema `sc.game.telemetry.v1`). L'SDK CIG nei crate è pinnato al tag `sc-5.0.4`; quando il gioco cambia patch, aggiorna il tag in `host/Cargo.toml`.
- **Host:** Rust stable recente (l'SDK CIG richiede Rust 1.88+), `protoc` nel `PATH`. Su Windows servono la toolchain MSVC e i Build Tools; su Linux `build-essential`, `pkg-config` e `protobuf-compiler` sono di norma sufficienti.
- **Tablet:** Android 10 o successivo (minSdk 29), consigliato un tablet 16:10 in orizzontale. L'app è bloccata in landscape.
- **Rete:** PC e tablet sulla stessa Wi-Fi/LAN, senza isolamento client. La porta WSS dell'Host (default `4747/tcp`) deve essere raggiungibile dal tablet.
- **Solo per compilare l'app:** JDK 17, Android SDK con piattaforma 35 e build-tools; Gradle 8.9 viene scaricato dal wrapper.

## Avvio rapido — Linux (nativo, gioco anche in Wine/Proton)

### 1. Abilita la telemetria in Star Citizen

In gioco: **Options → Comms, FOIP, VR & Head Tracking**, in fondo:

- **Game Telemetry** → `Yes`
- **Game Telemetry Actions** → `Yes` (necessario per i pulsanti; per i soli allarmi basta la prima voce)
- **Game Telemetry Debug Info** → `Yes` (opzionale: fps, ping e statistiche server)
- **Game Telemetry Passphrase** → copia la passphrase

In alternativa, nel file `user.cfg` della cartella del canale (es. `…/StarCitizen/LIVE/user.cfg`, anche nel prefix Wine) aggiungi e riavvia il client:

```text
server.game.telemetry.enabled = 1
server.game.telemetry.trigger.actions.enabled = 1
server.game.telemetry.debug.displayinfo = 1
```

Non impostare `grpc.client.server.external`: il servizio deve restare in ascolto solo su `127.0.0.1:2942`. Non condividere la passphrase in chat, screenshot o repository.

### 2. Avvia l'Host

```bash
cd host
cargo run --release
```

Apri il pannello admin su **http://127.0.0.1:4780**, incolla la passphrase nella sezione **Gioco** e premi **Connetti al gioco**. Quando lo stato diventa **Collegata · dati in arrivo** l'Host sta ricevendo i frame.

Opzioni principali:

```text
--demo                       nave dimostrativa, nessun gioco/passphrase richiesti
--advertise-host <IP>        IP del PC inserito nel QR (default: primo IP LAN privato rilevato)
--port <PORTA>               porta WSS per il tablet (default 4747)
--admin-port <PORTA>         porta del pannello admin locale (default 4780, solo 127.0.0.1)
--game-addr <HOST:PORTA>     endpoint gRPC del gioco (default 127.0.0.1:2942)
--data-dir <CARTELLA>        configurazione, certificato TLS, token hash (default: cartella dati utente/starpanels)
--read-only                  blocca tutti i comandi del tablet (modalità solo lettura)
--no-remember-passphrase     non salvare la passphrase tra un riavvio e l'altro
```

L'Host ricorda l'ultima passphrase inserita in un file privato separato (`passphrase`, permessi `0600` su Unix; protetto dal profilo utente su Windows) nella cartella dati, così si ricollega da solo dopo un riavvio. Non viene scritta in `config.json`, nei log o nel pannello e non viene inviata al tablet. Usa **Dimentica passphrase** nel pannello admin oppure avvia con `--no-remember-passphrase` per disattivare la persistenza. Se il gioco rigenera la passphrase, la copia salvata viene eliminata dopo il rifiuto e l'Host chiede quella nuova.

### 3. Compila e installa l'app Android

```bash
cd app
# Assicurati che JAVA_HOME punti a un JDK 17 e che l'SDK Android sia configurato:
#   export ANDROID_HOME="$HOME/Android/Sdk"   oppure crea app/local.properties con sdk.dir=…
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk
./gradlew assembleDebug
adb install -r build/outputs/apk/debug/StarPanels-debug.apk
```

Apri **StarPanels** sul tablet. La schermata di abbinamento permette di:

1. toccare **Scansiona il QR dell'Host** e inquadrare il QR mostrato nel pannello admin; oppure
2. incollare il link `starpanels://pair?…` dal pannello admin.

Al primo avvio Android chiede il permesso notifiche (serve per la notifica persistente del monitoraggio e per gli allarmi in background). Dopo l'abbinamento, il tablet salva solo host, porta, impronta TLS, token del dispositivo e nome dell'Host nelle preferenze private dell'app; il token è revocabile dal pannello admin.

Se il tablet non si collega:

- verifica che l'IP nel QR sia quello LAN giusto: riavvia l'Host con `--advertise-host 192.168.x.x`;
- apri la porta TCP 4747 in ingresso nella rete privata (ufw/firewalld su Linux, Windows Defender Firewall su Windows);
- controlla che la Wi-Fi non abbia isolamento client e che il tablet non sia su una rete ospiti.

### 4. Prova senza gioco (demo)

```bash
cd host
cargo run --release -- --demo
```

Genera una nave dimostrativa (Aurora MR) con strumenti, consumi lenti, allarmi e comandi simulati. È utile per esplorare la console, l'editor delle regole e il pairing.

Per lo sviluppo via USB si può evitare la Wi-Fi:

```bash
./target/release/starpanels-host --demo --advertise-host 127.0.0.1 --port 4747 &
adb reverse tcp:4747 tcp:4747
INVITE=$(curl -s http://127.0.0.1:4780/api/status | python3 -c 'import sys,json; print(json.load(sys.stdin)["inviteUrl"])')
adb shell am start -a android.intent.action.VIEW -d "'$INVITE'"
```

## Avvio rapido — Windows

1. Installa Rust (toolchain MSVC), `protoc` e i Visual Studio Build Tools; aggiungi `protoc` al `PATH`.
2. Avvia Star Citizen e abilita la telemetria come sopra.
3. In PowerShell:

```powershell
cd host
cargo build --release
.\target\release\starpanels-host.exe
```

4. Al primo avvio consenti a `starpanels-host.exe` di comunicare sulla rete **privata** nel prompt di Windows Defender Firewall.
5. Apri `http://127.0.0.1:4780`, inserisci la passphrase e avvia l'app Android come sopra.

Su Windows non serve WSL né Wine: l'Host è lo stesso codice Rust compilato per MSVC. L'unica app Android è la stessa. Il comportamento del servizio di gioco (loopback `127.0.0.1:2942`, stream ~20 Hz, allowlist) è identico.

## Pannello admin (http://127.0.0.1:4780)

- **Gioco:** stato della connessione, frame ricevuti, età dell'ultimo frame, azioni allowlisted, allarmi attivi, nave, probe API delle capacità; modulo per inserire la passphrase (solo in modalità live).
- **Dispositivi abbinati:** elenco dei tablet, stato collegato/non collegato, ultimo contatto, revoca immediata.
- **Solo lettura:** il tablet continua a ricevere stato e allarmi ma ogni comando viene rifiutato con `READ_ONLY`. Il flag viene mostrato in tempo reale nell'app (chip “Solo lettura” nella barra superiore e controlli disabilitati).
- **Passphrase ricordata:** la scheda Gioco mostra se l'ultima passphrase è salvata e offre **Dimentica passphrase** per eliminarla senza interrompere la sessione attuale.
- **Abbina un tablet:** QR, link di abbinamento, codice, IP LAN rilevati, impronta TLS. Il pulsante **Nuovo codice di abbinamento** invalida il vecchio QR senza scollegare i tablet già associati.
- Il pannello ascolta solo su `127.0.0.1`; non è raggiungibile dalla LAN.

## Sicurezza e privacy

- **Passphrase del gioco:** ricordata di default in un file privato separato (`passphrase`, permessi `0600` su Unix) nella cartella dati dell'Host, così l'Host si ricollega dopo un riavvio; non è cifrata oltre ai permessi del sistema operativo, quindi proteggi il tuo account utente. Non viene mai scritta in `config.json` o nei log, non è mostrata dal pannello e non viene inviata al tablet. Eliminala con **Dimentica passphrase** nel pannello admin o disattiva la persistenza con `--no-remember-passphrase`; una passphrase rifiutata viene cancellata automaticamente.
- **Canale tablet–Host:** WSS con certificato autocertificato generato al primo avvio e fissato per impronta SHA-256 nel QR. In fase di abbinamento il codice presente nel QR viene scambiato con un token casuale a 256 bit; l'Host salva solo l'hash SHA-256 del token, il tablet lo conserva nelle preferenze private. Il pannello permette la revoca.
- **Dati:** la telemetria resta su PC, loopback e rete locale. Non ci sono server, account, analytics o cloud. Il registro allarmi vive solo in memoria e si azzera al riavvio dell'Host.
- **Gioco:** l'Host non modifica file di gioco. L'abilitazione della telemetria è fatta dal giocatore nelle opzioni o in `user.cfg`. Non vengono emulate keybind, mouse o macro.
- **Tablet:** l'app tiene una notifica persistente di monitoraggio tramite foreground service di tipo `connectedDevice`; per un uso affidabile in background disattiva eventuali ottimizzazioni batteria aggressive del produttore.

## Allarmi

Il pacchetto di default contiene 14 regole: H2, carburante QT, scudi disabilitati, scudi sotto soglia, scafo, missile in arrivo, impatto, prossimità, boost critico, propulsione offline, ossigeno e salute del pilota, armi non pronte e contromisure esaurite in combattimento. Le regole si modificano dalla schermata **Log** del tablet (soglie, isteresi, contesti, ritardo, promemoria, canali) e vengono persistite dall'Host.

Ogni regola è una macchina a stati: **Inattiva → In attesa (debounce) → Attiva → Riconosciuta → promemoria → Risolta**. Riconoscere un allarme ferma l'audio ma il banner resta finché la condizione non rientra; un escalation di gravità riattiva l'allarme. I dati mancanti non vengono mai trattati come zero e, quando la telemetria è stantia, le regole sono sospese e compare un allarme di sistema. Nessuna regola invia comandi.

Dettagli, soglie di default e limiti: [docs/ALERTS.it.md](docs/ALERTS.it.md) · [English version](docs/ALERTS.md).

## Verifica e test

```bash
cd host && cargo test --lib        # 32 test: normalizzazione, allarmi, demo, protocollo, TLS, config, segreti, probe capacità, rate limit
cd app  && ./gradlew assembleDebug # build APK
```

- **Host:** test unitari su engine allarmi (debounce, isteresi, escalation, ack, snooze, promemoria, dati mancanti, contesti, stale, update regole), normalizzazione frame proto, demo, configurazione/pairing, salvataggio della passphrase, probe capacità, TLS, protocollo.
- **End-to-end verificato in demo:** Host demo → WSS/TLS con pinning → tablet Android 16 reale (HONOR HEY3-W00, 1600×2560) → pairing via link, riconnessione automatica dopo riavvio Host, comandi (`Riarma scudi`, toggle, quantum, switch scudi MFD, regole), salvataggio regola riflesso in `config.json`, notifica foreground service. MFD Deck verificato in griglia e a schermo intero, incluso l'aggiornamento dei settori scudi dopo un comando.
- **Percorso live:** verificato con Star Citizen in esecuzione sotto Wine — frame reali ricevuti su `127.0.0.1:2942`, allowlist di 191 azioni, nave `RSI Aurora Mk II` visualizzata sul tablet. In una sessione reale sono stati inoltre corretti il flag “Solo lettura” non sincronizzato nell'app e l'assenza dei comandi **Flight Ready** e **Accendi/Spegni nave**. Il probe live dell'allowlist non ha trovato azioni di riparazione/ripristino, radar/sensori o distribuzione/allocazione/priorità energia: solo `v_flightready`, `v_power_set_*`/`v_power_toggle*` e impostazioni mirino `v_weapon_pip_*`.
- **Localizzazione:** app verificata in inglese (lingua per-app `en-US`) e italiano (OS `it-IT`); Host, banner e pannello admin verificati in inglese e italiano con `LANG=en_US.UTF-8` / `LANG=it_IT.UTF-8`.

## Limiti noti e prossimi passi

- L'app è progettata per il landscape; il layout portrait non è ancora previsto.
- Distribuzione/priorità energia, alimentazione radar, riparazioni componenti, Ripara tutto e stato soft-death non sono disponibili nell'API telemetry ufficiale; l'MFD Deck non li simula.
- L'Host è un daemon con pannello web locale: tray icon, avvio automatico come servizio di sistema e installer firmati non sono ancora inclusi.
- La scansione QR usa ZXing embedded; il flusso di abbinamento è stato verificato con link/deep link, la scansione fotocamera va provata su hardware reale.
- Le soglie degli allarmi sono proposte iniziali da tarare in volo; gli annunciatori MISL/HIT/PROX vanno verificati con i valori reali della build di gioco.
- Lo schema telemetry può cambiare a ogni patch: aggiorna i crate CIG in `host/Cargo.toml` e riesegui i test.
- Funzioni future: profili per nave, tray/installer, export locale del registro, condivisione di pacchetti di regole, supporto portrait.

## Licenza e terze parti

Il codice di questo repository è distribuito sotto **Star Citizen Developer Terms and Licence** (`LICENSE`): uso, adattamento e condivisione gratuiti per progetti Star Citizen non commerciali; niente prezzi, pubblicità, sponsorizzazioni o paywall. I crate CIG non sono vendorizzati ma scaricati via Cargo dal repository ufficiale `cig-oss/starcitizen-sdk` al tag `sc-5.0.4`. I font (Barlow Condensed, IBM Plex Sans, IBM Plex Mono) sono sotto SIL Open Font License 1.1 (`docs/licenses/`). Vedi [NOTICE.md](NOTICE.md).
