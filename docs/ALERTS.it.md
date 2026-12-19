# Allarmi

[English](ALERTS.md) | **Italiano**

Gli allarmi sono valutati dall'Alert Engine dell'Host a ogni tick (10 Hz). L'app riceve lo stato già calcolato dentro lo snapshot e si occupa solo di presentazione, riconoscimento, silenziamento e notifiche locali. Titoli, dettagli, descrizioni delle regole e testo TTS seguono la lingua del sistema dell'Host (inglese di default, italiano con sistema italiano).

## 1. Macchina a stati

Per ogni regola:

```text
Inattiva ──condizione vera──▶ In attesa (enterDelayMs) ──condizione ancora vera──▶ Attiva
   ▲                                  │                                             │
   └─────────── condizione falsa ─────┴─────────── condizione falsa ───────────────┘
                                                                                   │
Attiva ──ack──▶ Riconosciuta ──(nessun promemoria)──▶ ... ──condizione falsa──▶ Risolta (storico)
Attiva ──snooze N min──▶ Silenziata ──scadenza──▶ Attiva con nuova notifica
Attiva warning ──valore sotto soglia critica──▶ Attiva critico, stato riattivato, nuova notifica
```

- **Debounce:** la condizione deve restare vera per `enterDelayMs` prima di creare l'allarme. Un ritorno alla normalità azzera il timer.
- **Isteresi:** per le regole a soglia, una volta attiva la regola si risolve solo quando il valore supera `warningThreshold + hysteresis`. Tra soglia critica e soglia di attenzione l'allarme scala da critico a warning senza risolversi.
- **Escalation:** se un allarme attivo o riconosciuto passa da warning a critico, viene riattivato (ack e snooze azzerati), `notifySeq` aumenta e il tablet suona di nuovo.
- **Riconoscimento:** `ack` ferma i promemoria e imposta lo stato `acknowledged`; il banner resta visibile finché la condizione non rientra.
- **Silenziamento:** `snooze` (1–60 minuti, l'app usa 2) nasconde il banner e ferma i promemoria; alla scadenza l'allarme torna attivo e `notifySeq` aumenta.
- **Promemoria:** se `notify.repeatAudio` è vero e `reminderSecs > 0`, l'Host incrementa `notifySeq` ogni intervallo mentre l'allarme è attivo, non riconosciuto e non silenziato.
- **Dati mancanti:** una regola non scatta mai se il dato necessario è `None`. Un valore assente non equivale a zero.
- **Contesti:** le regole scattano solo se almeno uno dei contesti configurati è attivo nello snapshot corrente:
  - `inFlight`: nave presente, `landed == false`, gioco `IN_GAME`, menu chiuso;
  - `landed`: nave presente, `landed == true`, gioco `IN_GAME`, menu chiuso;
  - `onFoot`: attore a piedi o in EVA, gioco `IN_GAME`, menu chiuso;
  - `combat`: `inFlight` e (`operatorMode` in `COMBAT`/`MISSILE`/`TURRET` oppure `crewRole == GUNNER`).
  
  Menu aperto, front-end e loading non soddisfano nessun contesto e sospendono tutte le regole.

### Telemetria stantia

Se l'Host non riceve frame freschi (sessione assente, stato SDK non `connected`, ultimo frame più vecchio di 2 s) le regole non vengono valutate: i timer in attesa sono azzerati, i promemoria delle regole sono messi in pausa e compare un allarme di sistema `Telemetria non aggiornata` (warning). Quando i frame tornano:

1. l'allarme di sistema viene spostato nello storico come risolto;
2. viene aggiunta una voce informativa `Telemetria ristabilita` (nessun suono);
3. le regole ripartono dai rispettivi ritardi di attivazione.

L'app, indipendentemente dall'Host, mostra un banner locale se il socket WSS resta senza snapshot per più di 2,3 s e forza la riconnessione oltre 4,8 s.

## 2. Pacchetto di default

Soglie e tempi sono proposte iniziali da tarare in volo. Sono modificabili dal tablet (schermata **Log**) e persistite dall'Host in `config.json`.

| ID | Titolo | Tipo | Soglie / condizione | Contesti | Ritardo | Promemoria | Note |
|---|---|---|---|---|---|---|---|
| `fuel.h2.low` | Carburante H2 | soglia | warning ≤25%, critico ≤10%, isteresi +5% | in volo, a terra | 1,0 s | 2 min | `hydrogen_fuel` 0..1 |
| `fuel.qt.low` | Carburante QT | soglia | warning ≤20%, critico ≤5%, isteresi +5% | in volo, a terra | 1,0 s | 3 min | salta se `quantum_fuel` è assente (navi senza drive QT) |
| `shield.disabled` | Scudi disabilitati | booleana | scudi presenti e (generatori OFF oppure emettitori OFF) | in volo | 1,0 s | 30 s | critico; assente se il frame non contiene il blocco scudi |
| `shield.low` | Scudi sotto soglia | soglia | warning ≤20%, critico ≤5%, isteresi +5% | in volo | 0,5 s | 1 min | valutata solo con generatori ed emettitori ON, per non sovrapporsi a `shield.disabled` |
| `hull.low` | Scafo sotto soglia | soglia | warning ≤35%, critico ≤15%, isteresi +5% | in volo | 1,0 s | 2 min | salta se `vehicle.health` è assente |
| `threat.missile` | Missile in arrivo | booleana | annunciatore `misl` in stato major/minor | in volo, a terra | 0 s | — | critico |
| `threat.hit` | Impatto subito | booleana | annunciatore `hit` in stato major/minor | in volo, a terra | 0 s | — | warning |
| `threat.proximity` | Prossimità | booleana | annunciatore `prox` in stato major/minor | in volo, a terra | 0 s | — | warning |
| `boost.critical` | Boost esaurito | booleana | `boost.critical == true` | in volo | 0 s | — | warning |
| `systems.off` | Propulsione offline | booleana | reattori OFF, motori OFF o nucleo IFCS abilitato ma non attivo | in volo | 1,0 s | 1 min | critico; dettaglio con le cause |
| `pilot.oxygen.low` | Ossigeno basso | soglia | warning ≤25%, critico ≤10%, isteresi +5% | a piedi | 1,0 s | 1 min | rapporto `current/max` |
| `pilot.health.low` | Salute bassa | soglia | warning ≤30%, critico ≤15%, isteresi +5% | a piedi | 1,0 s | 2 min | rapporto `current/max` |
| `combat.weapons_not_ready` | Armi non pronte | booleana | 0 armi pronte su N>0 | combat | 1,0 s | 1 min | niente notifica sonora di default |
| `combat.countermeasures_empty` | Contromisure esaurite | booleana | decoy == 0 oppure noise == 0 (solo valori presenti) | combat | 1,0 s | 1 min | niente notifica sonora di default; un tipo assente non conta come zero |

Stati annunciatore considerati “in allarme”: `MINOR_FLASHING`, `MINOR_ON`, `MAJOR_FLASHING`, `MAJOR_ON`. `NOMINAL`, `OFF` e `UNSPECIFIED` non sono allarme.

### Canali di notifica

Ogni regola ha quattro interruttori: `sound` (tono di notifica), `vibration` (pattern), `tts` (voce italiana), `repeatAudio` (abilita i promemoria periodici; senza di esso `reminderSecs` non produce nuove notifiche). I default sono suono e vibrazione attivi, TTS spento, promemoria attivo per carburanti, scudi, scafo, propulsione e viti del pilota; le minacce e le regole di combattimento non ripetono.

### Allarmi di sistema

- `system.link`: `Telemetria non aggiornata`, warning, con il motivo corrente (gioco non collegato, connessione in corso, gioco non raggiungibile, in attesa di frame, dati non più aggiornati, passphrase rifiutata). Non è modificabile dall'editor delle regole.
- `system.restored`: voce informativa risolta, aggiunta allo storico quando la telemetria torna fresca.

## 3. Modifica delle regole

L'editor sul tablet invia `updateRule` con l'intera regola. L'Host applica `sanitize_rule`:

- identità, titolo, descrizione, famiglia, tipo e unità provengono sempre dal pacchetto di default; ID sconosciuti vengono rifiutati;
- `warningThreshold` ∈ [0.01, 1.0]; `criticalThreshold` ∈ [0, warning]; `hysteresis` ∈ [0, 0.25]; arrotondamento a 3 decimali;
- `enterDelayMs` ∈ [0, 10000]; `reminderSecs` ∈ [0, 3600];
- `contexts` è filtrato sui quattro contesti noti; i duplicati vengono rimossi;
- i quattro interruttori di notifica vengono copiati.

Le regole sanitizzate vengono salvate in `config.json` e il catalogo aggiornato viene inviato a tutti i tablet. Al riavvio, `merge_saved` combina le regole salvate con il pacchetto di default: eventuali nuove regole di default vengono aggiunte automaticamente.

## 4. Da verificare in gioco

La sessione live con frame reali è attiva; le seguenti assunzioni sono state progettate sullo schema proto e sulla documentazione SDK e restano da tarare in volo:

- semantica esatta degli annunciatori `MISL`, `HIT`, `PROX` nelle diverse navi e stati (lampeggiante/steady, persistenza dopo il singolo evento);
- inclusione del blocco `VehicleShields` quando generatori o emettitori sono spenti: `shield.disabled` richiede che il blocco esista per distinguere una nave con scudi spenti da una nave senza scudi;
- tempi di propagazione tra comando (`TriggerGameAction`) e aggiornamento dello stato dello snapshot (la UI resta in attesa e non cambia mai da sola il toggle);
- eventuali differenze tra `v_power_set_thrusters_*` e il gruppo `engines` di `VehiclePowerState`;
- valori reali di `boost.critical` e del consumo H2/QT per tarare le soglie.

## 5. Idee future

- profili di soglie per classe di nave (es. caccia vs nave da trasporto);
- regole su velocità del carrello in volo, temperatura, radiazioni e idratazione;
- raggruppamento di più regole in una sola famiglia visiva (es. “Scudi” con stato complessivo);
- condivisione locale di pacchetti di regole tra tablet tramite file firmato;
- export opzionale del registro solo su richiesta del giocatore.
