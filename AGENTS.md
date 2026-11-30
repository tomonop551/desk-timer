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
.agents/         エージェント用スキル (desktime-device-install / desktime-device-battery / desktime-play-release)
gradle/ gradlew  Gradle ラッパーと設定
```

UI と OS ライフサイクルはネイティブ API を使用し、共通ルールは `shared/` の Kotlin に置きます。

## ドキュメント

- [README.md](README.md) — 概要、できること、起動方法、省電力設計
- [docs/branch-strategy.md](docs/branch-strategy.md) — ブランチ戦略(直 push 禁止、worktree → PR → マージの流れ)
- [docs/verification.md](docs/verification.md) — 自動検証コマンド、実機の受け入れ確認、検証実施結果

## GitHub Actions

- ワークフローを新規作成・変更するときは、各action (`uses:`) の**最新バージョンを確かめてから書く**こと。`gh release view -R <org/repo> --json tagName --jq .tagName` で確認できる。
- バージョン決定後は `gh actions-lock` を実行し、`.github/workflows/actions.lock` を生成してコミットする (`uses:` を変えたら毎回再生成)。拡張が無ければ `gh extension install github/gh-actions-lock` を実行する。
- ロックファイルの検証 (`gh actions-lock --verify`) はCIの `verify-lockfile` ジョブが行う。

## 開発時の手順

ブランチ名のルールと詳細なフローは [docs/branch-strategy.md](docs/branch-strategy.md) を参照。`main` は保護されており直 push はできないため、変更は必ずブランチ → PR → マージで行う。

1. **必ず main ブランチから worktree を作成して作業する** (ブランチ名は `feature/`・`bug/`・`chore/` のいずれかのプレフィックスを付ける):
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
4. **PR がマージされたら worktree を削除する**:
   ```sh
   git worktree remove ../desk-timer-<作業名>
   git branch -d <ブランチ名>
   ```
   (OpenCode のエージェントであれば `worktree_remove` ツールで削除できる)
