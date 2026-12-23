# 検証

## 自動検証

`./gradlew :shared:jvmTest :androidApp:assembleDebug :androidApp:lintDebug ktlintCheck`

共通テストは0時・12時の表記、秒・分境界の待機時間、スライド巡回と保存位置の丸め、位置・秒数の境界、日付・曜日の独立表示を確認します。
`ktlintCheck` はフォーマット(Kotlin公式スタイル+`.editorconfig`の例外)の検査です。修正には `./gradlew ktlintFormat` を使います。
GitHub Actions(`.github/workflows/ci.yml`)がpush・PRごとに次の2ジョブを実行します。

- `kotlin`(ubuntu-latest): 上記の `./gradlew :shared:jvmTest :androidApp:assembleDebug :androidApp:lintDebug ktlintCheck` と同じ検証。
- `ios`(macos-15、timeout 45分): `./gradlew :shared:iosSimulatorArm64Test` と、シミュレータ向けの `iosApp` ビルド(`xcodebuild -project iosApp/DeskTime.xcodeproj -scheme DeskTime -sdk iphonesimulator -configuration Debug CODE_SIGNING_ALLOWED=NO ARCHS=arm64 build`)。`ARCHS=arm64` は Apple Silicon シミュレータ向けのみを対象にし、Gradle に無い `iosX64` を Xcode が要求するのを防ぎます。共通テストを iOS シミュレータ用バイナリで実行し、Xcode の Build Phase で生成した Kotlin フレームワークと SwiftUI アプリのリンクまで確認します。実機向け・署名付きビルド、iOS の UI テスト、`iosArm64Test` は対象外です。

## 実機の受け入れ確認（両OS）

1. 起動すると黒背景の時計が表示される。5秒後に操作ボタンが消え、タップで再表示する。
2. 設定で12時間制・秒・日付・曜日を切り替え、プレビューと本画面が一致する。
3. プレビューの時計を四隅へドラッグする。文字サイズを最大にしても画面内に収まる。縦横回転後も位置が保たれる。
4. 固定写真を選び、再起動後も表示される。選択キャンセルで現在の写真が変わらない。
5. `01.jpg` / `02.png` / `03.jpg` のフォルダを選び、1秒・30秒・3,600秒で順番と繰り返しを確認する。
6. スライドショーの2枚目以降を表示中に画面を回転し、同じ写真から継続することを確認する。Home / 画面ロック / アプリ切替から復帰したとき、およびアプリを終了して再起動したときも、直前の写真から再開する。フォルダを選び直したときと、写真を減らしたときは先頭または範囲内の位置から始まる。
7. 間隔が空・0・3,601の場合は入力エラーになり、設定済みの有効値を壊さない。
8. 空フォルダ・画像以外のファイル・破損画像・削除した画像・失効した権限を確認する。クラッシュせず、選び直せる。
9. Home / 画面ロック / アプリ切替中はタイマーが停止。復帰時に時刻と写真リストを更新する。
10. 明るさを変更し、iOSではバックグラウンドへ移ると元の値に戻る。Androidでは他アプリの明るさを変えない。
11. 100枚以上の高解像度写真で30分以上動かし、メモリが増え続けないことを確認する。
12. Android Studio Profiler / Xcode Instrumentsで秒OFF時の毎分更新、秒ON時の毎秒更新、バックグラウンド無更新を測定する。
13. 実機で数時間使用して温度・電力を測定する。秒OFF、低輝度、写真1枚とスライドショーを比較する。
14. 完全節約モードをONにし、スライドショーが止まり秒表示と明るさ5%が効くことを確認。写真1枚モードは節約中でも壁紙として表示され続けること。OFF にすると元の写真・フォルダ・間隔・明るさ・秒表示がそのまま戻る。ON 時にスライドショー選択・明るさスライダー・秒トグルが無効になり、Androidでは省電力設定画面が、iOSでは設定アプリが開くことを確認する。

## この環境での制約

Xcode本体・iOS SDKがないため、iOSはSwift構文解析とプロジェクト形式検証までです。実機の消費電力・発熱と長時間試験は未実施です。

## 実施結果（2026-09-21）

- Android Debug APK生成：成功。
- 共通JVMテスト：4件成功、失敗0件。
- Android Lint：エラー0件、警告10件（依存関係更新・KTX推奨・SDKの先行互換性など）。Kotlin 2.4の解析に対応するためLint 9.3.1を使用。
- Android API 36 / arm64エミュレータ：起動、時計画面、設定表示、ドラッグ位置保存、フォルダ選択、2枚の写真の1秒間隔での切り替え、固定写真選択、再起動時の写真・位置復元を確認。
- Swift全ソース：`swiftc -frontend -parse` 成功（型検査・リンクを含まない）。
- iOS Info.plist / project.pbxproj：`plutil -lint` 成功。
- 最終APKもビルド成功。最終の文言・読み上げラベル調整後の再インストールはエミュレータ容量不足で未完了（機能検証は直前のビルドで実施）。
- iOS SDKによるビルド、実機の長時間稼働・消費電力測定、すべての異常系・端末サイズでの受け入れ確認は未実施。
