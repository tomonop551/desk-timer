# Desk Time

卓上に置いて使う、Android / iOS 向けの小さな時計アプリ。
Kotlin Multiplatform の共通モジュールと、Android の Jetpack Compose、iOS の SwiftUI で構成しています。

## できること

- 時計のみ / 写真1枚を固定 / 選択フォルダのスライドショー。
- スライドショー間隔は **1〜3,600秒** の整数で自由に入力。
- フォルダ直下の画像をファイル名順に表示し、最後から先頭へ繰り返し。サブフォルダは対象外。
- スライドショーの表示位置を保存し、画面回転・アプリ復帰・再起動のあとも続きから再開。
- 24時間 / 12時間表示、日付・曜日・秒を個別に切り替え。
- 設定画面の時計をドラッグして位置を変更。画面サイズに対する相対位置で保存。
- 写真をドラッグで移動、ピンチ／スライダーで拡大（1〜3倍）して、見せたい範囲を調整。設定は再起動後も保持。
- 文字サイズ・画面の明るさを変更。設定は再起動後も保持。
- 縦・横表示。時計画面をタップして設定ボタンを表示（5秒後に自動で隠れます）。
- **完全節約モード**：スライドショー・秒表示・フォルダ走査を止め、1分1回の時刻更新・明るさ5%に固定。写真1枚の壁紙は節約中でもそのまま使えます。他の設定は消さずに上書きするので、OFFにすると元に戻ります。
- OS標準の写真・ファイル選択画面を使用。Androidの単一写真はファイル選択、iOSの単一写真は写真ライブラリ、フォルダは両OSともファイルアプリで選択。

## ダウンロード (Android)

