---
name: desktime-device-battery
description: インストール済みのDesk Timeについて、Android・iOS実機の常時表示時のバッテリー消費を同一条件で計測・比較する。残量測定、Batterystats、Power Profiler、Instrumentsによる電力・処理負荷の調査を依頼されたときに使う。実機へのインストールはdesktime-device-installを使う。
---

# Desk Time：バッテリー計測

導入済みのアプリの消費量を、再現可能な条件と単位で報告する。手順の説明・編集だけを依頼された場合は長時間測定を開始しない。

## 読むファイル

- 計測前に読む共通手順：[references/measurement.md](references/measurement.md)。比較条件、計算方法、結果テンプレート。
- Androidの計測・診断：[references/android.md](references/android.md)。Batterystats、無線ADB、System Trace、Power Profiler。
- iPhone / iPadの計測・診断：[references/ios.md](references/ios.md)。残量表示、Instruments、端末内Performance Trace。

コマンドはリポジトリルートで実行する。`README.md` と対象OSのビルド設定を確認し、インストール済みビルドと一致するか確かめる。既定のアプリIDは両OSとも `jp.desktime.app`。共通の時計ロジックは `shared/src/commonMain/kotlin/jp/desktime/core/ClockEngine.kt` にある。

## 作業の進め方

1. 対象OS・実機・導入済みビルド・測定目的を確認する。未導入の場合は[実機インストールスキル](../desktime-device-install/SKILL.md)を参照し、依頼された範囲で先に導入する。導入済みなら再インストールを前提にしない。
2. 共通計測手順で、まず時計のみ・秒OFFを基準に測る。比較目的に合わせ、写真・秒・輝度など一度に一条件だけ変える。
3. 端末全体の残量減少を主結果とする。原因調査が必要な場合だけ、短い別セッションでOSの診断ツールを使う。
4. 機種、OS、ビルド、時間、輝度、温度、設定、接続・計測方法、元データと測定の限界を添えて結果を保存する。未実施の測定を実測済みと扱わない。

## 判断上の注意

- エミュレータ・Simulator、USB充電中、デバッガ接続中の結果で実機の通常使用時の持続時間を断定しない。
- DebugとReleaseの結果を同一系列に混ぜない。Debugでの測定は予備値と明記する。
- OSのアプリ別使用割合、端末全体の残量減少、プロファイラのPower Impactは異なる指標。表示単位と集計期間を記録する。
- バッテリー統計のリセットは端末全体の履歴に影響するため、任意の診断手順に限る。通常の残量測定には不要。
- 長時間測定中にADBで連続ポーリングしたり、画面録画・高頻度プロファイルを走らせたりしない。測定器自体の負荷を分離する。
- 実機や診断ツールが不足している場合は不足を明示する。単なる予測を実測値に置き換えない。

公式資料の確認日：2026-09-21。ツールの表示名や対応機種が手順と食い違うときは各参照先の公式資料を再確認する。
