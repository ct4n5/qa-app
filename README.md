# Claude Code Q&A（実験）

Claude Code の機能を Q&A 形式で引ける Android アプリ。Kotlin + Jetpack Compose。

## 画面
- ホーム：カテゴリ一覧 + キーワード検索（スペース区切りでAND）
- カテゴリ：Q をタップで A が開く。タグをタップするとそのタグで検索

## ビルド
1. Android Studio で `ClaudeCodeQA` フォルダを開く（JDK 17 以上）
2. Gradle 同期 → 実機/エミュレータで Run

コマンドラインなら：

```
./gradlew assembleDebug
# app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

`local.properties` に `sdk.dir=/path/to/Android/sdk` が必要（Android Studio なら自動生成）。

## 内容の更新
Q&A は `app/src/main/assets/qa.json` に分離してある。コードは触らずに JSON を書き換えて再ビルドすればよい。

```
{ "categories": [ { "id", "title", "summary", "items": [ { "q", "a", "tags": [] } ] } ] }
```

元ネタ：https://code.claude.com/docs/ja/features-overview （2026-12 時点）

## 構成
- `QaData.kt` … JSON 読み込みと検索
- `MainActivity.kt` … UI（Navigation ライブラリなし、状態で画面切替）
- minSdk 26 / targetSdk 35 / AGP 8.7.3 / Kotlin 2.0.21 / Gradle 8.11.1
