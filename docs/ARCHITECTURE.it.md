# Architettura

[English](ARCHITECTURE.md) | **Italiano**

## 1. Vista d'insieme

```text
┌──────────────────────────── PC del giocatore ────────────────────────────┐
│  Star Citizen (nativo o in Wine/Proton)                                  │
│       │ gRPC locale, 127.0.0.1:2942, ~20 Hz, Bearer passphrase            │
│       ▼                                                                  │
│  StarPanels Host (Rust, un solo binario per Windows e Linux)             │
│   • SDK CIG pinnato (sc-telemetry-proto, sc-telemetry-client)             │
│   • normalizzazione frame → Snapshot JSON (null ≠ 0)                      │
│   • Alert Engine (regole, isteresi, ack, snooze, promemoria, storico)     │
│   • Action Engine (allowlist viva, rate limit 200 ms, hold, read-only)    │
│   • server WSS/TLS in LAN + pairing + token hash                          │
│   • pannello admin HTTP solo su 127.0.0.1:4780                            │
│       │ WSS locale, certificato autocertificato con pinning SHA-256       │
└───────┼──────────────────────────────────────────────────────────────────┘
        ▼
┌────────────────────────── Tablet Android ────────────────────────────────┐
│  StarPanels (Kotlin + Jetpack Compose, un solo APK)                       │
│   • StarPanelsRepository: WSS, pairing, riconnessione, watchdog, stato    │
│   • AlertNotifier: suono, vibrazione, TTS locale guidati da notifySeq     │
│   • MonitorService: foreground service connectedDevice                    │
│   • UI: Volo, MFD, Sistemi, Armi, Quantum, Utilità, Centro allarmi        │
└──────────────────────────────────────────────────────────────────────────┘
```

Non esiste alcun servizio cloud. L'Host e il tablet comunicano solo sulla LAN; il tablet non parla mai con la porta del gioco.

## 2. Host Rust

### 2.1 Moduli

| File | Responsabilità |
|---|---|
| `main.rs` | CLI (`clap`, help in inglese), bind WSS `0.0.0.0:4747` e admin `127.0.0.1:4780`, banner localizzato, avvio dei task. |
| `i18n.rs` | Lingua runtime: inglese di default, italiano se il locale del sistema inizia con `it` (`sys-locale`; `LANG`/`LC_ALL` su Linux, API di sistema su Windows). I test usano sempre l'inglese. `t()` e la macro `lfmt!` scelgono il testo. |
| `config.rs` | `config.json` (codice di abbinamento, hash dei token, solo-lettura, regole salvate), scrittura con permessi `0600` su Unix. Nessuna passphrase. |
| `secrets.rs` | Passphrase ricordata: file separato `passphrase` nella cartella dati (`0600` su Unix, profilo utente su Windows), disattivabile con `--no-remember-passphrase`, cancellata su rifiuto o richiesta dall'admin. Mai loggata né inviata ai tablet. |
| `tls.rs` | Generazione/lettura del certificato autocertificato (`cert.pem`, `key.pem`), impronta SHA-256, `TlsAcceptor` rustls. |
| `protocol.rs` | Messaggi client, URL `starpanels://pair?…`, QR SVG, messaggi server, rilevamento IP LAN. |
| `server.rs` | Accettazione TLS + WebSocket, handshake `hello`, autenticazione con codice o token, broadcast, pannello admin e API locali. |
| `engine.rs` | Loop principale a 10 Hz: demo/live, comandi, ack/snooze, modifica regole, costruzione snapshot e catalogo, stato per il pannello admin, probe capacità (`probe_actions`) dell'allowlist viva. |
| `game.rs` | Sessione live: `stream::spawn` dell'SDK CIG, inoltro di stato, frame, allowlist e `Link` RPC verso l'engine. |
| `normalize.rs` | Conversione pura `TelemetryStreamResponse` → `Snapshot`; ogni campo opzionale resta `Option`. |
| `demo.rs` | Nave dimostrativa, allowlist demo, comandi simulati, avanzamento di strumenti e quantum. |
| `model.rs` | Modelli wire camelCase condivisi con l'app. |
| `alert_engine.rs` | Macchina a stati degli allarmi; nessuna dipendenza da rete o SDK. |
| `rules.rs` | Pacchetto di default delle 14 regole, sanitizzazione delle modifiche, merge con le regole salvate. |
| `admin/index.html` | Pannello admin italiano incorporato con `include_str!`; CSS/JS inline, nessuna risorsa esterna. |
| `admin/index.en.html` | Pannello admin inglese (default sui sistemi non italiani), incorporato con `include_str!`. |

