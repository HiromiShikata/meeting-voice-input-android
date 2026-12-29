#!/usr/bin/env bash
set -o pipefail
export LC_ALL=C.UTF-8 PYTHONIOENCODING=utf-8
PKG=com.hiromishikata.meetingvoiceinput
FAKE=$PKG.fakemeeting
SERVICE="$PKG/.adapter.accessibility.DictationAccessibilityService"
HERE="$(cd "$(dirname "$0")" && pwd)"
OUT="$PWD/evidence/$1-$2"
mkdir -p "$OUT"
exec > >(python3 -u -c 'import sys
for line in sys.stdin.buffer:
    print(line.decode("utf-8","replace").rstrip("\n").encode("unicode_escape").decode(), flush=True)' | tee "$OUT/log.txt") 2>&1
tap_button() {
  local waited=0
  until frame=$(adb shell dumpsys window windows | tr -d '\r' | python3 "$HERE/../emulator/overlay_frame.py" "$PKG") &&
    read -r X1 Y1 X2 Y2 <<< "$frame" && [ "$X2" -gt "$X1" ] && [ "$Y2" -gt "$Y1" ]; do
    if [ "$waited" -ge 30 ]; then echo "BUTTON NOT SHOWN after ${waited}s"; exit 1; fi
    sleep 1
    waited=$((waited + 1))
  done
  echo "tap button frame=$frame extra_wait_seconds=$waited"
  read -r X1 Y1 X2 Y2 <<< "$frame"
  TAP_X=$(((X1 + X2) / 2))
  TAP_Y=$(((Y1 + Y2) / 2))
  adb shell input tap "$TAP_X" "$TAP_Y"
}
if [ "$2" = stop ]; then APK="$1-stop.apk"; EXPECT=stop; else APK="$1.apk"; EXPECT=sentence; fi
adb wait-for-device
adb install -r "$APK" >/dev/null
adb install -r fake-meeting-debug.apk >/dev/null
adb shell pm grant "$PKG" android.permission.RECORD_AUDIO
adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS
adb shell pm grant "$FAKE" android.permission.RECORD_AUDIO
adb logcat -G 16M
sleep 60
escape() {
  python3 -c 'import sys
for line in sys.stdin.buffer:
    print(line.decode("utf-8","replace").rstrip("\n").encode("unicode_escape").decode())'
}
RAW=$(mktemp)
XML=$(mktemp)
seconds=$(($(stat -c %s "$PWD/speech/speech.pcm") / 32000))
field() {
  adb shell uiautomator dump /sdcard/w.xml >/dev/null 2>&1
  adb pull /sdcard/w.xml "$XML" >/dev/null 2>&1
  python3 "$HERE/field.py" "$XML" "$PWD/speech/$EXPECT.b64"
}
if [ "$2" = stop ]; then runs="stop1 stop2 stop3"; else runs="full1 full2 full3"; fi
for run in $runs; do
  echo "=== apk $1 run $run"
  adb shell settings delete secure enabled_accessibility_services >/dev/null
  adb shell am force-stop "$FAKE"
  adb shell am force-stop "$PKG"
  adb logcat -c
  adb logcat -v time > "$RAW" &
  logger=$!
  adb shell am start -W -n "$FAKE/.FakeMeetingActivity" >/dev/null
  sleep 2
  adb shell settings put secure enabled_accessibility_services "$SERVICE"
  adb shell settings put secure accessibility_enabled 1
  sleep 6
  tap_button
  started=$SECONDS
  if [ "$2" = stop ]; then
    timeout 40 adb shell "logcat -s ProbeMic:I -e 'PROBE audio played' -m 1 >/dev/null; input tap $TAP_X $TAP_Y" || echo "AUDIO END NOT LOGGED"
  else
    until grep -q 'PROBE audio played' "$RAW"; do
      [ $((SECONDS - started)) -ge $((seconds + 15)) ] && { echo "AUDIO END NOT LOGGED"; break; }
      sleep 1
    done
    sleep 5
  fi
  echo "speaking phase seconds=$((SECONDS - started))"
  [ "$2" = stop ] || tap_button
  stopped=$SECONDS
  last=""
  same=0
  while [ $((SECONDS - stopped)) -lt 45 ]; do
    now=$(field)
    if [ "$now" = "$last" ]; then same=$((same + 1)); else same=0; fi
    last="$now"
    if grep -q 'PROBE stop total' "$RAW" && [ "$same" -ge 2 ]; then break; fi
    [ "$same" -ge 5 ] && break
    sleep 2
  done
  echo "after stop seconds=$((SECONDS - stopped)) unchanged_polls=$same stop_total=$(grep -c 'PROBE stop total' "$RAW")"
  sleep 2
  field
  echo "recognition errors=$(grep -c 'Recognition error' "$RAW")"
  echo "discarded_audio_ms=$(sed -n 's/.*PROBE mic skipped from=\([0-9]*\) to=\([0-9]*\).*/\1 \2/p' "$RAW" | awk '{ sum += $2 - $1 } END { print int(sum / 32) }')"
  kill "$logger"
  python3 -I - "$RAW" <<'PY'
import datetime, sys
at = {}
for line in open(sys.argv[1], encoding="utf-8", errors="replace"):
    for key in ("PROBE audio played", "PROBE stop tapped"):
        if key in line:
            at.setdefault(key, datetime.datetime.strptime(line[:18], "%m-%d %H:%M:%S.%f"))
if len(at) == 2:
    delta = at["PROBE stop tapped"] - at["PROBE audio played"]
    print("STOP DELAY ms=%d" % (delta.total_seconds() * 1000))
else:
    print("STOP DELAY unknown", sorted(at))
PY
  escape < "$RAW" > "$OUT/logcat-$run.txt"
done
rm -f "$RAW" "$XML"
exit 0
