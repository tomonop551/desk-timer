# iPhone / iPad実機へのインストール

## 前提

- iOS / iPadOS 16以上の実機と、対象OSをサポートするXcode本体・iOS SDKを備えたMac。
- JDK 17以上とGradle / Kotlin Native依存関係を取得できる環境。
- Xcodeへ追加したApple Accountと署名に使うTeam。手元の端末への開発用導入はPersonal Teamが利用できる場合があるが、配布や署名の有効期間などの条件はアカウント種別による。

```sh
xcode-select -p
xcodebuild -version
```

`/Library/Developer/CommandLineTools` のみでは実機アプリをビルドできない。Xcode本体とSDKを用意し、Xcodeの設定でCommand Line ToolsをそのXcodeへ向ける。過去にXcodeがなかった環境でも、現在の状態を確認する。

## 1. Xcodeから実機へ導入する

1. `iosApp/DeskTime.xcodeproj` を開く。`DeskTime` ターゲットの **Signing & Capabilities** で **Automatically manage signing** を有効にし、自分のTeamを選ぶ。
2. Bundle Identifierは `jp.desktime.app`。そのTeamで利用できない場合は利用者の一意なIDへ変更し、導入結果にも実値を残す。秘密鍵や証明書をリポジトリへコピーしない。
3. 実機をUSBで接続してロック解除し、「このコンピュータを信頼」を承認する。XcodeのDevices and Simulators / Device Hub等に対象端末が表示されることを確認する。
4. 実機の「設定 → プライバシーとセキュリティ → デベロッパモード」を有効にする。項目がない場合はXcodeとのペアリングを先に行う。端末側で再起動と有効化確認が求められる。
5. Xcodeのschemeを **DeskTime**、実行先を対象の実機にしてRun。初回はKotlinフレームワークをビルドするため時間がかかる。
6. 署名の信頼に関する案内が出た場合は、端末の「VPNとデバイス管理」等で自分の開発者署名を確認して信頼する。
7. 時計・設定・写真ライブラリ・Filesのフォルダ選択を確認する。写真やフォルダの権限画面は実機で操作する。

開発用署名の期限等で後日起動できなくなった場合は、Xcodeで署名状態を確認して再導入する。アプリを削除して解決すると設定や保存写真が失われる。

公式：[実機での実行](https://help.apple.com/xcode/mac/current/en.lproj/dev5a825a1ca.html)、[Developer Mode](https://developer.apple.com/documentation/xcode/enabling-developer-mode-on-a-device)。

### このプロジェクト固有の点

- XcodeのBuild Phaseが `scripts/build-ios-framework.sh` を実行し、`:shared:embedAndSignAppleFrameworkForXcode` でKotlinコードを組み込む。
- JDKが未検出なら `JAVA_HOME` を設定する。スクリプトは所定の場所にAndroid StudioのJDKがある場合はそれを検出する。
- 既存schemeのRunはDebug、ProfileはRelease。Releaseでの導入が指定された場合は **Edit Scheme → Run → Build Configuration = Release** とし、変更内容を記録する。
- 導入後はXcodeの実行を停止し、ホーム画面から単独起動できることを確認する。
- READMEにある `-sdk iphonesimulator CODE_SIGNING_ALLOWED=NO` はSimulator向けで、実機導入のコマンドではない。実機では署名とプロビジョニングが必要。
- IPA配布やTestFlightを準備することは、手元の実機への導入には必須ではない。

