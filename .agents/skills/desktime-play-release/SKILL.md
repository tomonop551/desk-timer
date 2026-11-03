---
name: desktime-play-release
description: Desk TimeをGoogle Playストアへ公開するためのリリースビルド(AAB)を作成する。bundleRelease、アップロード鍵での署名、署名済み成果物の検証、リリース時のversionCode・versionName更新、Play Consoleにアップロード可能な成果物の作成を依頼されたときに使う。実機への導入はdesktime-device-install、バッテリー計測はdesktime-device-batteryを使う。
---

# Desk Time:Play Store リリースビルド

Google Play Console にアップロードできる署名済み AAB を作り、品質確認まで行う。手順の説明や鍵管理の相談だけを依頼された場合はビルドを開始しない。実機への導入は含めない(導入は[実機インストールスキル](../desktime-device-install/SKILL.md))。

## 事前情報

| 項目 | 現在の値 |
| --- | --- |
| Android applicationId | `jp.desktime.app` |
| versionCode / versionName | `androidApp/build.gradle.kts` の実値を確認する |
| リリース成果物 | `androidApp/build/outputs/bundle/release/androidApp-release.aab` |
| アップロード鍵 | `~/dev/products/desk-timer-keystore/desktime-upload.jks`(リポジトリ外・git に入れない) |
| 鍵の別名 | `desktime-upload` |
| 署名プロパティ | `~/.gradle/gradle.properties` の `DESKTIME_UPLOAD_*`、または同名の環境変数 |
| レイアウトの参照先 | 全コマンドの詳細は [references/android.md](references/android.md) |

プロパティの内容や鍵の保存先が変わっていれば、この表、`androidApp/build.gradle.kts` のコメント、`~/.gradle/gradle.properties` を一致させ、その変化をユーザーに伝える。

## 作業の進め方

1. 依頼内容を確定する。バージョン更新が必要か(versionCode は既に配信・アップロードされた値より大きくする)、成果物の保存先や品質検証の範囲を先に確認する。
2. 署名の前提を確認する。鍵ファイルが存在し、`~/.gradle/gradle.properties`(または環境変数)に `DESKTIME_UPLOAD_STORE_FILE` / `DESKTIME_UPLOAD_STORE_PASSWORD` / `DESKTIME_UPLOAD_KEY_ALIAS` / `DESKTIME_UPLOAD_KEY_PASSWORD` が揃っていること。鍵の内容自体を確認する必要はない。
3. `./gradlew :androidApp:bundleRelease` を実行する。`signReleaseBundle` が実行されていることを確認する。
4. 成果物を検証する。`keytool -printcert -jarfile <aab>` で署名者がアップロード鍵と一致することを確認する。詳細は [references/android.md](references/android.md)(JDK の日本語ロケール回避の指定を含む)。
5. 必要に応じ品質を確認する(既存の手順・検証コマンド、端末での受け入れ確認)。プロジェクトの検証ドキュメントにその時点の注意も併記する。
6. 成果物のパス・サイズ、署名(SHA256 省略値は可)、versionCode・versionName、検証結果、残る問題を報告する。成果物を指定があれば指定先にコピーする。

## 判断上の注意

- keystore とパスワードをリポジトリに置かない。鍵の移動・削除・変更はユーザーと確認してから行う。git への誤追加が見つかったらコミット前に止める。
- 鍵が紛失した場合でも配信自体は止まらない。Google Play App Signing により署名維持は可能で、Google に依頼して新しいアップロード鍵を登録し直す。鍵のバックアップの有無はユーザーに確認する。
- versionCode は既に配信・アップロードした値より大きくする必要がある。Increments等の書式や日付式にせず、build.gradle.kts の1行更新で確実に大きくなる形を維持する。
- 署名が検証できない成果物を完成品として扱わない。古い成果物を新しいものとして使わない。
- Play Console 側の操作(初回セットアップ、申請、審査、アプリ内の各種入力)はリリースビルドの範囲外。必要なら公式マニュアルの手順を案内するだけにする。
- iOS のリリースビルドは本スキルの対象外。App Store Connect への配信が必要な場合はその場で公式手順を確認する。

公式資料の確認日:2026-11-03。Google Play の配信要件は更新される。AAB 必須やターゲット API レベル等の最新要件が変わっていれば [references/android.md](references/android.md) の出典を再確認する。
