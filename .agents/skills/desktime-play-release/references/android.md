# Android リリースビルドの手順

出典(2026-11-03 時点):
- Android App Bundle: https://developer.android.com/guide/app-bundle
- アップロード鍵と App Signing: https://developer.android.com/studio/publish/app-signing
- bundletool: https://developer.android.com/tools/bundletool

## 1. 署名プロパティの確認

`~/.gradle/gradle.properties`(または同名の環境変数)に以下が揃っていること:

```properties
DESKTIME_UPLOAD_STORE_FILE=/Users/<user>/dev/products/desk-timer-keystore/desktime-upload.jks
DESKTIME_UPLOAD_STORE_PASSWORD=<生成済みの強いパスワード>
DESKTIME_UPLOAD_KEY_ALIAS=desktime-upload
DESKTIME_UPLOAD_KEY_PASSWORD=<ストアと同じ値>
```

`androidApp/build.gradle.kts` の `signingConfigs` がこのプロパティを読む。揃っていない場合は署名なし Release になる(ビルドは失敗しない)。CI 等で署名したい場合は環境変数として注入する。

## 2. アップロード鍵の生成(初回のみ)

鍵はリポジトリ外に置く。例:

```sh
mkdir -p ~/dev/products/desk-timer-keystore && chmod 700 ~/dev/products/desk-timer-keystore
PW=$(openssl rand -base64 24 | tr -d '/+=' | head -c 32)
keytool -genkeypair -v \
  -keystore ~/dev/products/desk-timer-keystore/desktime-upload.jks \
  -alias desktime-upload \
  -keyalg RSA -keysize 2048 -validity 10000 \
  -storepass "$PW" -keypass "$PW" \
  -dname "CN=Desk Time Upload, O=Desk Time"
```

- パスワードは `chmod 600` を付けたリポジトリ外のメモと `~/.gradle/gradle.properties` の両方が参照できる形で保管し、git には絶対に入れない。
- 有効期限は 10000 日(約27年)に設定済み。期限切れ前に鍵の更新(新鍵生成・登録)を検討する。

## 3. ビルド

リポジトリルートで:

```sh
./gradlew :androidApp:bundleRelease
```

成果物: `androidApp/build/outputs/bundle/release/androidApp-release.aab`
ログに `Task :androidApp:signReleaseBundle` が含まれることを確認(署名付きの証拠)。

APK も必要な場合は `./gradlew :androidApp:assembleRelease`(`androidApp/build/outputs/apk/release/`)。

## 4. 署名の検証

```sh
JAVA_TOOL_OPTIONS="-Duser.language=en -Duser.country=US" \
  keytool -printcert -jarfile androidApp/build/outputs/bundle/release/androidApp-release.aab
```

- `JAVA_TOOL_OPTIONS` は keytool/jarsigner の証明書表示が日本語ロケールで `IllegalFormatConversionException: d != java.lang.String` になる JDK(24 で再現)への回避策。
- Owner が `CN=Desk Time Upload, O=Desk Time` で、SHA256 指紋が鍵のものと一致すれば OK。
- bundletool で端末側の検証をする場合は `bundletool build-apks --connected-device` を使う(bundletool は別途インストール)。

## 5. 既知の警告(2026-11-03 時点、公開の阻害にはならない)

- R8 の `kotlin metadata parse error` 警告(Kotlin が R8 より新しい場合に出る)。R8 AGP の更新で消える想定。
- `SDK XML version 4` 警告(コマンドラインツールと SDK のmix)。無視可能。
- Gradle 8.14.3 非推奨警告(Kotlin 2.5.0 から 8.14.4 以上が必要)。Renovate の更新待ち。

## 6. Play Console での初回登録(対象外だが要点のみ)

- リリース形式は `Android App Bundle`(AAB 必須)。
- App Signing で Google が配信用鍵を管理。アップロード鍵は初回アップロード時に紐付く。
- アイコン 512x512 PNG、ターゲット API レベルは Console が年次で要求(Policy)。アップロード前に更新要件を確認する。
