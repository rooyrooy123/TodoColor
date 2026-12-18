# TodoColor

Google ToDo（Google Tasks）のタスクを、リストごとの色で Google カレンダーに出すアプリです。Android 版と Windows 版があり、同じタスクと設定を共有します。

Google カレンダー標準の ToDo 表示は色を変えられず、完了したタスクも区別しにくいので、リストごとに専用のカレンダーを作って同期しています。

![Windows 版のメイン画面](docs/screenshots/main-all.png)

## できること

- **カレンダー同期**
  - 期限のあるタスクを、リストごとのカレンダーに終日予定として出します。
  - 完了したタスクは、薄い色の「完了」カレンダーに移り、タイトルに打ち消し線が付きます。
  - 何日か続くタスク（合宿など）は、初日から最終日までの予定になります。
- **事前通知**
  - 1つのタスクに複数付けられ、通知ごとに鳴らす端末（スマホ／パソコン／両方）を選べます。
  - 通知の「完了」「10分後」ボタンから、そのまま操作できます。
  - 通知の出し方・通知しない時間帯・出す通知の種類は、端末ごとに別に決められます。
- **繰り返し**
  - 毎日・毎週（曜日指定）・毎月・n日ごと。終わりは日付か回数で決められます。
  - 前の回を完了していなくても、期限日が来たら次の回を作ります。
- **Android 版**
  - ホーム画面ウィジェット（リスト切り替え、「すべて」表示、チェックで完了、行のタップで編集）。
- **Windows 版**
  - 日付ごとにまとめた一覧、右から開く編集パネル、タスクトレイ常駐。
  - `Ctrl + Alt + T` で開く「すばやく追加」。「明日 15時 歯医者」のように書くと期限と時刻を読み取ります。

Google Tasks API が持っていない情報（時刻・通知・繰り返し・最終日・リストの並び順など）は、アプリ側で `TaskMeta` / `Settings` として持ち、Google ドライブの appDataFolder で端末間に同期します。

| 編集パネル | すばやく追加 |
| --- | --- |
| ![編集パネル](docs/screenshots/editor.png) | ![すばやく追加](docs/screenshots/quick-add.png) |

## 構成

```
shared/    Android と Windows で共通のコード（純粋な Kotlin/JVM）
  core/model        永続化するデータ（kotlinx.serialization）
  core/store        JSON ファイルへの保存と、変更時刻の記録
  core/remote       Google Tasks / Calendar / Drive の REST クライアント
  core/sync         同期の流れ、設定のマージ、メイン端末の判定、カレンダー反映、繰り返し
  core/notify       通知を出すかどうかの判断、予定された通知の一覧
  core/edit         編集フォームの値と変更点、すばやく追加の日付読み取り
  core/repository   タスク・リストの書き込み
android/   Android アプリ（Jetpack Compose、WorkManager、AlarmManager、ウィジェット）
desktop/   Windows アプリ（Compose Multiplatform、タスクトレイ、トースト通知）
```

共通部分は Kotlin Multiplatform ではなく、ふつうの JVM モジュールです。Android も Windows 版も JVM で動くので、それで十分でした。

### 設計メモ

- **端末間の設定の同期**
  - 設定はタスクごと・リストごとに更新時刻を持ち、マージでは新しいほうが残ります（`SettingsMerge`）。
  - どちらの端末で実行しても同じ結果になるので、同時に書き込んでも次の同期でそろいます。
  - 更新時刻には Google のサーバー時刻を使い、端末の時計のずれが勝ち負けを決めないようにしています（`ServerClock`）。
- **メイン端末**
  - 繰り返しの次の回を作る処理とカレンダーへの反映は、二重に作らないよう1台だけが行います（`MainDevicePolicy`）。
  - 初期値はスマホです。メイン端末が1日同期しないと、もう1台が代わりに行います。
- **通知の判断**
  - 「通知ごとの出し先」と「端末ごとの設定」を純粋な関数で判断し（`NotificationPolicy`）、Android と Windows で同じ結果になります。
- **API 呼び出し**
  - Google の公式クライアントライブラリは使わず、`HttpURLConnection` で REST API を直接呼んでいます。使う API が少なく、依存を小さくできるためです。
- **認証**
  - Android は Google Identity の `AuthorizationClient` を使います。パッケージ名と署名で照合されるので、client ID を埋め込みません。
  - Windows はブラウザでログインして 127.0.0.1 に戻すループバック方式（PKCE）です。リフレッシュトークンは DPAPI で暗号化して保存します。
- **Windows の通知**
  - JVM から WinRT を直接呼べないので、トーストは PowerShell 経由で出します。
  - ボタンは `todocolor://` リンクで、2つ目の起動が1つ目にリンクを渡します（`SingleInstance`）。
- **カレンダーの識別**
  - アプリが作ったカレンダーは、名前ではなく description（`todocolor:<listId>:active|done`）で見分けます。リスト名を変えても作り直しません。
- **打ち消し線**
  - カレンダーの予定タイトルには装飾を付けられないので、各文字に U+0336（結合用長い横線）を重ねています。

## ビルド

JDK 17 が必要です。

```sh
./gradlew :shared:test                 # 共通部分のテスト
./gradlew :android:assembleDebug       # Android アプリ
./gradlew :desktop:run                 # Windows アプリを起動
./gradlew :desktop:packageMsi          # Windows 用インストーラー
./gradlew :desktop:renderPreviews      # 画面のスクリーンショット（サンプルデータ）
```

### Google API の準備

自分でビルドして動かすには、Google Cloud 側で以下の設定が必要です。

1. Google Cloud でプロジェクトを作り、**Google Tasks API**・**Google Calendar API**・**Google Drive API** を有効にします。
2. OAuth 同意画面を作ります。公開前の状態で使う場合は、自分のアカウントをテストユーザーに追加します。
3. Android 版：認証情報で **Android** タイプの OAuth クライアントを作り、以下を登録します。
   - パッケージ名：`jp.todocolor.app`
   - 署名証明書の SHA-1：デバッグ用なら `./gradlew :android:signingReport` で確認できます。
4. Windows 版：認証情報で **デスクトップ アプリ** タイプの OAuth クライアントを作り、JSON をダウンロードします。初回起動時にそのファイルを選びます（リポジトリには含めません）。

## 動作環境

- Android 12（API 31）以上
- Windows 10 / 11
