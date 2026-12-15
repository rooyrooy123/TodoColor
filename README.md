# TodoColor

Google ToDo（Google Tasks）のタスクを、リストごとの色で Google カレンダーに出す Android アプリです。

Google カレンダー標準の ToDo 表示は色を変えられず、完了したタスクも区別しにくいので、リストごとに専用のカレンダーを作って同期しています。

## できること

- **カレンダー同期**
  - 期限のあるタスクを、リストごとのカレンダーに終日予定として出します。
  - 完了したタスクは、薄い色の「完了」カレンダーに移り、タイトルに打ち消し線が付きます。
  - 何日か続くタスク（合宿など）は、初日から最終日までの予定になります。
- **ウィジェット**
  - リストを切り替えて表示できます。「すべて」を選ぶと全リストをまとめて出します。
  - チェックで完了、行のタップで編集、＋で追加ができます。
- **事前通知**
  - 1つのタスクに複数付けられます。通知の「完了」ボタンから、そのままタスクを完了にできます。
- **繰り返し**
  - 毎日・毎週（曜日指定）・毎月・n日ごと。終わりは日付か回数で決められます。
  - 前の回を完了していなくても、期限日が来たら次の回を作ります。
- **期限の時刻とお気に入り**
  - 期限に時刻を付けると、その30分前の通知も自動で追加されます。
- **バックアップ**
  - 色・通知・繰り返しなどのアプリ独自の設定を、Google ドライブの appDataFolder に自動で保存します。

Google Tasks API が持っていない情報（時刻・通知・繰り返し・最終日・リストの並び順など）は、アプリ側で `TaskMeta` / `Settings` として管理しています。

## 構成

```
app/src/main/java/jp/todocolor/app/
├── data/
│   ├── model/        永続化するデータ（kotlinx.serialization）
│   ├── local/        JSON ファイルへの保存（AppStore）
│   ├── remote/       Google Tasks / Calendar / Drive の REST クライアントと認証
│   └── repository/   画面から使う書き込み処理
├── domain/           繰り返しの計算など、Android に依存しないロジック
├── sync/             同期処理（WorkManager）、カレンダー反映、バックアップ
├── notification/     事前通知（AlarmManager）と通知まわりの Receiver
├── widget/           ホーム画面ウィジェット
├── ui/               Jetpack Compose の画面（main / edit / settings / picker）
└── util/             表示用の整形、色の計算
```

### 設計メモ

- **API 呼び出し**
  - Google の公式クライアントライブラリは使わず、`HttpURLConnection` で REST API を直接呼んでいます。
  - 使う API が少ないので、APK サイズと依存関係を小さくするためです。
- **認証**
  - Google Identity の `AuthorizationClient` を使っています。OAuth クライアントはパッケージ名と署名証明書の SHA-1 で照合されるので、アプリに client ID を埋め込む必要がありません。
- **カレンダーの識別**
  - アプリが作ったカレンダーは、名前ではなく description（`todocolor:<listId>:active|done`）で見分けます。
  - リスト名を変えても、カレンダーが作り直されません。
- **同期間隔**
  - WorkManager の定期実行は最短15分なので、5分後に自分を予約し直す OneTimeWork で間隔を詰めています。
  - 定期実行（15分）は、それが止まったときの保険です。
- **打ち消し線**
  - カレンダーの予定タイトルには装飾を付けられないので、各文字に U+0336（結合用長い横線）を重ねています。

## ビルド

Android Studio（JDK 17）で開くか、コマンドラインから実行します。

```sh
./gradlew assembleDebug
./gradlew testDebugUnitTest
```

### Google API の準備

自分でビルドして動かすには、Google Cloud 側で以下の設定が必要です。

1. Google Cloud でプロジェクトを作り、**Google Tasks API**・**Google Calendar API**・**Google Drive API** を有効にします。
2. OAuth 同意画面を作ります。公開前の状態で使う場合は、自分のアカウントをテストユーザーに追加します。
3. 認証情報で **Android** タイプの OAuth クライアントを作り、以下を登録します。
   - パッケージ名：`jp.todocolor.app`
   - 署名証明書の SHA-1：デバッグ用なら `./gradlew signingReport` で確認できます。

client ID をコードに書く必要はありません。

## 動作環境

Android 12（API 31）以上
