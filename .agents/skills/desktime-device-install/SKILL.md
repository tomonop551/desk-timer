---
name: desktime-device-install
description: Desk TimeをAndroid・iOSの実機へインストールし、起動と主要機能を確認する。APK導入、ADB接続、Xcodeの実機実行、署名やインストール失敗の対処を依頼されたときに使う。バッテリー消費の計測はdesktime-device-batteryを使う。
---

# Desk Time：実機インストール

対象実機へ指定されたビルドを導入し、単独起動できる状態まで確認する。手順の説明・編集だけを依頼された場合はインストールを開始しない。バッテリーの長時間計測はこのスキルの作業に含めない。

## OS別の手順

- Android：[references/android.md](references/android.md)。USB・APKでの導入、署名済みRelease、失敗時の対処。
- iPhone / iPad：[references/ios.md](references/ios.md)。Xcode、Developer Mode、署名、実機実行。

コマンドはリポジトリルートから実行する。`README.md`、`androidApp/build.gradle.kts`、`iosApp/DeskTime.xcodeproj` を確認し、識別子・ビルド設定が変わっていれば手順を合わせる。

| 項目 | 現在の値 |
| --- | --- |
| Android applicationId | `jp.desktime.app` |
| Android起動Activity | `jp.desktime.android.MainActivity` |
| Android Debug APK | `androidApp/build/outputs/apk/debug/androidApp-debug.apk` |
| iOS project / scheme | `iosApp/DeskTime.xcodeproj` / `DeskTime` |
| iOS Bundle ID | `jp.desktime.app`（署名の都合で変更した場合は実値を記録） |

## 作業の進め方

1. 対象OS・実機・導入するビルド・既存アプリの有無を確認する。複数端末があれば対象を確定し、ADBでは常に `-s` で指定する。
2. SDK・Xcode・署名等の前提を確認する。過去の環境制約が今も続いているとは決めつけない。
3. 必要なビルドとインストールを行い、ビルドの失敗時は古い成果物を新しい成果物として使わない。
4. 時計・設定・写真・スライドショーを確認し、アプリを再起動して設定と写真参照が保持されることを確認する。
5. 対象端末、OS、導入ビルド、署名・Bundle ID変更の有無、確認結果、残る問題を報告する。

## 判断上の注意

- 現状AndroidのRelease署名は未設定。未署名APKをそのまま実機へ入れない。
- 署名不一致や容量不足をアンインストール・端末初期化で自動解決しない。アプリ削除は設定や写真の参照権限を失う。必要な場合は対象と影響を示し、既存の承認範囲を確認する。
- iOSのSimulator向け未署名ビルドを実機へ入れることはできない。実機の署名・プロビジョニングを用意する。
- 消費量の測定も依頼されている場合は、導入後に[バッテリー計測スキル](../desktime-device-battery/SKILL.md)へ進む。導入だけの依頼から長時間計測へ範囲を広げない。

公式資料の確認日：2026-09-21。環境と手順が食い違う場合は各参照先の公式資料を再確認する。
