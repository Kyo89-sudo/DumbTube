# DumbTube

Fork snellito di [SmartTube](https://github.com/yuliskov/SmartTube) per Fire TV / Android TV.

## Differenze rispetto a SmartTube

- **Recupero stall più rapido**: a metà video il buffering viene risolto dopo ~8 s invece di 20 s
  (all'avvio resta 20 s per non interferire con l'attestazione PoToken).
- **Cambio client automatico** se lo stall si ripete entro 2 minuti dalla ricarica.
- **Ricerca vocale rimossa** (niente pulsante microfono, niente permesso `RECORD_AUDIO`).
- **Nessun aggiornamento automatico** verso SmartTube e **nessun Crashlytics/Firebase**.
- Pacchetto separato (`app.dumbtube`): si installa accanto a SmartTube senza sovrascriverlo.

## Build

Ogni push su `main` compila l'APK con GitHub Actions (tab *Actions* → ultimo run → artifact
`DumbTube-1.0.N`). Il numero di versione cresce a ogni build.

Per Fire TV Stick 4K Max usa l'APK `armeabi-v7a` o `universal`.

## Licenza

GPL-3.0, come il progetto originale. Tutto il merito del codice di base va a Yuriy Liskov e ai
contributori di SmartTube.
