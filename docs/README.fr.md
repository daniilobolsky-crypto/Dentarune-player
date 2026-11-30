# Dentarune Player

[English](../README.md) · [Русский](README.ru.md) · [繁體中文](README.zh-TW.md) · [日本語](README.ja.md) · [Deutsch](README.de.md) · [Español](README.es.md) · **Français** · [Indonesia](README.id.md) · [Italiano](README.it.md) · [Polski](README.pl.md) · [Português](README.pt.md) · [한국어](README.ko.md)

Un lecteur de musique local hors ligne pour Android conçu avec Jetpack Compose et AndroidX Media3, doté de gestes fluides inspirés de One UI, d'une lueur ambiante dynamique, de paroles synchronisées, d'un éditeur de tags, de l'écoute partagée en LAN et de la synchronisation Google Drive.

## Fonctionnalités

- **Bibliothèque locale** : Indexation MediaStore rapide, filtrage par dossiers, détection singles/EP/albums, ordre d'onglets personnalisable et recherche instantanée.
- **Paroles synchronisées et mot à mot** : Support LRC et TTML, cache hors ligne, choix d'alternatives et éditeur manuel de synchronisation.
- **Éditeur de tags et recherche en ligne** : Modification directe des tags et pochettes MP3 (ID3v2), FLAC, Ogg/Opus, MP4/M4A et WAV/AIFF via MusicBrainz, Cover Art Archive, iTunes et Deezer.
- **Écoute partagée en LAN** : Lecture synchronisée sur plusieurs appareils en Wi-Fi local avec file partagée et connexion rapide QR / NFC.
- **Dentarune Cast** : Diffusion audio locale vers des récepteurs réseau compatibles.
- **Synchronisation Google Drive** : Sauvegarde et téléchargement d'albums et singles sélectionnés.
- **Design adaptatif et Ambient Glow** : 4 thèmes, sélecteur HSV personnalisé, transitions gestuelles fluides et double volet sur tablette/paysage.
- **Statistiques et audio** : Classements d'écoute, fondu enchaîné, normalisation du volume et minuterie.
- **12 langues** : Interface entièrement traduite en 12 langues.

## Compilation et développement

### Prérequis
- JDK 17 ou JDK 21
- Android SDK (Compile / Target API 36, Min SDK 24 / Android 7.0+)

### Compiler l'APK Debug
```bash
./gradlew assembleDebug
```

### Lancer les tests unitaires et Robolectric
```bash
./gradlew testDebugUnitTest
```

### Signature Release (optionnel)
Définissez `KEYSTORE_PATH`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` et `KEY_PASSWORD` avant `./gradlew assembleRelease` (repli sur la clé debug sinon).

## Stack technique

- **UI** : Jetpack Compose, Material 3
- **Audio** : AndroidX Media3 (`ExoPlayer`, `MediaSessionService`)
- **Stockage** : Room Database, SharedPreferences, Scoped Storage / SAF
- **Réseau** : OkHttp, serveur local HTTP/UDP pour LAN et Cast
- **Images** : Coil, extraction de palette Ambient Glow

## Retours et contact

Un bug à signaler ou une idée à proposer ?

- **GitHub Issues** : [Ouvrir une Issue](https://github.com/daniilobolsky-crypto/Dentarune-player/issues)
- **X (MP ouverts)** : [@Dentarune](https://x.com/Dentarune)
- **E-mail** : [d93883256@gmail.com](mailto:d93883256@gmail.com)

## Licence

Ce projet est distribué sous la licence [GNU General Public License v3.0](../LICENSE).
