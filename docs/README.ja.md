# Dentarune Player

[English](../README.md) · [Русский](README.ru.md) · [繁體中文](README.zh-TW.md) · **日本語** · [Deutsch](README.de.md) · [Español](README.es.md) · [Français](README.fr.md) · [Indonesia](README.id.md) · [Italiano](README.it.md) · [Polski](README.pl.md) · [Português](README.pt.md) · [한국어](README.ko.md)

Jetpack Compose と AndroidX Media3 で構築された Android 向けオフラインローカル音楽プレーヤー。One UI 風の滑らかなジェスチャー、ジャケット連動アンビエントグロー、同期歌詞、タグ編集、LAN 同時再生、Google ドライブ同期に対応。

## 主な機能

- **ローカル音楽ライブラリ**：高速 MediaStore インデックス、フォルダ絞り込み、シングル/EP/アルバム自動判別、タブ並び替え、即時検索。
- **同期・単語別歌詞**：LRC / TTML によるカラオケ風ワードハイライト、オフラインキャッシュ、代替歌詞選択、手動タップ同期エディター。
- **タグ編集＆オンライン検索**：MP3 (ID3v2)・FLAC・Ogg/Opus・MP4/M4A・WAV/AIFF のタグと埋め込みアートワークを直接編集。MusicBrainz・Cover Art Archive・iTunes・Deezer 検索と元に戻す機能付き。
- **LAN 一緒に聴く**：同一 Wi-Fi / LAN 内の複数端末でリアルタイム同期再生、共有キュー、QR / NFC クイック接続。
- **Dentarune Cast**：対応ネットワークレシーバーへローカル音声を直接ストリーミングし、リモート音量調整に対応。
- **Google ドライブ同期**：選択したアルバムやシングルをクラウドにバックアップし、別端末へダウンロード。
- **アダプティブ UI＆Ambient Glow**：4 種類のテーマモード、HSV カスタムカラー、ミニプレーヤーからのシームレス展開ジェスチャー、タブレット/横画面の 2 ペイン表示。
- **再生統計＆オーディオ機能**：再生回数・時間ランキング、クロスフェード、音量ノーマライズ、スリープタイマー。
- **12 言語対応**：英語・ロシア語・繁体字中国語・日本語・ドイツ語・スペイン語・フランス語・インドネシア語・イタリア語・ポーランド語・ポルトガル語・韓国語。

## ビルドと開発

### 前提条件
- JDK 17 または JDK 21
- Android SDK（Compile / Target API 36、Min SDK 24 / Android 7.0+）

### Debug APK のビルド
```bash
./gradlew assembleDebug
```

### ユニット＆Robolectric テストの実行
```bash
./gradlew testDebugUnitTest
```

### リリース署名（任意）
`./gradlew assembleRelease` 実行前に環境変数 `KEYSTORE_PATH`、`KEYSTORE_PASSWORD`、`KEY_ALIAS`、`KEY_PASSWORD` を設定してください（未設定時は debug キーにフォールバック）。

## 技術スタック

- **UI**：Jetpack Compose、Material 3
- **オーディオ**：AndroidX Media3 (`ExoPlayer`, `MediaSessionService`)
- **ストレージ**：Room Database、SharedPreferences、Scoped Storage / SAF
- **ネットワーク**：OkHttp、ローカル HTTP/UDP LAN 同期・Cast サーバー
- **画像**：Coil、Ambient Glow パレット抽出

## フィードバック・お問い合わせ

バグ報告、機能リクエスト、その他のお問い合わせはこちらから：

- **GitHub Issues**：[Issue を作成](https://github.com/daniilobolsky-crypto/Dentarune-player/issues)
- **X（DM 開放中）**：[@Dentarune](https://x.com/Dentarune)
- **メール**：[d93883256@gmail.com](mailto:d93883256@gmail.com)

## ライセンス

本プロジェクトは [GNU General Public License v3.0](../LICENSE) の下で公開されています。
