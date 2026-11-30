---
name: desktime-device-battery
description: 導入済みDesk Timeの実機バッテリー消費を計測し、解析と改善策のIssue作成までを行う。Androidの計測はscripts/battery-measure.shをバックグラウンドで実行するため、待ち時間にセッションを占有しない。iOSは手動手順。改善の実装はこのスキルの対象外。実機へのインストールはdesktime-device-installを使う。
---

# Desk Time：バッテリー計測

導入済みのアプリの消費量を、再現可能な条件と単位で測定し、結果と改善策をIssueにまとめる。手順の説明・編集だけを依頼された場合は長時間測定を開始しない。

## 読むファイル

- 計測前に読む共通手順：[references/measurement.md](references/measurement.md)。比較条件、計算方法、結果テンプレート。
- Androidの計測・診断：[references/android.md](references/android.md)。計測スクリプト、無線ADB、System Trace、Power Profiler。
- iPhone / iPadの計測・診断：[references/ios.md](references/ios.md)。残量表示、Instruments、端末内Performance Trace。

コマンドはリポジトリルートで実行する。`README.md` と対象OSのビルド設定を確認し、インストール済みビルドと一致するか確かめる。既定のアプリIDは両OSとも `jp.desktime.app`。共通の時計ロジックは `shared/src/commonMain/kotlin/jp/desktime/core/ClockEngine.kt` にある。

## 作業の進め方

1. 対象OS・実機・導入済みビルド・測定目的を確認する。未導入の場合は[実機インストールスキル](../desktime-device-install/SKILL.md)を参照し、依頼された範囲で先に導入する。導入済みなら再インストールを前提にしない。
2. 条件を揃える。輝度35%固定、ケースA〜Fの選択、画像セットなど、端末側の設定は測定開始前にすべて済ませる(詳細は measurement.md)。
3. **Androidはスクリプトで計測し、バックグラウンドで実行する**。セッションを待たせない:
   ```sh
   scripts/battery-measure.sh --case A --duration 7200 --note run1
   ```
   - シェルツールのbackground実行で起動し、完了を待つ会話をしない。完了通知が来たら次へ進む。
   - USB給電を避けたい場合は、先に無線ADBを接続しておき、そのシリアルを `--serial` で渡す。
   - 複数ケース・複数試行も同じ方法で順番に起動する。1端末につき1計測。
   - 計測区間中にadbでポーリングしたり、画面を操作したりしない。
   - iOSはスクリプト対象外。references/ios.md の手順で開始・終了の残量と時刻だけを記録し、区間中は待たない。
4. 完了後、`build/battery/android-<ケース>-<時刻>/` の `result.md` / `results.csv` / `meta.txt` と生スナップショットを読む。計算・スナップショット取得はスクリプトが済ませている。
5. 解析して、**原因(推定)と改善策を含む測定レポートをIssueとして作成する**:
   - タイトル例:「バッテリー計測:ケースA/Dの結果と改善案」
   - 本文はmeasurement.mdの結果テンプレートに沿い、機種・OS・ビルド・条件・元データの場所・測定の限界を必ず添える。
   - **原因(推定)を調べて書く**。消費が大きい・比較で差が出たときは、次の2段階で切り分ける:
     - まずスクリプトが保存したbatterystatsの生データ(`start-*` / `end-*)を読む。Wakeup count、Foreground/Background time、CPU timeなどの差分から、毎秒の更新・画像デコード・バックグラウンド処理のどれが疑われるかを絞る。
     - それでも特定できない場合だけ、短い別セッションでSystem Trace / Power Profiler(Android)やInstruments(iOS)を使い、どの処理がボトルネックかを確認する(references/android.md・ios.mdの診断手順)。
     - 原因は「推定」と根拠(測定値・トレース所見)をセットで記載し、証明できていないことは断定しない。
   - 改善案は原因と対応する形で列挙する(原因1に対する案1、という構造)。測定値・トレースが根拠しない改善案は書かない。根拠が弱い場合は「確認が必要な追加計測」として分ける。
   - 改善の**実装はこのスキルの対象外**。Issue上で別スキル・別タスクとして管理する。
6. 依頼された場合だけ、機種・条件・結果を `docs/measurements/` にPRで保存する。bugreportやtraceの生データはGitに置かない。

## 判断上の注意

- エミュレータ・Simulator、USB充電中、デバッガ接続中の結果で実機の通常使用時の持続時間を断定しない。スクリプトに `--allow-charging` を付けて測った結果は比較対象にしない。
- DebugとReleaseの結果を同一系列に混ぜない。Debugでの測定は予備値と明記する。
- OSのアプリ別使用割合、端末全体の残量減少、プロファイラのPower Impactは異なる指標。表示単位と集計期間を記録する。
- バッテリー統計のリセットは端末全体の履歴に影響するため、任意の診断手順に限る。通常の残量測定には不要(スクリプトでは行わない)。
- 長時間測定中にADBで連続ポーリングしたり、画面録画・高頻度プロファイルを走らせたりしない。測定器自体の負荷を分離する。
- 実機や診断ツールが不足している場合は不足を明示する。単なる予測を実測値に置き換えない。未実施の測定を実測済みと扱わない。

公式資料の確認日：2026-09-21。ツールの表示名や対応機種が手順と食い違うときは各参照先の公式資料を再確認する。
