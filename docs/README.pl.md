# Dentarune Player

[English](../README.md) · [Русский](README.ru.md) · [繁體中文](README.zh-TW.md) · [日本語](README.ja.md) · [Deutsch](README.de.md) · [Español](README.es.md) · [Français](README.fr.md) · [Indonesia](README.id.md) · [Italiano](README.it.md) · **Polski** · [Português](README.pt.md) · [한국어](README.ko.md)

Odtwarzacz lokalnej muzyki offline-first dla Androida zbudowany w Jetpack Compose i AndroidX Media3, z płynnymi gestami w stylu One UI, dynamiczną poświatą okładki, zsynchronizowanymi tekstami, edytorem tagów, wspólnym słuchaniem po LAN i synchronizacją Google Drive.

## Funkcje

- **Lokalna biblioteka**: Szybkie indeksowanie MediaStore, filtrowanie folderów, wykrywanie singli/EP/albumów, własna kolejność zakładek i natychmiastowe wyszukiwanie.
- **Zsynchronizowane teksty i słowo po słowie**: Obsługa LRC i TTML, pamięć podręczna offline, wybór alternatywnych tekstów i ręczny edytor synchronizacji.
- **Edytor tagów i wyszukiwanie online**: Bezpośrednia edycja tagów i okładek w MP3 (ID3v2), FLAC, Ogg/Opus, MP4/M4A i WAV/AIFF z MusicBrainz, Cover Art Archive, iTunes i Deezer.
- **Wspólne słuchanie po LAN**: Zsynchronizowane odtwarzanie w lokalnej sieci Wi-Fi ze wspólną kolejką i szybkim parowaniem QR / NFC.
- **Dentarune Cast**: Strumieniowanie lokalnego dźwięku do zgodnych odbiorników sieciowych.
- **Synchronizacja Google Drive**: Kopia zapasowa wybranych albumów i singli oraz pobieranie na inne urządzenia.
- **Adaptacyjny wygląd i Ambient Glow**: 4 tryby motywu, własny kolor HSV, płynne gesty odtwarzacza i układ dwupanelowy.
- **Statystyki i dźwięk**: Statystyki odsłuchań, crossfade, normalizacja głośności i wyłącznik czasowy.
- **12 języków**: Pełna lokalizacja interfejsu w 12 językach.

## Budowanie i rozwój

### Wymagania
- JDK 17 lub JDK 21
- Android SDK (Compile / Target API 36, Min SDK 24 / Android 7.0+)

### Zbuduj APK Debug
```bash
./gradlew assembleDebug
```

### Uruchom testy jednostkowe i Robolectric
```bash
./gradlew testDebugUnitTest
```

### Podpisywanie wydania (opcjonalnie)
Ustaw zmienne `KEYSTORE_PATH`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` i `KEY_PASSWORD` przed `./gradlew assembleRelease`.

## Technologie

- **UI**: Jetpack Compose, Material 3
- **Audio**: AndroidX Media3 (`ExoPlayer`, `MediaSessionService`)
- **Dane**: Room Database, SharedPreferences, Scoped Storage / SAF
- **Sieć**: OkHttp, lokalny serwer HTTP/UDP dla LAN i Cast
- **Obrazy**: Coil, ekstrakcja kolorów Ambient Glow

## Opinie i kontakt

Znalazłeś błąd lub masz pomysł na nową funkcję?

- **GitHub Issues**: [Utwórz zgłoszenie](https://github.com/daniilobolsky-crypto/Dentarune-player/issues)
- **X (otwarte DM)**: [@Dentarune](https://x.com/Dentarune)
- **E-mail**: [d93883256@gmail.com](mailto:d93883256@gmail.com)

## Licencja

Ten projekt jest udostępniany na licencji [GNU General Public License v3.0](../LICENSE).
