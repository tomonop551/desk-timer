# ブランチ戦略

このリポジトリでは `main` を[ルールセット](https://github.com/tomonop551/desk-timer/rules)(Protect main)で保護しており、**直接 push・強制 push・ブランチ削除はすべて拒否される**。変更は必ずブランチ → PR → マージで行う。

## ブランチ名

種別をプレフィックスにする:

- `feature/<作業名>` — 新機能・改善
- `bug/<作業名>` — バグ修正
- `chore/<作業名>` — ドキュメント、CI、依存更新など

## 作業フロー

1. **main を最新にしてから worktree を作成する**:
   ```sh
   git checkout main
   git pull --ff-only
   git worktree add ../desk-timer-<作業名> -b feature/<作業名> main
   ```
2. 変更後、検証を実行する(フォーマットされたスタイルからの逸脱がないかも確認):
   ```sh
   ./gradlew :shared:jvmTest :androidApp:assembleDebug :androidApp:lintDebug ktlintCheck
   ```
3. コミットを push し、**PR は `gh` コマンドで作成する** (curl による GitHub API 直接呼び出しはしない):
   ```sh
   gh pr create --title "..." --body "..."
   ```
   本文には変更内容と検証結果を書く。GitHub 操作全般は `gh` コマンドを使用すること。
4. CI (`Kotlin` と `verify`) がすべて green になってからマージする。
5. **PR がマージされたら worktree を削除する**:
   ```sh
   git worktree remove ../desk-timer-<作業名>
   git branch -d <ブランチ名>
   ```

## 保護の詳細

| 操作 | 可否 |
| --- | --- |
| main への直接 push | ❌ (保護により拒否) |
| main への強制 push / ブランチ削除 | ❌ (保護により拒否) |
| PR の作成・マージ | ✅ (CI green が条件) |
| タグ (`v*`) の push | ✅ (リリースワークフローが起動する) |

## リリース

`v*` 形式のタグを push すると release ワークフローが走り、署名済み APK が GitHub Release に添付される。

```sh
git tag v1.0.1 && git push origin v1.0.1
```

バージョンはタグから算出される(`v1.2.3` → versionName `1.2.3` / versionCode `10203`)。
