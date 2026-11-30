# Dentarune Player

[English](../README.md) · [Русский](README.ru.md) · [繁體中文](README.zh-TW.md) · [日本語](README.ja.md) · [Deutsch](README.de.md) · [Español](README.es.md) · [Français](README.fr.md) · [Indonesia](README.id.md) · **Italiano** · [Polski](README.pl.md) · [Português](README.pt.md) · [한국어](README.ko.md)

Un lettore musicale locale offline-first per Android sviluppato con Jetpack Compose e AndroidX Media3, con gesti fluidi in stile One UI, Ambient Glow dinamico, testi sincronizzati, editor di tag, ascolto condiviso in LAN e sincronizzazione Google Drive.

## Funzionalità

- **Libreria locale**: Indicizzazione rapida MediaStore, filtro cartelle, rilevamento singoli/EP/album, ordine schede personalizzabile e ricerca istantanea.
- **Testi sincronizzati e parola per parola**: Supporto LRC e TTML, cache offline, scelta testi alternativi ed editor manuale di sincronizzazione.
- **Editor tag e ricerca online**: Modifica diretta di tag e copertine per MP3 (ID3v2), FLAC, Ogg/Opus, MP4/M4A e WAV/AIFF con MusicBrainz, Cover Art Archive, iTunes e Deezer.
- **LAN Ascolta insieme**: Riproduzione sincronizzata su più dispositivi in Wi-Fi locale con coda condivisa e connessione rapida QR / NFC.
- **Dentarune Cast**: Streaming audio locale verso ricevitori di rete compatibili.
- **Sincronizzazione Google Drive**: Backup e download di album e singoli selezionati.
- **Design adattivo e Ambient Glow**: 4 temi, selettore HSV, transizioni gestuali continue e layout a doppio pannello.
- **Statistiche e audio**: Classifiche di ascolto, crossfade, normalizzazione volume e timer di spegnimento.
- **12 lingue**: Interfaccia tradotta in 12 lingue.

## Compilazione e sviluppo

### Requisiti
- JDK 17 o JDK 21
- Android SDK (Compile / Target API 36, Min SDK 24 / Android 7.0+)

### Compila APK Debug
```bash
./gradlew assembleDebug
```

### Esegui test Unit e Robolectric
```bash
./gradlew testDebugUnitTest
```

### Firma Release (opzionale)
Imposta `KEYSTORE_PATH`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` e `KEY_PASSWORD` prima di `./gradlew assembleRelease`.

## Stack tecnologico

- **UI**: Jetpack Compose, Material 3
- **Audio**: AndroidX Media3 (`ExoPlayer`, `MediaSessionService`)
- **Archiviazione**: Room Database, SharedPreferences, Scoped Storage / SAF
- **Rete**: OkHttp, server locale HTTP/UDP per LAN e Cast
- **Immagini**: Coil, estrazione colori Ambient Glow

## Feedback e contatti

Hai trovato un bug o vuoi proporre una funzione?

- **GitHub Issues**: [Apri una Issue](https://github.com/daniilobolsky-crypto/Dentarune-player/issues)
- **X (DM aperti)**: [@Dentarune](https://x.com/Dentarune)
- **Email**: [d93883256@gmail.com](mailto:d93883256@gmail.com)

## Licenza

Questo progetto è distribuito sotto la licenza [GNU General Public License v3.0](../LICENSE).
