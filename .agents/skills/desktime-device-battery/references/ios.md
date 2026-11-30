# iPhone / iPad実機のバッテリー計測

対象実機にDesk Timeが導入済みであることを確認する。未導入や署名の問題は[実機インストールスキル](../../desktime-device-install/SKILL.md)を参照する。残量の手動測定にはXcodeとの接続は不要。Instrumentsを使う診断では、対応するXcode・SDKとペアリング済み実機を用意する。

iOSはAndroidのような計測スクリプトがなく、端末UIで開始・終了残量を読む手動手順になる。測定区間中にセッションを待たせないため、開始を記録したら終了時刻を外部の時計で管理し、他の作業を先に進める。

本評価はReleaseビルドを使用する。Runの構成を確認し、必要なら **Edit Scheme → Run → Build Configuration = Release**、**Debug executable = OFF** で導入する。現在のschemeのProfileはRelease。構成を記録し、Debugの測定は予備値として区別する。

導入後はXcodeの実行を停止し、USBを抜き、ホーム画面からアプリを起動する。Instrumentsを動かす診断は別セッションで行う。

## 1. 基本の残量測定

[共通計測手順](measurement.md)に従う。残量はステータスバー / コントロールセンター等で同じ方法で読む。測定中はUSB・MagSafeを含め給電しない。

終了時には **設定 → バッテリー** でDesk Timeの項目と測定時間帯を確認し、アプリ別の使用割合・画面上の時間・バックグラウンドの活動など利用可能な項目を記録する。OSによって「すべてのバッテリー使用状況」等から詳細を見る。アプリの割合は集計期間の消費に占める比率であり、満充電からの減少率ではない。

UIの項目と意味は[Appleのバッテリー使用状況の説明](https://support.apple.com/guide/iphone/understand-iphone-battery-usage-health-iphd453d043a/ios)を参照する。

## 2. 任意：Power Profilerで原因を調べる

利用中のXcode・OS・実機でPower Profilerが使えるか確認する。表示されない環境では利用可能なTime ProfilerやEnergy関連の診断を使い、対応していない機能のためだけにOS更新を必須にしない。

1. Xcodeで実機とDeskTimeを選択し、**Product → Profile** を実行する。このschemeではRelease構成になる。
2. InstrumentsでBlankテンプレートから **Power Profiler** を追加し、必要に応じてCPU / Time Profilerを追加する。
3. Aと比較ケースを同じ長さ・操作で短時間ずつ記録し、起動・写真選択等を除いた定常区間を比較する。
4. 端末全体の **System Power Usage** と、アプリのCPU / GPU / Display等の **Power Impact** を別々に見る。表示単位と選択区間を記録する。単なるImpact値を%/hと呼ばない。
5. `.trace` をローカル保存し、記録を停止する。長時間の残量測定はツールを外して別途実施する。

System Power Usageにはシステム全体が含まれる。Xcodeとの接続自体もスリープ等に影響するため、接続中の結果を単独実行時と同一視しない。[AppleのPower Profiler説明](https://developer.apple.com/documentation/xcode/measuring-your-app-s-power-use-with-power-profiler)を参照。

### 対応環境で端末内のPerformance Traceを使う

開発者設定に **Performance Trace** がある場合、Power Profilerを有効にし、対象アプリとしてDesk Timeを選択する。コントロールセンターにPerformance Traceのコントロールを追加し、記録開始・終了を操作する。生成されたtraceをMacへ転送してInstrumentsで開く。測定中にMacへ接続し続ける必要がない。

機能や対象アプリに制限があるので、[Apple WWDCの端末内計測手順](https://developer.apple.com/videos/play/wwdc2025/226/)と実機の設定を確認する。記録負荷はゼロではないため、記録あり・なしを同じ比較系列に混ぜない。

## 3. Desk Timeで注目する挙動

- 秒OFF時に時計更新が分単位、秒ON時に秒単位になること。秒OFFでもOSやInstruments由来のイベントが消えるわけではない。
- 写真の切り替え付近だけで画像の読み込み・縮小処理が発生し、フォルダ内の全写真を同時デコードしていないこと。
- アプリを非アクティブにした後に時計・スライドショーの周期処理が継続しないこと。
- 復帰時に時刻が更新され、アプリ内で設定した明るさが戻ること。非アクティブ時は使用前の明るさに戻ること。

大きなCPU負荷が見つかった場合は該当区間をTime Profilerで調べる。測定だけを依頼されているなら、原因候補と根拠を報告し、未依頼の修正や配布まで進めない。
