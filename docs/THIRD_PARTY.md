# Third-Party Libraries & Licenses

## Audio Metadata Tag Reading & Writing

### 1. Kyant0 TagLib (`io.github.kyant0:taglib:1.0.5`)
- **Artifact**: `io.github.kyant0:taglib:1.0.5` (Maven Central)
- **Underlying Native Library**: [TagLib Audio Meta-Data Library](https://taglib.org/) ([github.com/taglib/taglib](https://github.com/taglib/taglib))
- **Android JNI Wrapper Repository**: [github.com/Kyant0/taglib](https://github.com/Kyant0/taglib)
- **Minimum Android SDK**: `minSdk = 23` (project `minSdk = 24`)
- **Supported Audio Formats**:
  - MP3 (`ID3v2.3`, `ID3v2.4`, `ID3v1`)
  - MP4 / M4A (`AAC`, `ALAC` via `moov/udta/meta/ilst` atoms)
  - FLAC (`Vorbis Comments` + `METADATA_BLOCK_PICTURE`)
  - Ogg Vorbis & Opus (`Vorbis Comments` / `OpusTags` + `METADATA_BLOCK_PICTURE`)
  - WAV / RIFF (`ID3v2` chunk & `LIST/INFO` chunk) and AIFF (`ID3 ` chunk)
- **License**:
  - TagLib is dual-licensed under the **GNU Lesser General Public License v2.1 (LGPL-2.1-or-later)** and the **Mozilla Public License 1.1 (MPL-1.1)**.
  - The Android wrapper `io.github.kyant0:taglib` distributes TagLib as a dynamically loaded shared library (`libtaglib.so`) inside the Android AAR (`jni/{arm64-v8a,armeabi-v7a,x86,x86_64}/libtaglib.so`), which satisfies LGPL-2.1 dynamic linking requirements.
- **APK Size Impact**:
  - AAR archive size: ~1.49 MB (`1,560,801` bytes across all 4 ABIs).
  - Per-ABI uncompressed native library (`libtaglib.so`) sizes:
    - `arm64-v8a`: ~1.03 MB (`1,080,000` bytes)
    - `armeabi-v7a`: ~675 KB (`691,640` bytes)
    - `x86`: ~1.01 MB (`1,034,904` bytes)
    - `x86_64`: ~1.04 MB (`1,085,976` bytes)
  - Estimated compressed APK delta: ~420–550 KB per single-ABI split APK, or ~1.45 MB for a universal fat APK.
- **R8 / ProGuard Configuration**:
  - `-keep class com.kyant.taglib.** { *; }` is declared in `app/proguard-rules.pro` (and bundled in the AAR consumer rules) so JNI callback classes (`Metadata`, `Picture`, `AudioProperties`, `TagLib`) are never stripped or obfuscated.
