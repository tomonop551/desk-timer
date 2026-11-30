#!/bin/sh
# Desk Time 実機バッテリー計測スクリプト (Android)。
#
# 使い方:
#   scripts/battery-measure.sh --case A --duration 7200 [options]
#
# 開始・終了時刻に dumpsys battery / batterystats のスナップショットを取得し、
# 区間の残量減少 (pp/h) を計算してレポートを書き出す。測定区間では端末に
# コマンドを送らない (待機のみ) ので、バックグラウンドで実行してよい。
#
# 出力: build/battery/android-<case>-<時刻>/ に生データと result.md / results.csv。
#
# 計測条件 (輝度・ケース設定・画像セット等) はスクリプトではなく端末操作で
# 事前に揃えておくこと。手順は .agents/skills/desktime-device-battery/references/measurement.md。

set -eu

APP_ID="jp.desktime.app"
MAIN_ACTIVITY="jp.desktime.app/jp.desktime.android.MainActivity"
CASE=""
DURATION=7200
SERIAL=""
SETTLE=300
NO_LAUNCH=0
ALLOW_CHARGING=0
NOTE=""

usage() {
  cat <<USG
使い方: battery-measure.sh --case CASE --duration SECONDS [options]

  --case NAME        ケース名 (A-F など。出力ディレクトリ名に使う)
  --duration SEC     測定区間の秒数 (既定: 7200 = 2時間)
  --serial SERIAL    対象デバイス。省略時は接続中の実機を1台自動選択
  --settle SEC       計測開始前の待ち秒数。既定 300 (アプリを5分落ち着かせる)
  --no-launch        アプリを起動しない (すでに前面に表示されている場合)
  --allow-charging   充電中でも測定を止めない (結果に注記が付く)
  --note TEXT        メモ (試行番号など) を results.csv に記録
  -h, --help
USG
}

while [ $# -gt 0 ]; do
  case "$1" in
    --case) CASE="$2"; shift 2 ;;
    --duration) DURATION="$2"; shift 2 ;;
    --serial) SERIAL="$2"; shift 2 ;;
    --settle) SETTLE="$2"; shift 2 ;;
    --no-launch) NO_LAUNCH=1; shift ;;
    --allow-charging) ALLOW_CHARGING=1; shift ;;
    --note) NOTE="$2"; shift 2 ;;
    -h|--help) usage; exit 0 ;;
    *) echo "不明な引数: $1" >&2; usage >&2; exit 2 ;;
  esac
done

if [ -z "$CASE" ]; then
  echo "--case は必須です" >&2
  usage >&2
  exit 2
fi

command -v adb >/dev/null 2>&1 || { echo "adb が見つかりません。SDK Platform-Tools にPATHを通してください" >&2; exit 1; }

# デバイス選択: --serial がなければ実機 (エミュレータ以外) を1台選ぶ
if [ -z "$SERIAL" ]; then
  SERIAL="$(adb devices | awk 'NR>1 && $2=="device" && $1 !~ /emulator| simulator/ {print $1; exit}')"
  [ -n "$SERIAL" ] || { echo "接続中の実機がありません (adb devices を確認)" >&2; exit 1; }
fi
ADB="adb -s $SERIAL"

"$ADB" get-state >/dev/null 2>&1 || { echo "デバイス $SERIAL が利用できません" >&2; exit 1; }

MEASURE_DIR="build/battery/android-${CASE}-$(date -u '+%Y%m%d-%H%M%S')"
mkdir -p "$MEASURE_DIR"

log() {
  echo "[battery-measure $(date -u '+%H:%M:%S')] $*" | tee -a "$MEASURE_DIR/run.log"
}

snapshot() {
  local prefix="$1"
  date -u '+%Y-%m-%dT%H:%M:%SZ' > "$MEASURE_DIR/$prefix-time.txt"
  "$ADB" shell dumpsys battery > "$MEASURE_DIR/$prefix-battery.txt"
  "$ADB" shell dumpsys batterystats "$APP_ID" > "$MEASURE_DIR/$prefix-batterystats.txt" 2>&1
}

# dumpsys battery から level / scale / charging state / temperature を抜く
battery_field() {
  # $1: フィールド名, $2: dumpsys battery の出力ファイル
  sed -n "s/^  $1: //p" "$2" | tail -n 1 | tr -d '\r'
}