[Releases](https://github.com/tomonop551/desk-timer/releases) から最新の `DeskTime-x.y.z.apk` をダウンロードしてインストールできます。

1. APK をダウンロードして開く。
2. 初回のみ「提供元不明アプリのインストール」を許可する。
3. インストール後、アプリを起動する。

iOS 版は GitHub からは配布していません(ソースから Xcode でビルドできます。下記「起動」を参照)。

## 起動

### Android

Android Studio でこのフォルダを開き、`androidApp` を実行してください。
JDK 17以上、Android SDK 36、Android 9（API 28）以上が必要です。

```sh
# SDKが未検出の場合は local.properties に sdk.dir を設定
./gradlew :androidApp:assembleDebug
./gradlew :shared:jvmTest :androidApp:lintDebug ktlintCheck
```

APK: `androidApp/build/outputs/apk/debug/androidApp-debug.apk`

### iOS

Xcode本体とiOS SDK、JDK 17以上をインストールしたMacが必要です。
iOS 16以上、arm64実機 / Apple Siliconシミュレータを対象としています。

1. `iosApp/DeskTime.xcodeproj` をXcodeで開く。
2. `DeskTime` ターゲットの Signing & Capabilities で自分のTeamを設定する。
3. 実機またはarm64シミュレータを選び、Run。

Build Phase が `scripts/build-ios-framework.sh` を通してKotlin共通フレームワークをビルドします。初回はGradle / Kotlin Nativeのダウンロードが必要です。Android Studio同梱のJDKがあれば自動検出し、それ以外は `JAVA_HOME` を設定してください。

```sh
xcodebuild -project iosApp/DeskTime.xcodeproj -scheme DeskTime \
  -sdk iphonesimulator -configuration Debug CODE_SIGNING_ALLOWED=NO ARCHS=arm64 build
```

この開発環境にはXcode本体がないため、**iOSのコンパイル・リンク・実機動作は未検証**です。Swift構文とplist / Xcodeプロジェクト形式は検証しています。App Store配布には署名・アイコン・配布設定も必要です。

push・PR ごとの GitHub Actions CI（`.github/workflows/ci.yml` の `ios` ジョブ、macOS ランナー）が、`:shared:iosSimulatorArm64Test` と上記の `xcodebuild` によるシミュレータ向け `iosApp` ビルドを実行して iOS のビルドを確認します。iOS の UI テスト・実機向けの署名付きビルドは対象外です。

## ライセンス

[LICENSE](LICENSE) を参照してください(MIT License)。

## 実機インストール・バッテリー計測スキル

目的に合わせて、次の2つのスキルを使用してください。

- [実機インストール：desktime-device-install](.agents/skills/desktime-device-install/SKILL.md) — AndroidのAPK導入、iOSの署名・実機実行、起動確認。
- [バッテリー計測：desktime-device-battery](.agents/skills/desktime-device-battery/SKILL.md) — 導入済みアプリの測定条件、消費量の計算、OS別診断、記録テンプレート。

インストールの依頼例：`$desktime-device-install を使って、Android実機にインストールしてください。`

計測の依頼例：`$desktime-device-battery を使って、導入済みアプリの時計のみとスライドショーのバッテリー消費を比較してください。`

## 省電力設計

- 秒OFF時は次の分境界まで待機、秒ON時は次の秒境界まで待機。短周期ポーリングはありません。
- AndroidはRESUMED時のみ、iOSはscenePhaseがactiveのときのみ時刻更新とスライドショーを実行。復帰時に現在時刻を取得。
- フォルダ走査は選択・復帰・スライドショー設定変更時のみ。毎フレーム・毎画像の走査はしません。
- 写真はバックグラウンドで長辺最大2,048pxに縮小。アニメーション画像も静止画1フレームとして表示。
- 現在の写真だけを保持し、フォルダ全体の画像をデコードしません。切り替え中は旧画像と新画像の2枚が一時的に存在します。
- 画像が1枚しかない場合はスライドショータイマーを作りません。
- 切り替えアニメーション、ネットワーク通信、広告、解析SDK、バックグラウンドサービス、CPU WakeLockはありません。
- 明るさは初期値35%。iOSではバックグラウンドに移ると元の明るさへ戻します。Androidではアプリのウインドウだけに適用。
- 設定保存は250msのデバウンスでドラッグ操作中の連続書き込みを抑えます。
- 完全節約モードON時は、フォルダ走査・画像デコード（2枚目以降）・URIアクセスを一切行いません（スライドショーのコルーチン自体が終了）。写真1枚のみ節約を許可され、選択時に1回デコードして止まります。Androidは省電力設定画面への誘導、iOSは設定アプリを開くボタンを用意しますが、端末側の省電力モード自体はアプリから変更できません。

画面の常時点灯自体には電力を消費します。特にOLEDでは固定表示による焼き付きがあり得ます。実測の電力・温度・長時間安定性は実機で確認する必要があります。「無負荷」や特定の消費電力を保証するものではありません。

## 写真の扱い

Androidは選択したURIへの読み取り権限を保持し、ファイルをコピーしません。元の写真を移動・削除したり権限を失った場合は再選択してください。

iOSの固定写真は縮小JPEGをアプリ内に1枚保存します。フォルダはsecurity-scoped bookmarkで参照します。フォルダへのアクセスが失われた場合は設定から再選択できます。

両OSともフォルダをリアルタイム監視しません。追加・削除した写真はアプリの復帰またはフォルダの再選択で反映します。クラウド上の写真はOSのファイルプロバイダが取得する場合があります。オフライン・低負荷で使う場合は端末内に保存したフォルダを選んでください。

## 構成

```text
shared/        Kotlin Multiplatform：時刻・日付整形、更新周期、位置・間隔の制約、スライドの巡回
androidApp/    Jetpack Compose：画面、永続化、OSファイル選択、縮小画像デコード
iosApp/       SwiftUI：画面、永続化、写真・フォルダ選択、縮小画像デコード
scripts/       Xcode用Kotlin frameworkビルド
docs/         手動検証手順・検証結果
```

UIとOSライフサイクルはネイティブAPIを使用し、共通ルールをKotlinで共有しています。

参考：[Kotlin / Gradleの対応表](https://kotlinlang.org/docs/gradle-configure-project.html)、[Androidの画面点灯制御](https://developer.android.com/develop/background-work/background-tasks/awake/screen-on)、[iOSのフォルダアクセス](https://developer.apple.com/documentation/uikit/providing-access-to-directories)。
