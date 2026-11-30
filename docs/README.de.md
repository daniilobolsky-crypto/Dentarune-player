# Dentarune Player

[English](../README.md) · [Русский](README.ru.md) · [繁體中文](README.zh-TW.md) · [日本語](README.ja.md) · **Deutsch** · [Español](README.es.md) · [Français](README.fr.md) · [Indonesia](README.id.md) · [Italiano](README.it.md) · [Polski](README.pl.md) · [Português](README.pt.md) · [한국어](README.ko.md)

Ein Offline-First-Musikplayer für Android auf Basis von Jetpack Compose und AndroidX Media3 – mit flüssigen One-UI-Gesten, dynamischem Album-Cover-Glow, synchronisierten Songtexten, Tag-Editor, LAN-Gemeinsam-Hören und Google-Drive-Sync.

## Funktionen

- **Lokale Musikbibliothek**: Schnelle MediaStore-Indexierung, Ordnerfilter, Single/EP/Album-Erkennung, anpassbare Tab-Reihenfolge und Sofortsuche.
- **Synchronisierte & Wort-für-Wort-Songtexte**: LRC- und TTML-Unterstützung, Offline-Cache, Alternativenauswahl und manueller Sync-Editor.
- **Tag-Editor & Online-Suche**: Direktes Bearbeiten von MP3 (ID3v2), FLAC, Ogg/Opus, MP4/M4A und WAV/AIFF inkl. Cover, mit MusicBrainz, Cover Art Archive, iTunes & Deezer sowie Rückgängig-Funktion.
- **LAN Gemeinsam hören**: Synchronisierte Wiedergabe im lokalen WLAN mit gemeinsamer Warteschlange und QR-/NFC-Schnellverbindung.
- **Dentarune Cast**: Direktes Streaming an kompatible Netzwerkempfänger mit Lautstärkeregelung.
- **Google-Drive-Sync**: Ausgewählte Alben und Singles sichern und auf anderen Geräten herunterladen.
- **Adaptives Design & Ambient Glow**: 4 Theme-Modi, HSV-Farbwähler, fließende MiniPlayer-Gesten und Zwei-Spalten-Layout für Tablets/Querformat.
- **Hörstatistiken & Audio**: Wiedergabe-Rankings, Crossfade, Lautstärkenormalisierung und Sleep-Timer.
- **12 Sprachen**: Vollständige Lokalisierung in 12 Sprachen.

## Build & Entwicklung

### Voraussetzungen
- JDK 17 oder JDK 21
- Android SDK (Compile / Target API 36, Min SDK 24 / Android 7.0+)

### Debug-APK erstellen
```bash
./gradlew assembleDebug
```

### Unit- & Robolectric-Tests ausführen
```bash
./gradlew testDebugUnitTest
```

### Release-Signatur (optional)
Setze `KEYSTORE_PATH`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` und `KEY_PASSWORD` vor `./gradlew assembleRelease` (Fallback auf Debug-Keystore).

## Technologie-Stack

- **UI**: Jetpack Compose, Material 3
- **Audio**: AndroidX Media3 (`ExoPlayer`, `MediaSessionService`)
- **Speicher**: Room Database, SharedPreferences, Scoped Storage / SAF
- **Netzwerk**: OkHttp, lokaler HTTP/UDP LAN-Sync- & Cast-Server
- **Bilder**: Coil, Ambient-Glow-Farbextraktion

## Feedback & Kontakt

Fehler gefunden, Funktionswunsch oder Fragen?

- **GitHub Issues**: [Issue öffnen](https://github.com/daniilobolsky-crypto/Dentarune-player/issues)
- **X (DMs offen)**: [@Dentarune](https://x.com/Dentarune)
- **E-Mail**: [d93883256@gmail.com](mailto:d93883256@gmail.com)

## Lizenz

Dieses Projekt steht unter der [GNU General Public License v3.0](../LICENSE).