charged_state() {
  # USB / AC / Wireless のいずれかで給電中ならその名前を返す
  for field in "AC powered" "USB powered" "Wireless powered"; do
    if [ "$(sed -n "s/^  $field: //p" "$1" | tail -n 1 | tr -d '\r')" = "true" ]; then
      echo "$field"
      return 0
    fi
  done
  return 1
}

# メタデータ記録
{
  echo "case: $CASE"
  echo "duration_seconds: $DURATION"
  echo "settle_seconds: $SETTLE"
  echo "note: $NOTE"
  echo "device_serial: $SERIAL"
  echo "device_model: $("$ADB" shell getprop ro.product.model | tr -d '\r')"
  echo "android_release: $("$ADB" shell getprop ro.build.version.release | tr -d '\r')"
  echo "sdk_int: $("$ADB" shell getprop ro.build.version.sdk | tr -d '\r')"
  echo "app_version: $("$ADB" shell dumpsys package "$APP_ID" | grep -m1 versionName | tr -d '\r' || echo unknown)"
  echo "debug_or_release: $("$ADB" shell dumpsys package "$APP_ID" | grep -m1 'flags=\[' | tr -d '\r' || echo unknown)"
} > "$MEASURE_DIR/meta.txt"

snapshot start

CHARGING="$(charged_state "$MEASURE_DIR/start-battery.txt")" || CHARGING=""
if [ -n "$CHARGING" ]; then
  if [ "$ALLOW_CHARGING" -eq 0 ]; then
    log "ERROR: 給電中 ($CHARGING) です。充電器・USBを外してから再実行してください"
    exit 1
  fi
  log "WARNING: 給電中 ($CHARGING) に測定します (--allow-charging)。結果は比較に使いません"
fi

log "デバイス $SERIAL でケース $CASE / ${DURATION}秒 の測定を開始します"

if [ "$NO_LAUNCH" -eq 0 ]; then
  "$ADB" shell am force-stop "$APP_ID"
  "$ADB" shell am start -n "$MAIN_ACTIVITY" >/dev/null
  log "アプリを起動しました。${SETTLE}秒落ち着かせます"
  sleep "$SETTLE"
  # 落ち着かせた時点を測定開始とする (終了側はsnapshotで撮る)
  snapshot start
fi

log "測定区間 (${DURATION}秒)。区間中は端末に触れません"

# 測定区間は待つだけ。ポーリングや画面操作はしない
sleep "$DURATION"

snapshot end
log "測定終了。スナップショット取得済み"

# 計算: level/scale から残量% を出し、pp/h を求める
START_LEVEL="$(battery_field level "$MEASURE_DIR/start-battery.txt")"
END_LEVEL="$(battery_field level "$MEASURE_DIR/end-battery.txt")"
SCALE="$(battery_field scale "$MEASURE_DIR/end-battery.txt")"
[ -n "$SCALE" ] && [ "$SCALE" != "0" ] || SCALE=100

START_PCT="$START_LEVEL"
END_PCT="$END_LEVEL"
if [ "$SCALE" != "100" ]; then
  START_PCT="$(awk -v l="$START_LEVEL" -v s="$SCALE" 'BEGIN {printf "%.1f", l * 100 / s}')"
  END_PCT="$(awk -v l="$END_LEVEL" -v s="$SCALE" 'BEGIN {printf "%.1f", l * 100 / s}')"
fi

START_EPOCH="$(date -u -j -f '%Y-%m-%dT%H:%M:%SZ' "$(cat "$MEASURE_DIR/start-time.txt")" '+%s' 2>/dev/null \
  || date -u -d "$(cat "$MEASURE_DIR/start-time.txt")" '+%s' 2>/dev/null || echo "")"
END_EPOCH="$(date -u -j -f '%Y-%m-%dT%H:%M:%SZ' "$(cat "$MEASURE_DIR/end-time.txt")" '+%s' 2>/dev/null \
  || date -u -d "$(cat "$MEASURE_DIR/end-time.txt")" '+%s' 2>/dev/null || echo "")"

if [ -n "$START_EPOCH" ] && [ -n "$END_EPOCH" ]; then
  ELAPSED=$((END_EPOCH - START_EPOCH))
  HOURS="$(awk -v s="$ELAPSED" 'BEGIN {printf "%.3f", s / 3600}')"
  PP="$(awk -v a="$START_PCT" -v b="$END_PCT" 'BEGIN {printf "%.0f", a - b}')"
  PPH="$(awk -v a="$START_PCT" -v b="$END_PCT" -v h="$HOURS" 'BEGIN {if (h > 0) printf "%.2f", (a - b) / h; else print "n/a"}')"
else
  ELAPSED="unknown"
  HOURS="n/a"
  PP="n/a"
  PPH="n/a"
fi

# 終了残量の異常 (充電された、データが取れない) を検出
END_CHARGING="$(charged_state "$MEASURE_DIR/end-battery.txt")" || END_CHARGING=""

{
  echo "# battery-measure 結果"
  echo ""
  echo "- ケース名: $CASE"
  echo "- 経過時間: ${ELAPSED}s ($HOURS h)"
  echo "- 開始残量: ${START_PCT}% / 終了残量: ${END_PCT}% (scale=$SCALE)"
  echo "- 減少量: ${PP}pp"
  echo "- 減少率: ${PPH}pp/h"
  echo "- 測定区間の給電: ${END_CHARGING:-なし}"
  echo "- メモ: ${NOTE:-なし}"
  echo ""
  echo "level/scale は端末の残量表示で、1% 刻みの場合は丸め誤差がある。"
  echo "詳細な条件は meta.txt と references/measurement.md のテンプレートを参照。"
} > "$MEASURE_DIR/result.md"

# 累積用CSV (ヘッダは初回のみ)
CSV="$MEASURE_DIR/results.csv"
[ -f "$CSV" ] || echo "case,duration_s,start_pct,end_pct,pp,pp_per_h,charging_end,note" > "$CSV"
echo "$CASE,$DURATION,$START_PCT,$END_PCT,$PP,$PPH,${END_CHARGING:-no},$NOTE" >> "$CSV"

cat "$MEASURE_DIR/result.md"
log "レポート: $MEASURE_DIR/result.md"
