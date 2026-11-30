# Dentarune Player

[English](../README.md) · [Русский](README.ru.md) · [繁體中文](README.zh-TW.md) · [日本語](README.ja.md) · [Deutsch](README.de.md) · **Español** · [Français](README.fr.md) · [Indonesia](README.id.md) · [Italiano](README.it.md) · [Polski](README.pl.md) · [Português](README.pt.md) · [한국어](README.ko.md)

Reproductor de música local sin conexión para Android creado con Jetpack Compose y AndroidX Media3, con gestos fluidos estilo One UI, brillo ambiental dinámico, letras sincronizadas, editor de etiquetas, LAN Escuchar Juntos y sincronización con Google Drive.

## Características

- **Biblioteca local**: Indexación rápida con MediaStore, filtro de carpetas, detección de sencillos/EP/álbumes, orden personalizable de pestañas y búsqueda instantánea.
- **Letras sincronizadas y palabra por palabra**: Soporte LRC y TTML, caché sin conexión, selector de alternativas y editor manual de sincronización.
- **Editor de etiquetas y búsqueda online**: Edita MP3 (ID3v2), FLAC, Ogg/Opus, MP4/M4A y WAV/AIFF directamente en el archivo con búsqueda en MusicBrainz, Cover Art Archive, iTunes y Deezer.
- **LAN Escuchar Juntos**: Reproducción sincronizada en varios dispositivos por Wi-Fi local con cola compartida y conexión rápida QR / NFC.
- **Dentarune Cast**: Transmisión directa a receptores de red compatibles con control de volumen.
- **Sincronización con Google Drive**: Respalda álbumes y sencillos seleccionados y descárgalos en otros dispositivos.
- **Diseño adaptativo y Ambient Glow**: 4 modos de tema, selector HSV, transición continua de minirreproductor y diseño de doble panel.
- **Estadísticas y audio**: Contadores de reproducción, crossfade, normalización de volumen y temporizador.
- **12 idiomas**: Interfaz localizada en 12 idiomas.

## Compilación y desarrollo

### Requisitos
- JDK 17 o JDK 21
- Android SDK (Compile / Target API 36, Min SDK 24 / Android 7.0+)

### Compilar APK Debug
```bash
./gradlew assembleDebug
```

### Ejecutar pruebas Unit y Robolectric
```bash
./gradlew testDebugUnitTest
```

### Firma de Release (opcional)
Define `KEYSTORE_PATH`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` y `KEY_PASSWORD` antes de `./gradlew assembleRelease` (usa debug por defecto).

## Tecnologías

- **UI**: Jetpack Compose, Material 3
- **Audio**: AndroidX Media3 (`ExoPlayer`, `MediaSessionService`)
- **Almacenamiento**: Room Database, SharedPreferences, Scoped Storage / SAF
- **Red**: OkHttp, servidor local HTTP/UDP para LAN y Cast
- **Imágenes**: Coil, extracción de color Ambient Glow

## Comentarios y contacto

¿Encontraste un error o tienes una sugerencia?

- **GitHub Issues**: [Abrir un Issue](https://github.com/daniilobolsky-crypto/Dentarune-player/issues)
- **X (mensajes directos abiertos)**: [@Dentarune](https://x.com/Dentarune)
- **Correo**: [d93883256@gmail.com](mailto:d93883256@gmail.com)

## Licencia

Este proyecto está bajo la licencia [GNU General Public License v3.0](../LICENSE).
