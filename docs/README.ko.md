# Dentarune Player

[English](../README.md) · [Русский](README.ru.md) · [繁體中文](README.zh-TW.md) · [日本語](README.ja.md) · [Deutsch](README.de.md) · [Español](README.es.md) · [Français](README.fr.md) · [Indonesia](README.id.md) · [Italiano](README.it.md) · [Polski](README.pl.md) · [Português](README.pt.md) · **한국어**

Jetpack Compose와 AndroidX Media3로 제작된 Android 오프라인 로컬 음악 플레이어입니다. One UI 감성의 부드러운 제스처, 앨범 아트 기반 앰비언트 글로우, 동기화 가사, 태그 편집기, LAN 함께 듣기, Google 드라이브 동기화를 지원합니다.

## 주요 기능

- **로컬 음악 라이브러리**: 빠른 MediaStore 인덱싱, 폴더 필터링, 싱글/EP/앨범 자동 구분, 탭 순서 사용자 지정 및 즉시 검색.
- **동기화 및 단어별 가사**: LRC/TTML 단어 단위 하이라이트, 오프라인 캐싱, 대체 가사 선택, 수동 탭 싱크 편집기.
- **태그 편집기 및 온라인 검색**: MP3(ID3v2), FLAC, Ogg/Opus, MP4/M4A, WAV/AIFF 태그와 커버 직접 편집, MusicBrainz·Cover Art Archive·iTunes·Deezer 검색 및 실행 취소.
- **LAN 함께 듣기**: 로컬 Wi-Fi에서 여러 기기 실시간 동기화 재생, 공유 대기열, QR/NFC 빠른 연결.
- **Dentarune Cast**: 호환 네트워크 수신기로 로컬 오디오 직접 스트리밍 및 원격 볼륨 제어.
- **Google 드라이브 동기화**: 선택한 앨범/싱글 백업 및 다른 기기에서 다운로드.
- **적응형 UI 및 Ambient Glow**: 4가지 테마 모드, HSV 사용자 지정 색상, 연속 제스처 전환 및 태블릿/가로 2단 레이아웃.
- **청취 통계 및 오디오**: 재생 통계, 크로스페이드, 음량 평준화, 취침 타이머.
- **12개 언어 지원**: 12개 언어 전체 UI 현지화.

## 빌드 및 개발

### 요구 사항
- JDK 17 또는 JDK 21
- Android SDK (Compile / Target API 36, Min SDK 24 / Android 7.0+)

### Debug APK 빌드
```bash
./gradlew assembleDebug
```

### 유닛 및 Robolectric 테스트 실행
```bash
./gradlew testDebugUnitTest
```

### 릴리스 서명 (선택 사항)
`./gradlew assembleRelease` 실행 전 `KEYSTORE_PATH`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD` 환경 변수를 설정하세요(미설정 시 debug 키 사용).

## 기술 스택

- **UI**: Jetpack Compose, Material 3
- **오디오**: AndroidX Media3 (`ExoPlayer`, `MediaSessionService`)
- **저장소**: Room Database, SharedPreferences, Scoped Storage / SAF
- **네트워크**: OkHttp, 로컬 HTTP/UDP LAN 동기화 및 Cast 서버
- **이미지**: Coil, Ambient Glow 팔레트 추출

## 피드백 및 문의

버그를 발견했거나 기능 제안이 있으신가요?

- **GitHub Issues**: [이슈 등록](https://github.com/daniilobolsky-crypto/Dentarune-player/issues)
- **X (DM 열림)**: [@Dentarune](https://x.com/Dentarune)
- **이메일**: [d93883256@gmail.com](mailto:d93883256@gmail.com)

## 라이선스

이 프로젝트는 [GNU General Public License v3.0](../LICENSE) 라이선스를 따릅니다.
