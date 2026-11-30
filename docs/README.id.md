# Dentarune Player

[English](../README.md) · [Русский](README.ru.md) · [繁體中文](README.zh-TW.md) · [日本語](README.ja.md) · [Deutsch](README.de.md) · [Español](README.es.md) · [Français](README.fr.md) · **Indonesia** · [Italiano](README.it.md) · [Polski](README.pl.md) · [Português](README.pt.md) · [한국어](README.ko.md)

Pemutar musik lokal offline-first untuk Android yang dibangun dengan Jetpack Compose dan AndroidX Media3, dilengkapi gestur halus bergaya One UI, Ambient Glow dinamis, lirik tersinkronisasi, editor tag, LAN Listen Together, dan sinkronisasi Google Drive.

## Fitur Utama

- **Pustaka Musik Lokal**: Indeks MediaStore cepat, filter folder, deteksi single/EP/album, urutan tab kustom, dan pencarian instan.
- **Lirik Tersinkronisasi & Per Kata**: Dukungan LRC dan TTML, cache offline, pemilih lirik alternatif, dan editor sinkronisasi manual.
- **Editor Tag & Pencarian Online**: Edit tag dan sampul MP3 (ID3v2), FLAC, Ogg/Opus, MP4/M4A, WAV/AIFF langsung di file dengan dukungan MusicBrainz, Cover Art Archive, iTunes, dan Deezer.
- **LAN Dengar Bersama**: Pemutaran sinkron antar perangkat di Wi-Fi lokal dengan antrean bersama dan QR / NFC Quick Connect.
- **Dentarune Cast**: Streaming audio lokal ke penerima jaringan yang kompatibel.
- **Sinkronisasi Google Drive**: Cadangkan dan unduh album atau single pilihan di perangkat lain.
- **Desain Adaptif & Ambient Glow**: 4 mode tema, pemilih warna HSV, gestur transisi mulus, dan tata letak dua panel.
- **Statistik & Audio**: Statistik pemutaran, crossfade, normalisasi volume, dan pengatur waktu tidur.
- **12 Bahasa**: Lokalisasi antarmuka lengkap dalam 12 bahasa.

## Build & Pengembangan

### Prasyarat
- JDK 17 atau JDK 21
- Android SDK (Compile / Target API 36, Min SDK 24 / Android 7.0+)

### Build APK Debug
```bash
./gradlew assembleDebug
```

### Jalankan Tes Unit & Robolectric
```bash
./gradlew testDebugUnitTest
```

### Penandatanganan Rilis (Opsional)
Atur variabel lingkungan `KEYSTORE_PATH`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, dan `KEY_PASSWORD` sebelum `./gradlew assembleRelease`.

## Teknologi

- **UI**: Jetpack Compose, Material 3
- **Audio**: AndroidX Media3 (`ExoPlayer`, `MediaSessionService`)
- **Penyimpanan**: Room Database, SharedPreferences, Scoped Storage / SAF
- **Jaringan**: OkHttp, server HTTP/UDP lokal untuk LAN & Cast
- **Gambar**: Coil, ekstraksi warna Ambient Glow

## Umpan Balik & Kontak

Menemukan bug atau punya saran fitur?

- **GitHub Issues**: [Buka Issue](https://github.com/daniilobolsky-crypto/Dentarune-player/issues)
- **X (DM terbuka)**: [@Dentarune](https://x.com/Dentarune)
- **Email**: [d93883256@gmail.com](mailto:d93883256@gmail.com)

## Lisensi

Proyek ini dilisensikan di bawah [GNU General Public License v3.0](../LICENSE).
