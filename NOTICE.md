# Notice

This project is unofficial and independent. It is neither endorsed or supported by Roberts Space Industries or Cloud Imperium Games.

StarPanels è un progetto indipendente e non ufficiale. Non è approvato, sponsorizzato o supportato da Roberts Space Industries né da Cloud Imperium Games. “Star Citizen”, “Roberts Space Industries”, “Cloud Imperium” e i marchi correlati appartengono ai rispettivi titolari. “GameGlass” è un prodotto di terzi, citato solo come riferimento di mercato: nessun codice, asset o marchio GameGlass è usato in questo repository.

## Licenza del progetto

Il codice e la documentazione originali di questo repository sono distribuiti sotto **Star Citizen Developer Terms and Licence** (vedi `LICENSE`). In sintesi: uso, adattamento e condivisione gratuiti per progetti Star Citizen non commerciali; nessun prezzo, pubblicità, sponsorizzazione o paywall; branding proprio e nessuna indicazione di approvazione ufficiale. La sintesi non sostituisce il testo della licenza.

## Componenti di terze parti

- **Star Citizen SDK** (`sc-telemetry-proto`, `sc-telemetry-client`), di Cloud Imperium Games: non è incluso nei sorgenti ma è scaricato come dipendenza Cargo dal repository pubblico `https://github.com/cig-oss/starcitizen-sdk` al tag `sc-5.0.4`. È soggetto alla Star Citizen Developer Terms and Licence; il testo è incluso nel repository della dipendenza scaricata.
- **Font**: Barlow Condensed, IBM Plex Sans e IBM Plex Mono sono distribuiti sotto SIL Open Font License 1.1. Le licenze sono in `docs/licenses/`. I file font sono inclusi nell'app e nei sorgenti dei mockup.
- **Librerie Rust**: elencate in `host/Cargo.lock` (tra cui Tokio, Axum, tokio-tungstenite, rustls, rcgen, qrcode). Ogni crate mantiene la propria licenza.
- **Librerie Android**: AndroidX / Jetpack Compose, Kotlin, kotlinx.coroutines, kotlinx.serialization, OkHttp e ZXing Android Embedded (`com.journeyapps:zxing-android-embedded`), ciascuna sotto la propria licenza (in prevalenza Apache License 2.0). Le versioni sono in `app/build.gradle.kts`.
- **Mockup e design**: i mockup in `docs/mockups/` e l'interfaccia dell'app sono originali del progetto. Non contengono icone, font, loghi o screenshot di CIG o GameGlass. Il logo StarPanels è un disegno originale.

## Dati e marchi

StarPanels non è affiliato a Cloud Imperium Games. L'uso di nomi di giochi o marchi serve solo a descrivere compatibilità. La telemetria trattata dall'Host riguarda esclusivamente il client di gioco locale del giocatore e non viene inviata a server remoti, né aggregata o condivisa.
