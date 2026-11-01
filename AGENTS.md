# AGENTS.md

Desk Time — 卓上に置いて使う、Android / iOS 向けの小さな時計アプリ。
Kotlin Multiplatform の共通モジュールと、Android の Jetpack Compose、iOS の SwiftUI で構成しています。
プロジェクトの概要・機能・起動方法の詳細は [README.md](README.md) を参照してください。

## ディレクトリ構成

```text
shared/          Kotlin Multiplatform 共通モジュール。時刻・日付整形、更新周期、位置・間隔の制約、スライドの巡回ロジック
androidApp/      Android アプリ。Jetpack Compose の画面、永続化、OSファイル選択、縮小画像デコード
iosApp/          iOS アプリ。SwiftUI の画面、DeskTime.xcodeproj、永続化、写真・フォルダ選択、縮小画像デコード
scripts/         Xcode 用の Kotlin framework ビルドスクリプト (build-ios-framework.sh)
docs/            手動検証手順・検証結果、スクリーンショット
.agents/         エージェント用スキル (desktime-device-install / desktime-device-battery)
gradle/ gradlew  Gradle ラッパーと設定
```

UI と OS ライフサイクルはネイティブ API を使用し、共通ルールは `shared/` の Kotlin に置きます。

## ドキュメント

- [README.md](README.md) — 概要、できること、起動方法、省電力設計
- [docs/verification.md](docs/verification.md) — 自動検証コマンド、実機の受け入れ確認、検証実施結果

## 開発時の手順

1. **必ず main ブランチから worktree を作成して作業する**:
   ```sh
   git worktree add ../desk-timer-<作業名> -b <ブランチ名> main
   ```
2. 変更後、検証を実行する (フォーマットされたスタイルからの逸脱がないかも確認):
   ```sh
   ./gradlew :shared:jvmTest :androidApp:assembleDebug :androidApp:lintDebug ktlintCheck
   ```
3. **PR は `gh` コマンドで作成する** (curl による GitHub API 直接呼び出しはしない):
   ```sh
   gh pr create --title "..." --body "..."
   ```
   (GitHub 操作全般は `gh` コマンドを使用すること)
