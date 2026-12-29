# DumbTube

Fork snellito di [SmartTube](https://github.com/yuliskov/SmartTube) per Fire TV / Android TV.

## Differenze rispetto a SmartTube

### Anti-stall

- **Recupero stall più rapido**: a metà video il buffering viene risolto dopo ~8 s invece di 20 s
  (all'avvio resta 20 s per non interferire con l'attestazione PoToken).
- **Cambio client automatico** se lo stall si ripete entro 2 minuti dalla ricarica.
- **Escalation**: 1° stall → URL nuovi; 2° → cambio client; 3° → qualità ridotta.
- Soglia separata dopo un seek (14 s), così il riempimento del buffer non fa scattare ricariche inutili.
- Senza connessione riprova con attesa crescente (1 → 30 s) invece di ogni secondo.
- Buffer alto predefinito.
- Bug corretti: pausa durante il caricamento iniziale, timer azzerato da eventi di buffering doppi,
  `lowerVideoQuality()` che poteva alzare la qualità o andare in crash.

### Tagli e UI
- Proxy, volume booster e controllo dal cellulare rimossi; solo italiano e inglese.
- Tema DumbTube predefinito, schede con angoli arrotondati, icona e banner nuovi (sorgenti in `art/`).
- Solo APK `armeabi-v7a` (Fire TV Stick 4K Max).
- **Ricerca vocale rimossa** (niente pulsante microfono, niente permesso `RECORD_AUDIO`), né la libreria che la gestiva).
- Tolti i canali per la home di Android TV (Fire OS non li usa; l'app non parte più in background all'accensione dello schermo), il doppio tocco per i touch screen e il worker del controllo remoto. I backup automatici si programmano solo se attivi.
- **Nessun aggiornamento automatico** verso SmartTube e **nessun Crashlytics/Firebase**.
- Pacchetto separato (`app.dumbtube`): si installa accanto a SmartTube senza sovrascriverlo.

## Build

Ogni push su `main` compila l'APK con GitHub Actions (tab *Actions* → ultimo run → artifact
`DumbTube-1.0.N`). Il numero di versione cresce a ogni build.


## Licenza

GPL-3.0, come il progetto originale. Tutto il merito del codice di base va a Yuriy Liskov e ai
contributori di SmartTube.

## Restare al passo con YouTube

Quando YouTube cambia qualcosa, la correzione arriva prima su SmartTube. DumbTube tiene traccia del
commit da cui deriva in `UPSTREAM.txt`.

Il workflow **Aggiornamento da SmartTube** gira lunedì e giovedì (o a mano dalla scheda Actions):

1. porta in DumbTube le novità di SmartTube e dei moduli `MediaServiceCore` e `SharedModules` con
   `scripts/upstream-sync.sh` (merge a tre vie; i file tolti in DumbTube vengono saltati);
2. compila un APK di prova;
3. apre (o aggiorna) la pull request **Aggiornamento da SmartTube** con l'elenco delle novità e
   l'esito della compilazione.

Approvi con il merge della pull request: "Build DumbTube APK" compila la nuova versione. Se ci sono
conflitti o la compilazione fallisce, la pull request lo dice e il merge va rimandato.

Requisito una tantum: in *Settings → Actions → General → Workflow permissions* attivare
**Allow GitHub Actions to create and approve pull requests**.
