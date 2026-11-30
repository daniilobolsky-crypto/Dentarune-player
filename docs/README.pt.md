# Dentarune Player

[English](../README.md) · [Русский](README.ru.md) · [繁體中文](README.zh-TW.md) · [日本語](README.ja.md) · [Deutsch](README.de.md) · [Español](README.es.md) · [Français](README.fr.md) · [Indonesia](README.id.md) · [Italiano](README.it.md) · [Polski](README.pl.md) · **Português** · [한국어](README.ko.md)

Um reprodutor de música local offline-first para Android feito com Jetpack Compose e AndroidX Media3, com gestos fluidos estilo One UI, brilho ambiente dinâmico, letras sincronizadas, editor de tags, Ouvir Juntos via LAN e sincronização com o Google Drive.

## Recursos

- **Biblioteca local**: Indexação rápida via MediaStore, filtro de pastas, detecção de singles/EPs/álbuns, ordem personalizável de abas e busca instantânea.
- **Letras sincronizadas e palavra por palavra**: Suporte a LRC e TTML, cache offline, seleção de alternativas e editor manual de sincronização.
- **Editor de tags e busca online**: Edição direta de MP3 (ID3v2), FLAC, Ogg/Opus, MP4/M4A e WAV/AIFF com busca no MusicBrainz, Cover Art Archive, iTunes e Deezer.
- **LAN Ouvir Juntos**: Reprodução sincronizada em vários dispositivos no Wi-Fi local com fila compartilhada e conexão rápida QR / NFC.
- **Dentarune Cast**: Transmissão direta de áudio local para receptores de rede compatíveis.
- **Sincronização com Google Drive**: Backup e download de álbuns e singles selecionados.
- **Design adaptativo e Ambient Glow**: 4 modos de tema, seletor HSV, transições contínuas e layout de dois painéis.
- **Estatísticas e áudio**: Rankings de reprodução, crossfade, normalização de volume e temporizador.
- **12 idiomas**: Interface traduzida em 12 idiomas.

## Compilação e desenvolvimento

### Requisitos
- JDK 17 ou JDK 21
- Android SDK (Compile / Target API 36, Min SDK 24 / Android 7.0+)

### Compilar APK Debug
```bash
./gradlew assembleDebug
```

### Executar testes Unit e Robolectric
```bash
./gradlew testDebugUnitTest
```

### Assinatura de Release (opcional)
Defina `KEYSTORE_PATH`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` e `KEY_PASSWORD` antes de `./gradlew assembleRelease`.

## Stack técnica

- **UI**: Jetpack Compose, Material 3
- **Áudio**: AndroidX Media3 (`ExoPlayer`, `MediaSessionService`)
- **Armazenamento**: Room Database, SharedPreferences, Scoped Storage / SAF
- **Rede**: OkHttp, servidor local HTTP/UDP para LAN e Cast
- **Imagens**: Coil, extração de cores Ambient Glow

## Feedback e contato

Encontrou um bug ou tem uma sugestão?

- **GitHub Issues**: [Abrir uma Issue](https://github.com/daniilobolsky-crypto/Dentarune-player/issues)
- **X (DMs abertas)**: [@Dentarune](https://x.com/Dentarune)
- **E-mail**: [d93883256@gmail.com](mailto:d93883256@gmail.com)

## Licença

Este projeto está licenciado sob a [GNU General Public License v3.0](../LICENSE).
