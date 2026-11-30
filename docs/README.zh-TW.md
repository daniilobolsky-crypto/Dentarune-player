# Dentarune Player

[English](../README.md) · [Русский](README.ru.md) · **繁體中文** · [日本語](README.ja.md) · [Deutsch](README.de.md) · [Español](README.es.md) · [Français](README.fr.md) · [Indonesia](README.id.md) · [Italiano](README.it.md) · [Polski](README.pl.md) · [Português](README.pt.md) · [한국어](README.ko.md)

使用 Jetpack Compose 與 AndroidX Media3 打造的 Android 離線本地音樂播放器，具備 One UI 風格流暢手勢、專輯封面動態光暈、同步歌詞、檔案標籤編輯器、區域網路同步聆聽與 Google 雲端硬碟同步。

## 主要功能

- **本地音樂庫**：快速 MediaStore 索引、資料夾篩選、單曲/EP/專輯智慧辨識、自訂分頁順序與即時搜尋。
- **同步與逐字歌詞**：支援 LRC 與 TTML 逐字高亮、離線快取、替代歌詞選擇，以及內建手動點擊對時編輯器。
- **標籤編輯器與線上搜尋**：直接編輯 MP3 (ID3v2)、FLAC、Ogg/Opus、MP4/M4A、WAV/AIFF 標籤與內嵌封面，支援 MusicBrainz、Cover Art Archive、iTunes 與 Deezer 查詢及復原。
- **LAN 一起聽**：透過本地 Wi-Fi 多裝置同步播放、共享播放佇列與 QR / NFC 快速配對。
- **Dentarune Cast**：低延遲串流本地音樂至相容網路接收端並支援遠端音量控制。
- **Google 雲端硬碟同步**：備份所選專輯與單曲至 Google Drive 並於其他裝置下載。
- **自適應介面與 Ambient Glow**：4 種主題模式、自訂 HSV 強調色、連續手勢展開播放器與平板/橫向雙欄佈局。
- **聆聽統計與音效**：播放次數與時長排行、淡入淡出、音量標準化與睡眠定時器。
- **12 種介面語言**：完整支援英文、俄文、繁體中文、日文、德文、西班牙文、法文、印尼文、義大利文、波蘭文、葡萄牙文與韓文。

## 建置與開發

### 環境需求
- JDK 17 或 JDK 21
- Android SDK（Compile / Target API 36，Min SDK 24 / Android 7.0+）

### 建置 Debug APK
```bash
./gradlew assembleDebug
```

### 執行單元與 Robolectric 測試
```bash
./gradlew testDebugUnitTest
```

### 正式版簽章（選用）
執行 `./gradlew assembleRelease` 前設定 `KEYSTORE_PATH`、`KEYSTORE_PASSWORD`、`KEY_ALIAS`、`KEY_PASSWORD` 環境變數（未設定時回退至 debug 金鑰）。

## 技術架構

- **UI**：Jetpack Compose、Material 3
- **音訊**：AndroidX Media3 (`ExoPlayer`, `MediaSessionService`)
- **儲存**：Room Database、SharedPreferences、Scoped Storage / SAF
- **網路**：OkHttp、本地 HTTP/UDP LAN 同步與 Cast 伺服器
- **影像**：Coil、Ambient Glow 色彩擷取

## 意見回饋與聯絡方式

發現錯誤、有功能建議或想聯繫開發者？

- **GitHub Issues**：[回報問題或建議](https://github.com/daniilobolsky-crypto/Dentarune-player/issues)
- **X（私訊開放）**：[@Dentarune](https://x.com/Dentarune)
- **電子郵件**：[d93883256@gmail.com](mailto:d93883256@gmail.com)

## 授權條款

本專案採用 [GNU General Public License v3.0](../LICENSE) 授權條款。
