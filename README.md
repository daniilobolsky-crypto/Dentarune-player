# Dentarune Player

**English** · [Русский](docs/README.ru.md) · [繁體中文](docs/README.zh-TW.md) · [日本語](docs/README.ja.md) · [Deutsch](docs/README.de.md) · [Español](docs/README.es.md) · [Français](docs/README.fr.md) · [Indonesia](docs/README.id.md) · [Italiano](docs/README.it.md) · [Polski](docs/README.pl.md) · [Português](docs/README.pt.md) · [한국어](docs/README.ko.md)

An offline-first local music player for Android built with Jetpack Compose and AndroidX Media3, featuring One UI-inspired fluid gestures, dynamic album-art ambient glow, synchronized lyrics, in-place tag editing, LAN Listen Together, and Google Drive sync.

## Features

- **Local Music Library**: Fast MediaStore indexing with folder filtering, smart single/EP/album detection, customizable tab order, and instant search.
- **Synchronized & Word-by-Word Lyrics**: LRC and TTML support with word-level karaoke highlighting, automatic offline caching, alternative lyrics picker, and a built-in manual tap-to-sync editor.
- **In-Place Tag Editor & Online Lookup**: Edit ID3v2 (MP3), FLAC, Ogg/Opus, MP4/M4A, and WAV/AIFF metadata and embedded cover art directly in files, with optional MusicBrainz, Cover Art Archive, iTunes, and Deezer lookup and one-step undo.
- **LAN Listen Together**: Synchronized multi-device playback over local Wi-Fi/LAN with shared queues, peer discovery, and QR/NFC Quick Connect.
- **Dentarune Cast**: Stream local audio directly to compatible network receivers with remote volume control.
- **Google Drive Sync**: Back up selected albums and singles to Google Drive and download them on other devices.
- **Adaptive Design & Ambient Glow**: 4 theme modes (Dark/Light Cover & Contrast), custom HSV accent color picker, continuous MiniPlayer-to-Fullscreen gesture transitions, and tablet/landscape two-pane layouts.
- **Listening Statistics & Audio Controls**: Play counts, listening time leaderboards, crossfade, ReplayGain/loudness normalization presets, and sleep timer.
- **12 Languages**: Full UI localization in English, Russian, Traditional Chinese, Japanese, German, Spanish, French, Indonesian, Italian, Polish, Portuguese, and Korean.

## Build & Development

### Requirements
- JDK 17 or JDK 21
- Android SDK (Compile / Target API 36, Min SDK 24 / Android 7.0+)

### Build Debug APK
```bash
./gradlew assembleDebug
```

### Run Unit & Robolectric Tests
```bash
./gradlew testDebugUnitTest
```

### Release Signing (Optional)
Set `KEYSTORE_PATH`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, and `KEY_PASSWORD` environment variables before running `./gradlew assembleRelease` (falls back to the debug keystore if unset).

## Tech Stack

- **UI**: Jetpack Compose, Material 3, adaptive portrait/landscape layouts
- **Audio**: AndroidX Media3 (`ExoPlayer`, `MediaSessionService`), custom loudness normalization
- **Storage**: Room Database, SharedPreferences, Scoped Storage / SAF
- **Networking**: OkHttp, local HTTP/UDP LAN sync & Cast server
- **Images**: Coil, Palette-based Ambient Glow extraction

## Feedback & Contact

Found a bug, have a feature idea, or want to get in touch?

- **GitHub Issues** (bug reports & feature requests): [Open an Issue](https://github.com/daniilobolsky-crypto/Dentarune-player/issues)
- **X (DMs open)**: [@Dentarune](https://x.com/Dentarune)
- **Email**: [d93883256@gmail.com](mailto:d93883256@gmail.com)

## License

This project is licensed under the [GNU General Public License v3.0](LICENSE).
