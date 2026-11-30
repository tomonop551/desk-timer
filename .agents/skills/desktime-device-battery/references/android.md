# Android実機のバッテリー計測

対象実機にDesk Timeが導入済みであることを確認する。未導入の場合の手順は[実機インストールスキル](../../desktime-device-install/SKILL.md)を参照する。コマンドはリポジトリルートで実行し、SDK Platform-Toolsの `adb` を使用する。

Debugは予備測定、本評価は署名済みReleaseを使う。同一ビルドの結果だけを比較し、測定のためだけに既存アプリを削除して署名を切り替えない。

## 1. 基本の残量測定

通常の残量測定は [scripts/battery-measure.sh](../../../scripts/battery-measure.sh) を使う。開始・終了のスナップショット取得、app起動、残量減少(pp/h)の計算、結果の書き出しを自動で行い、測定区間中は端末に触れない。

```sh
# 条件を揃えてから実行。長時間になるのでbackground実行にする
scripts/battery-measure.sh --case A --duration 7200 --note run1
```

- 出力は `build/battery/android-<ケース>-<時刻>/` に集まる。`result.md` が結果、`results.csv` が累積行、`meta.txt` が機種・OS・ビルド、`start-*/end-*` が生スナップショット。
- USB給電を避けたい場合は、あらかじめ無線ADBを接続し、そのシリアルを `--serial` で渡す。無線接続の負荷が加わるため、手動測定とは別系列として記録する。
- スクリプトは充電中に検知したら失敗する。 `--allow-charging` で強制続行した結果は比較に使わない。
- 測定後の「設定 → バッテリー → バッテリー使用量」等でのDesk Time確認は手動のまま。前面・バックグラウンド時間、アプリの使用割合、対象期間を記録する。メーカーによって集計方法や項目が異なり、短い測定はすぐに反映されないこともある。画面分の消費が別項目に計上される場合もあり、アプリの行だけを利用中の全消費と扱わない。

### スクリプトを使わない手動測定(フォールバック)

[共通計測手順](measurement.md)に従い、USBを外してアプリを単独起動する。開始・終了残量はステータスバーや端末のバッテリー画面で読む。全画面表示なので必要なら一時的に通知領域を表示し、同じ操作で両端を読む。

## 2. スナップショット取得の内訳(スクリプトと同一の手順)

スクリプトが行っている内容。手動測定やスクリプト修正時の参照用。測定区間ではコマンドを繰り返さず、端点だけを取得する。

Android 11以上の無線デバッグを使えばUSB給電を避けられる。ただしWi-Fi・デバッグ接続の負荷が加わるため、手動測定とは別系列として記録する。

1. PCと端末を同じWi-Fiへ接続し、開発者向けオプションから無線デバッグをONにする。
2. 「ペア設定コードによるペア設定」のIP・ポートを使う。端末に出た値を以下へ置き換える。

```sh
adb pair DEVICE_IP:PAIRING_PORT
adb connect DEVICE_IP:CONNECTION_PORT
adb devices -l
```

ペアリング用ポートと接続用ポートは異なる場合がある。コードは対話入力し、ログに保存しない。無線側のシリアルを設定し直し、スクリプトの `--serial` に渡す。手動で端点を取る場合は以下の通り。

```sh
DEVICE_SERIAL='adb devicesに表示された無線接続先'
MEASURE_DIR='build/battery/android-A-run1'
mkdir -p "$MEASURE_DIR"
date -u '+%Y-%m-%dT%H:%M:%SZ' > "$MEASURE_DIR/start-time.txt"
adb -s "$DEVICE_SERIAL" shell dumpsys battery > "$MEASURE_DIR/start-battery.txt"
adb -s "$DEVICE_SERIAL" shell dumpsys batterystats jp.desktime.app > "$MEASURE_DIR/start-batterystats.txt"
```

給電元がすべてOFFで実際に放電していること、`level` と `scale` を確認する。残量%は `100 × level / scale`。`temperature` が取得できる場合は通常0.1℃単位なので、値と単位も残す。

測定区間ではコマンドを繰り返さず、終了時だけ取得する。

```sh
date -u '+%Y-%m-%dT%H:%M:%SZ' > "$MEASURE_DIR/end-time.txt"
adb -s "$DEVICE_SERIAL" shell dumpsys battery > "$MEASURE_DIR/end-battery.txt"
adb -s "$DEVICE_SERIAL" shell dumpsys batterystats jp.desktime.app > "$MEASURE_DIR/end-batterystats.txt"
```

統計出力に過去の使用が含まれる場合、そこに表示された電力推定の総量を試験区間だけの値としない。端点間で統計のリセット・再起動・充電が発生していないか確認する。Batterystatsの推定mAhと、残量から計算したpp/hは別指標として報告する。

USBしか使えない場合は、終了残量を実機で先に記録し、それから再接続して統計を取得する。再接続後の残量を無充電区間の終了値として使わない。

### 任意：Batterystatsの試験区間を分ける

他の履歴を残す必要がなく、端末全体のバッテリー統計リセットが承認されている場合にのみ、事前の統計を保存してから測定前に実行する。

```sh
adb -s "$DEVICE_SERIAL" shell dumpsys batterystats > "$MEASURE_DIR/before-reset-batterystats.txt"
adb -s "$DEVICE_SERIAL" shell dumpsys batterystats --reset
```

**Desk Timeだけでなく端末全体の収集済み履歴を消す操作**。アプリのデータや電池そのものをリセットするものではなく、通常の残量測定には不要。実行時刻と測定開始時刻の差も記録する。

`dumpsys battery unplug` などの擬似的な給電状態変更は実際の充電を止めないため、実消費測定の代わりに使用しない。

Batterystatsの収集方法は[Android公式手順](https://developer.android.com/topic/performance/power/setup-battery-historian)を参照。Battery Historianは現在積極的に保守されていないため、新規測定の前提としてDockerやHistorianの導入を必須にしない。

## 3. 任意：処理負荷を調べる

Android StudioのProfilerから対象端末・プロセスを選択して、**System Trace** を短時間記録する。秒OFFは少なくとも2〜3分、秒ONは30秒程度、スライドショーは2〜3回の切り替えを含める。設定画面ではなく時計画面で測る。

- 秒OFF：時計に由来する仕事が分境界付近に限定されるか。
- 秒ON：毎秒更新が続くが、常時CPUを占有していないか。
- 写真：読み込み・デコードが初回や切り替え付近に集中し、メインスレッドを詰まらせないか。
- メモリ：何周か表示した後も増え続けないか。
- Home / 画面ロック：時計・画像の周期的な処理が停止するか。

Power Railsが利用できる実機なら消費電力との相関を確認する。ODPMは対応機種に制約があり、Pixel 6以降などで利用可能だが、すべてのAndroid端末や電源系統で表示されるわけではない。表示されなければ残量測定とCPUトレースで調べる。

Power Railsの値は端末全体でありアプリ専用ではない。Releaseがプロファイル対象に出ない場合、まず選択可能なDebugで原因調査し、本評価の残量試験と区別する。`profileable` 対応が必要なら別のコード変更として扱う。

対応条件と単位は[Android Power Profiler](https://developer.android.com/studio/profile/power-profiler)を確認する。終了後はトレース記録と無線デバッグを停止する。
