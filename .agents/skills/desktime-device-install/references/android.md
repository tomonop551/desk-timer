# Android実機へのインストール

## 前提

- Android 9 / API 28以上の実機。ビルドにはAndroid SDK 36、JDK 17以上。
- PCにAndroid StudioとSDK Platform-Tools。以下はmacOS / Linuxのシェル例。
- リポジトリルートで実行する。`adb` がPATHになければAndroid StudioのSDK Locationにある `platform-tools/adb` を使う。特定ユーザーの絶対パスを決め打ちしない。

## 1. USBでインストールする

1. 実機の「端末情報」でビルド番号を複数回タップして開発者向けオプションを有効化し、「USBデバッグ」をONにする。メニュー名はメーカーで異なる。
2. データ通信可能なUSBケーブルでPCへ接続。画面ロックを解除し、実機でPCのデバッグ許可を承認する。
3. PCで接続先を確認する。

```sh
adb devices -l
```

`device` 状態の対象実機のシリアルを使用する。`unauthorized` なら端末の確認画面、`offline` や未表示ならケーブル・USB接続を確認する。`emulator-...` は電力測定対象にしない。

```sh
DEVICE_SERIAL='ここを実機のシリアルに置き換える'
./gradlew :androidApp:assembleDebug
adb -s "$DEVICE_SERIAL" install -r androidApp/build/outputs/apk/debug/androidApp-debug.apk
adb -s "$DEVICE_SERIAL" shell am start -n jp.desktime.app/jp.desktime.android.MainActivity
```

`-r` は同じ署名の既存アプリをデータ保持で更新する。ビルド失敗時は古いAPKを新しい成果物としてインストールしない。

時計画面をタップして「設定」を開き、写真・フォルダ選択、秒表示、スライドショーを確認する。アプリを再起動して設定・写真参照が保持されることも確認する。

### PC接続なしでAPKを導入する場合

ビルド済みAPKを端末へ転送し、ファイルアプリから開く。そのファイルアプリに対して「不明なアプリのインストール」を許可して導入する。終了後、不要ならその許可を戻す。配布元とビルドを確認し、初回起動前に転送やクラウド取得を終える。

### 失敗時

- `INSTALL_FAILED_UPDATE_INCOMPATIBLE`：署名が異なる。元と同じ鍵でビルドする方法を優先する。アンインストールで設定・写真権限が失われるため自動で削除しない。
- 容量不足：端末のストレージ画面で空きを確認。個人の写真や他アプリを削除して解決しない。
- SDK / Javaエラー：`./gradlew --version`、SDK Location、`local.properties` の `sdk.dir` を確認する。

ADBの仕様は[Android公式ドキュメント](https://developer.android.com/tools/adb)を参照。

## 2. 署名済みRelease APKを導入する

通常の動作確認にはDebug APKを使う。最適化されたビルドを導入する場合はReleaseを選ぶ。現在の `androidApp/build.gradle.kts` はReleaseの署名を設定していないので、`assembleRelease` の未署名APKをそのまま実機に入れない。

Android Studioの **Build → Generate Signed App Bundle or APK → APK** で `androidApp`、利用する署名鍵、`release` を選び、表示された出力先の署名済みAPKをインストールする。鍵・パスワードをリポジトリに保存しない。既存の署名鍵がある場合はそれを使用し、新しい鍵が必要なら利用者が管理する保存先を決める。

Debugから別署名のReleaseへはデータ保持で上書きできない。署名の問題を解決できない場合はDebugでの導入までとし、Releaseの導入が未完了であることを記録する。配布鍵を作るためにアプリのコード変更を必須にしない。