### 2.2 Modalità live

1. L'admin invia `POST /api/connect` con la passphrase. Il server la valida con `Passphrase::parse` (ASCII stampabile, ≤128 byte) e la inoltra all'engine via canale interno. Non viene loggata. Se non è attivo `--no-remember-passphrase`, l'engine salva la passphrase inviata con `SecretStore` in un file privato separato `passphrase` nella cartella dati. All'avvio l'engine carica quel file e invia un evento `AdminConnect`, così l'Host si ricollega da solo dopo un riavvio. Un rifiuto del gioco (`UNAUTHENTICATED`) cancella la copia salvata; **Dimentica passphrase** nel pannello la cancella su richiesta senza interrompere la sessione attuale.
2. L'engine crea una sessione con `sc_telemetry_client::stream::spawn(Dial { addr, passphrase, after_rejection, fast_until })`. Dopo un rifiuto, la sessione successiva usa `after_rejection = true` per rispettare il throttle del gioco.
3. Un task forwarder traduce i watch channel dell'SDK in eventi (`Status`, `Frame`, `Actions`, `Link`). Ogni evento porta un `session_id`; gli eventi di sessioni abortite vengono ignorati.
4. A ogni tick (100 ms) l'engine verifica la freschezza: sessione presente, stato SDK `connected`, ultimo frame ricevuto da meno di 2 s. Se fresco normalizza il frame, esegue l'Alert Engine e pubblica lo snapshot; altrimenti chiama `set_stale` con un motivo stabile e pubblica uno snapshot con `link.stale = true` (conservando l'ultima nave conosciuta come dato non aggiornato).
5. I comandi live vengono inviati con `trigger_game_action(&link, action, hold_ms)` in un task separato; il risultato torna all'engine come `EngineEvent::CommandFinished` e viene diffuso come `commandResult`.

Stati SDK mappati: `connecting`, `connected`, `disconnected`, `unauthenticated`. Dopo `UNAUTHENTICATED` l'SDK smette di riconnettersi; l'engine imposta `lastError` e attende una nuova passphrase dall'admin. Se la passphrase viene rigenerata in gioco, lo stream cade con `UNAUTHENTICATED` e il pannello lo mostra.

### 2.3 Modalità demo

`--demo` non crea alcuna sessione gRPC. `DemoState` mantiene uno snapshot inventato (Aurora MR) e applica i comandi ricevuti dall'app tramite la stessa allowlist e lo stesso Action Gate della modalità live. Il consumo H2 scende lentamente (18% → 10% in circa due minuti, minimo 6%) per mostrare warning e critico; il quantum attraversa `ALIGNING` (2 s), `TRAVELING` (48 s), `COOLDOWN` (3 s) e torna `IDLE`. I comandi di emergenza sono accettati ma non distruggono la nave demo.

### 2.4 Protocollo tablet–Host

Trasporto: WebSocket su TLS (`wss://host:porta/ws`), porta default 4747, messaggi JSON, limite 64 KiB per frame. Il certificato è autocertificato; l'app lo accetta solo se l'impronta SHA-256 del certificato foglia coincide con quella contenuta nel QR.

Primo messaggio del client:

```json
{"type":"hello","protocol":1,"deviceName":"HEY3-W00","pairingCode":"ABCD2345"}
```

oppure, dopo il primo abbinamento:

```json
{"type":"hello","protocol":1,"deviceName":"HEY3-W00","token":"<token casuale 256 bit>"}
```

Il codice di abbinamento resta valido finché non viene ruotato dal pannello (fino a 16 dispositivi); è pensato per essere letto solo dal pannello locale. Con il codice l'Host crea un dispositivo, salva l'hash SHA-256 del token e restituisce il token in chiaro una sola volta dentro `welcome`.

Messaggi Host → tablet:

| `type` | Contenuto |
|---|---|
| `welcome` | `protocol`, `token` (solo al primo abbinamento), `deviceId`, `hostName`, `demo`, `readOnly`. |
| `catalog` | `Catalog { v, actions[], rules[] }`. Inviato all'autenticazione e a ogni cambio di allowlist o regole. |
| `snapshot` | `Snapshot` a 10 Hz (stato, link, allarmi attivi e storico). |
| `commandResult` | `requestId`, `action`, `status`, `message`. |
| `ruleResult` | `requestId`, `ok`, `message`. |
| `error` | `code`, `message` (`UNAUTHORIZED`, `PAIRING_REJECTED`, `PAIRING_REQUIRED`, `PROTOCOL_UNSUPPORTED`, `BAD_MESSAGE`). |

Messaggi tablet → Host:

| `type` | Uso |
|---|---|
| `command` | `requestId`, `action`, `holdMs?`. Solo dopo un tocco esplicito. |
| `ack` | `alertId`. |
| `snooze` | `alertId`, `minutes` (1–60). |
| `updateRule` | `requestId`, `rule` completo; l'Host sanitizza e conserva solo i campi modificabili. |

Lo snapshot contiene: `v`, `seq`, `tsMs`, `frameSeq`, `link { demo, readOnly, gameConnected, stale, frameAgeMs, lastError }`, `game`, `ship` (identità, luci, porte, annunciatori, flight/IFCS/strumenti, alimentazione, scudi, scafo, master mode, quantum), `actor` (ruolo, modalità, posizione, giurisdizione, vitals), `weapons` (preset, impostazioni, armi, decoy/noise), `debug` e `alerts { active[], history[] }`.

### 2.5 Autenticazione e pairing

- `config.json`: `pairingCode` (8 caratteri da alfabeto senza ambigui), `devices[]` con `id`, `name`, `tokenSha256`, `createdAtMs`, `lastSeenMs`, `readOnly`, `rules[]`. Scrittura privata `0600` su Unix.
- Il token raw non viene mai salvato dall'Host. Il pannello admin mostra solo nome, ID, stato e ultimo contatto; non mostra token né hash.
- `POST /api/devices/revoke` elimina il dispositivo e chiude le connessioni attive (`Close` WebSocket). Al tentativo successivo l'app riceve `UNAUTHORIZED`, dimentica il token e torna alla schermata di abbinamento con un messaggio chiaro.
- `POST /api/pairing/rotate` genera un nuovo codice; i dispositivi già abbinati restano validi.
- `POST /api/readonly` agisce subito: il link dello snapshot cambia e i comandi vengono rifiutati con `READ_ONLY`.
- **Passphrase ricordata:** salvata fuori da `config.json` in `passphrase` (permessi `0600` su Unix) nella cartella dati, mai nei log o negli snapshot. `GET /api/status` espone solo i booleani `passphraseSaved`/`rememberPassphrase`; `POST /api/passphrase/forget` elimina il file tramite l'engine. Non è cifrata oltre ai permessi del sistema operativo: l'account utente del PC è il confine di protezione.
- L'admin è vincolato a `127.0.0.1`; non ci sono CORS aperti né esposizione LAN.

### 2.6 Action Engine

Ordine dei controlli per ogni `command`:

1. azione presente nell'allowlist corrente (demo o lista viva dal gioco) → altrimenti `UNKNOWN_ACTION`;
2. `holdMs > 0` solo se l'azione è `holdable` → altrimenti `HOLD_NOT_ALLOWED`; il valore viene limitato a 10 s; `0` equivale a tap;
3. modalità solo lettura → `READ_ONLY`;
4. rate limit locale di 200 ms per la stessa azione → `RATE_LIMITED`;
5. demo: `DemoState::apply_action`; live: `trigger_game_action` asincrono. Senza `Link` → `NOT_CONNECTED`; errori RPC → `FAILED`.

Per l'alimentazione principale l'app preferisce i comandi assoluti `v_power_set_on` / `v_power_set_off` in base a `power.powerplants` e usa `v_power_toggle` solo come fallback se i setter non sono nell'allowlist.

`probe_actions` filtra l'allowlist per parole chiave che colmerebbero i limiti attuali (`repair`, `power`, `shield`, `sensor`, `radar`, `energy`, `pip`, `mfd`, `flightready`, `distribut`, `allocat`, `priority`). Il risultato è esposto come `game.probeActions` in `GET /api/status` e nel dettaglio **Probe API** del pannello admin. La verifica live sull'allowlist di 191 azioni (schema sc-5.0.4, Alpha 5.0.x) ha restituito solo `v_flightready`, `v_power_set_*`/`v_power_toggle*` e `v_weapon_pip_*`: nessuna azione di riparazione/ripristino, radar/sensori o distribuzione/allocazione/priorità energia. `v_weapon_pip_*` sono impostazioni del mirino lead/lag/combinazione, non power pips.

Gli stati del gioco vengono normalizzati senza prefisso: `OK`, `UNKNOWN_ACTION`, `MAP_INACTIVE`, `RATE_LIMITED`, `FAILED`, `HOLD_NOT_ALLOWED`, `FILTERED`. Il client non cambia mai un toggle in modo ottimistico: mostra lo stato confermato dalla telemetria e usa il risultato del comando solo per messaggi e stato pendente.

### 2.7 Cross-platform Windows/Linux

Il core (engine, alert, protocollo, TLS, config, SDK) non contiene codice specifico di piattaforma. Le differenze sono confinate a:

- compilazione/packaging (MSVC su Windows; glibc su Linux) e scrittura privata dei file (`0600` su Unix);
- messaggio di firewall/installazione;
- directory dati predefinita (`dirs::data_dir()/starpanels`).

Su Linux il gioco in Wine/Proton condivide lo stack di rete dell'host: un listener `127.0.0.1:2942` del processo Windows è visibile all'Host nativo senza port forwarding. Su Windows vale il normale loopback. Lo stesso APK Android funziona con entrambi.

### 2.9 Localizzazione

L'inglese è la lingua sorgente/predefinita di codice, regole e messaggi. A runtime l'Host legge `sys_locale::get_locale()`: se inizia con `it`, `i18n::t`/`lfmt!` scelgono il testo italiano e viene servito `admin/index.html`; altrimenti viene servito `admin/index.en.html`. Le regole sono salvate con titoli/descrizioni inglesi canonici; `rules::localized_rules` sovrappone il testo italiano quando serve per il catalogo.

L'app Android usa `ui/Localization.kt`: le stringhe sorgente sono chiavi inglesi passate a `t()`; se `Locale.getDefault().language == "it"` (lingua di sistema o per-app Android 13+) viene usato il catalogo italiano `ItStrings.kt`, altrimenti la chiave inglese. Le risorse di notifica hanno `values/strings.xml` inglese e `values-it/strings.xml` italiano.

## 3. App Android

### 3.1 Moduli

| File | Responsabilità |
|---|---|
| `data/Models.kt` | Modelli `@Serializable` speculari allo snapshot, catalogo, regole e allarmi. Tutti i campi hanno default sicuri. |
| `data/Invite.kt` | Parsing di `starpanels://pair?host=…&port=…&fp=…&code=…&demo=…` e profilo salvato. |
| `data/StarPanelsRepository.kt` | Unica connessione OkHttp WebSocket, TLS pinning, pairing, persistenza token, riconnessione con backoff 1/2/4/6 s, watchdog snapshot, invio comandi/ack/snooze/regole, flusso `UiState` e toast. |
| `alerts/AlertNotifier.kt` | Dedupe per `alert.notifySeq`, suono (`ToneGenerator`), vibrazione, TTS italiano; anteprima locale; stato muto. |
| `service/MonitorService.kt` | Foreground service `connectedDevice`, notifica persistente, `START_STICKY`, chiama `ensureConnected`. |
| `StarPanelsApp.kt` | `AppContainer` con notifier e repository; `start()` all'avvio del processo. |
| `MainActivity.kt` | Immersive landscape, deep link `starpanels://pair`, permesso notifiche, avvio/stop del servizio in base al pairing. |
| `ui/theme/Theme.kt` | Palette “avionica pulita”, font Barlow/IBM Plex, stili. |
| `ui/components/` | `Foundations.kt` (pannelli, chip, bottoni, segmented, switch, gauge, slider, logo) e `Chrome.kt` (top bar, rail, banner allarmi, dialog impostazioni). |
| `ui/screens/` | `PairingScreen`, `MainShell`, `FlightScreen`, `MfdScreen`, `SystemsScreen`, `WeaponsScreen`, `QuantumScreen`, `UtilityScreen`, `LogScreen`. Tutte le stringhe UI sono chiavi inglesi passate da `t()`; le traduzioni italiane sono in `ItStrings.kt`. |

### 3.2 Flusso di stato

- `UiState`: `server`, `pairing`, `connected`, `localLinkLost`, `pairError`, `hostName`, `demo`, `readOnly`, `catalog`, `snapshot`, `pendingActions`.
- All'avvio il repository carica il profilo salvato e si connette; se non c'è profilo mostra `PairingScreen`.
- Un pairing riuscito salva il profilo e passa a `MainShell`. Un errore di rete durante il pairing torna alla schermata con messaggio; un token revocato/invalido dimentica il profilo e torna al pairing con l'errore dell'Host.
- Con profilo salvato, la shell resta visibile anche durante una riconnessione: `offline = !connected || localLinkLost`. Un banner locale “Collegamento al PC interrotto” sostituisce i banner del gioco finché lo snapshot non torna.
- Watchdog: nessuno snapshot per 2,3 s marca `localLinkLost`; oltre 4,8 s il socket viene cancellato per forzare una nuova connessione. I ping WebSocket ogni 6 s aiutano a rilevare link morti.
- `pendingActions` mappa azione → `requestId` finché non arriva `commandResult`; i controlli restano disabilitati durante l'attesa. `readOnly` viene riallineato a ogni snapshot da `link.readOnly`, così il passaggio solo-lettura/solo-scrittura deciso dall'admin è visibile subito anche su un tablet già collegato.

### 3.3 Notifiche e foreground service

- L'Host decide *quando* notificare incrementando `alert.notifySeq` (creazione, escalation, promemoria, fine silenziamento). L'app confronta il valore con l'ultimo visto per `alertId` e riproduce i canali abilitati dalla regola (`sound`, `vibration`, `tts`), saltando allarmi riconosciuti o silenziati.
- I suoni usano `ToneGenerator` su stream notifica; le vibrazioni pattern distinti warning/critico; il TTS è inizializzato pigramente in italiano con fallback alla lingua di sistema. Tutto passa dal main looper.
- `MonitorService` è avviato quando esiste un profilo e fermato quando si torna al pairing; mantiene il processo vivo per ricevere gli allarmi anche fuori dall'app. Su Android 13+ serve il permesso notifiche; l'app lo chiede al primo avvio.

### 3.4 UI

- Un solo layout landscape (activity `sensorLandscape`), ottimizzato per 1138×711 dp (tablet 2560×1600 a densità 360) con pesi che si adattano a schermi 16:10.
- `MainShell`: TopBar (stato link, nave, master mode, contesto, ora, campana, audio, impostazioni), banner allarmi (nascosti nella scheda Log), rail di navigazione, snackbar/toast, dialog impostazioni.
- `FlightScreen`: strumenti, carburanti con soglie lette dal catalogo regole, scudi/scafo, quantum, sistemi, comandi rapidi e pulsanti **Flight Ready** / **Accendi-Spegni nave**.
- `MfdScreen`: MFD Deck originale a quattro riquadri (Energia, Scudi, Armi, Controllo danni) con espansione a schermo intero per singolo riquadro. I comandi usano lo stesso gate dell'allowlist (`ActionContext`); stati in sola lettura e capacità non supportate vengono spiegati invece di essere simulati. Funziona anche senza nave con trattini e controlli disabilitati.
- `SystemsScreen`: pulsanti **Flight Ready** e **Accendi/Spegni nave**, alimentazione scudi/armi/motori, stato dei gruppi di bordo, 9 toggle IFCS.
- `WeaponsScreen`: elenco armi, preset, 8 celle di configurazione mirino/fuoco, contromisure in sola lettura, sintesi integrità, nota sui confini API.
- `QuantumScreen`: stato e progressi del drive, metriche destino/ETA/distanza, carburante QT, master mode, modalità operatore, nota sui limiti.
- `UtilityScreen`: luci, carrello, porte/serratura, radar/ATC/hail, identità/posizione, diagnostica, comandi di emergenza con pressione prolungata.
- `LogScreen`: registro di sessione filtrabile, riconosci/silenzia, editor di regole completo (picker, sliders, contesti, ritardo, promemoria, canali, anteprima, prova locale, salva/annulla).
- `PairingScreen`: identità e spiegazione del prodotto, scansione QR (ZXing), incolla link, stato di abbinamento, errori.

## 4. Test e verifica

- `cargo test --lib` in `host/`: 32 test (engine allarmi, regole, engine/demo, normalizzazione, configurazione/pairing, salvataggio passphrase, probe capacità, protocollo, TLS, rate limit), eseguiti con stringhe inglesi deterministiche.
- Build Android: `./gradlew assembleDebug`.
- Verifica manuale eseguita su tablet Android 16 reale con Host demo: pairing via deep link, layout di tutte le schede, comando `Riarma scudi` con risoluzione allarme, modifica regola H2 persistita, notifica foreground service.
- La sessione live è stata verificata con Star Citizen in esecuzione sotto Wine: frame reali su `127.0.0.1:2942`, 191 azioni allowlisted, `RSI Aurora Mk II` sul tablet. In esercizio sono stati corretti il riallineamento del flag solo-lettura e l'aggiunta dei comandi Flight Ready e Accendi/Spegni nave. Il probe live dell'allowlist ha confermato l'assenza di azioni di riparazione, radar/sensori e distribuzione energia.
- MFD Deck verificato sul tablet fisico in demo (griglia + riquadro espanso, switch scudi che aggiorna livello/settori e risolve l'allarme) e con telemetria live in attesa di una nave.
- Lingua: app verificata in inglese (lingua per-app `en-US`) e italiano (OS `it-IT`); Host, banner e pannello admin verificati in inglese e italiano con `LANG=en_US.UTF-8` / `LANG=it_IT.UTF-8`.

## 5. Scelte e compromessi

- **Host separato invece di esporre il gRPC del gioco:** mantenere il gioco su loopback evita di far viaggiare in chiaro passphrase e comandi sulla LAN e centralizza allowlist, rate limit, allarmi e storico.
- **Alert Engine sull'Host:** un'unica fonte di verità per più tablet futuri; l'app non duplica la logica. Il tablet rileva localmente solo la perdita del collegamento.
- **Comandi solo da tocco:** la licenza CIG vieta azioni automatiche; i banner hanno al massimo una scorciatoia esplicita (`Riarma scudi`) che richiede un secondo tocco.
- **Nessun parser di `Game.log`:** i dati vengono solo dal servizio telemetry ufficiale; eventuali dati aggiuntivi da log restano fuori scope.
- **Nessuna dipendenza da cloud:** pairing, token e configurazione sono locali; l'unico segreto persistente sul tablet è il token del dispositivo.
