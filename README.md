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
Q&A は `app/src/main/assets/qa.json` に分離してある。

アプリは起動時に GitHub 上の同じファイル（main ブランチ）を取りに行き、手元より `updated` が新しければそれを使ってキャッシュする。取れないときは、キャッシュか同梱版のうち新しいほうを使う。つまり、JSON を main にマージすればアプリを作り直さなくても内容が更新される。
ただし、取得するにはリポジトリが公開されている必要がある。

```
{
  "schema": 2,
  "updated": "YYYY-MM-DD",        // データ全体の更新日。これが新しいときだけ端末側が差し替える
  "source": "既定の出典URL",
  "categories": [ { "id", "title", "summary",
    "items": [ { "q", "a", "tags": [], "checked": "YYYY-MM-DD", "source": "出典URL" } ] } ]
}
```

- 項目を直したら、その項目の `checked` と全体の `updated` を更新する
- `checked` から90日を過ぎた項目は、アプリ上で「要再確認」と赤く表示される
- 形式チェック：`python3 scripts/validate_qa.py`（CI でも実行）

## プライバシー
- アプリが通信するのは、起動時に `raw.githubusercontent.com` から `qa.json` を1回取得することだけ（HTTPS）
- 端末の情報やユーザーの操作を送る処理、解析・広告SDKはない。GitHub 側には通常のWebアクセスと同じくIPアドレス等が届く
- 端末に保存するのは取得した `qa.json` のキャッシュだけ

## 構成
- `QaData.kt` … JSON 読み込み・GitHub からの取得とキャッシュ・検索
- `MainActivity.kt` … UI（Navigation ライブラリなし、状態で画面切替）
- minSdk 26 / targetSdk 35 / AGP 8.7.3 / Kotlin 2.0.21 / Gradle 8.11.1
