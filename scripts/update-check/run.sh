#!/usr/bin/env bash
# Updates the released v21 app from inside the app, then walks a fresh install of the latest release.
# Env: REPO (owner/name), LATEST_TAG (tag of the latest release).
set -o pipefail
export LC_ALL=C.UTF-8
PKG=com.hiromishikata.meetingvoiceinput
HERE="$(cd "$(dirname "$0")" && pwd)"
OUT="${EVIDENCE_DIR:-$PWD/evidence}"
CUR="$OUT/current.xml"
LOG="$OUT/log.txt"
STEP=0
FAILS=0
TITLE="Meeting Voice Input Settings"
mkdir -p "$OUT"

note() { echo "$*" | tee -a "$LOG"; }
fail() { note "FAIL: $*"; FAILS=$((FAILS + 1)); }
refresh() {
  rm -f "$CUR"
  adb shell uiautomator dump /sdcard/window.xml >/dev/null 2>&1
  adb pull /sdcard/window.xml "$CUR" >/dev/null 2>&1
}
texts() { python3 "$HERE/ui_find.py" "$CUR" --texts 2>/dev/null; }
found() { python3 "$HERE/ui_find.py" "$CUR" "$1" "$2" 2>/dev/null; }
shot() {
  STEP=$((STEP + 1))
  local name
  name=$(printf '%02d-%s' "$STEP" "$1")
  refresh
  adb exec-out screencap -p > "$OUT/$name.png"
  note "SHOT $name | $(texts)"
}
wait_for() { # mode needle seconds
  local end=$((SECONDS + $3))
  while [ "$SECONDS" -lt "$end" ]; do
    refresh
    found "$1" "$2" >/dev/null && return 0
    sleep 2
  done
  return 1
}
tap() { # mode needle [seconds]
  wait_for "$1" "$2" "${3:-20}" || { fail "not found: [$1] $2"; return 1; }
  adb shell input tap $(found "$1" "$2")
  note "TAP $2"
  sleep 2
}
tap_if() { refresh; found "$1" "$2" >/dev/null && tap "$1" "$2"; }
back() { adb shell input keyevent KEYCODE_BACK; sleep 2; }
launch() {
  adb shell am force-stop com.android.settings
  adb shell am force-stop "$PKG"
  adb shell am start -W -n "$PKG/.MainActivity" >>"$LOG" 2>&1
  wait_for text "$TITLE" 30 || fail "app screen did not open"
}
version_code() { adb shell dumpsys package "$PKG" | tr -d '\r' | grep -m1 -oE 'versionCode=[0-9]+'; }
allow_prompts() {
  for _ in 1 2 3; do
    sleep 1
    tap_if text "While using the app" || tap_if text "Allow" || break
  done
}

scenario_update() {
  curl -sfL -o "$OUT/v21.apk" "https://github.com/$REPO/releases/download/v21/meeting-voice-input-21.apk" || { fail "download v21"; return; }
  adb install "$OUT/v21.apk" >>"$LOG" 2>&1 || fail "install v21"
  rm -f "$OUT/v21.apk"
  local before
  before=$(version_code)
  note "before: $before"
  launch
  tap text "Allow microphone, notifications and unknown app installs" && allow_prompts
  if wait_for contains "Allow from this source" 15; then
    shot install-unknown-apps
    tap contains "Allow from this source"
    shot install-unknown-apps-allowed
    back
  else
    fail "Install unknown apps page did not open"
  fi
  launch
  shot v21-permissions
  # Anonymous GitHub API calls from shared runners can be rate limited, so allow retries.
  local ok=1
  for _ in 1 2 3; do
    tap text "Check for updates now"
    wait_for contains "Update check finished" 40
    if found contains "Up to date" >/dev/null || found contains "update notification posted" >/dev/null; then ok=0; break; fi
    sleep 10
  done
  [ "$ok" = 0 ] || fail "update check gave no result"
  local line
  line=$(texts | grep -oE 'Last update check: [^|]*')
  note "LAST UPDATE CHECK: $line"
  shot last-update-check
  if [ "$LATEST_TAG" = v21 ]; then
    found contains "Up to date" >/dev/null || fail "expected up to date"
    note "No release newer than v21: up to date"
    return
  fi
  adb shell cmd statusbar expand-notifications
  wait_for contains "Updates are available" 60 || { fail "no update notification"; shot no-notification; return; }
  shot notification
  tap text "Updates are available"
  wait_for contains "update this app" 30 || fail "no install confirmation"
  shot install-confirmation
  tap text "Update"
  sleep 5
  if wait_for contains "More details" 10; then
    shot play-protect
    tap contains "More details"
    tap contains "Install without scanning"
  else
    note "No Google Play Protect dialog"
  fi
  for _ in $(seq 20); do
    [ "$(version_code)" != "$before" ] && break
    sleep 3
  done
  note "after: $(version_code)"
  [ "$(version_code)" != "$before" ] || fail "versionCode did not change"
  launch
  shot updated-version
}

scenario_fresh() {
  adb uninstall "$PKG" >>"$LOG" 2>&1
  curl -sfL -o "$OUT/latest.apk" "https://github.com/$REPO/releases/latest/download/meeting-voice-input.apk" || { fail "download latest"; return; }
  # Installed through the package installer UI so that the restricted setting applies.
  # Shared storage may refuse writes for a while after boot.
  local pushed=1
  for _ in $(seq 12); do
    adb push "$OUT/latest.apk" /sdcard/Download/meeting-voice-input.apk >>"$LOG" 2>&1 && { pushed=0; break; }
    sleep 5
  done
  [ "$pushed" = 0 ] || { fail "could not copy the latest release to Downloads"; rm -f "$OUT/latest.apk"; return; }
  rm -f "$OUT/latest.apk"
  adb shell am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d file:///sdcard/Download/meeting-voice-input.apk >>"$LOG" 2>&1
  adb shell am start -W -a android.intent.action.VIEW_DOWNLOADS >>"$LOG" 2>&1
  shot downloads
  tap contains "meeting-voice-input.apk"
  if wait_for text "Settings" 15; then
    shot installer-source-blocked
    tap text "Settings"
    tap contains "Allow from this source"
    back
    # The settings page can ignore the first Back, and the installer can close when the permission changes.
    for _ in 1 2 3; do
      wait_for text "Install" 8 && break
      if found contains "Allow from this source" >/dev/null; then
        back
      else
        tap_if contains "meeting-voice-input.apk"
      fi
    done
  fi
  shot installer-confirmation
  tap text "Install" || return
  wait_for text "Open" 60 || fail "installer did not finish"
  shot installed
  tap text "Open"
  wait_for text "$TITLE" 30 || launch
  note "fresh install: $(version_code)"
  shot walk-start
  tap text "Allow microphone, notifications and unknown app installs" && allow_prompts
  if wait_for contains "Allow from this source" 15; then
    tap contains "Allow from this source"
    back
  fi
  launch
  shot walk-after-permissions
  tap text "Open accessibility settings"
  shot walk-accessibility-settings
  tap text "Meeting Voice Input"
  shot walk-service-row
  if found contains "denied access" >/dev/null; then
    tap text "Close"
    launch
    tap text "Open app info"
    shot walk-app-info
    tap desc "More options"
    shot walk-app-info-menu
    tap text "Allow restricted settings"
    shot walk-after-allow-restricted
    back
    launch
    tap text "Open accessibility settings"
    tap text "Meeting Voice Input"
    shot walk-service-page
  else
    fail "restricted setting dialog did not appear"
  fi
  tap contains "Use Meeting Voice Input"
  shot walk-allow-dialog
  tap text "Allow"
  shot walk-service-on
  for _ in 1 2 3 4; do
    refresh
    found text "$TITLE" >/dev/null && break
    back
  done
  if wait_for contains "Accessibility service: Enabled" 20; then note "GUIDANCE RESULT: Accessibility service: Enabled"; else fail "service is not Enabled"; fi
  shot walk-final-light
  adb shell cmd uimode night yes
  adb shell am start -W -n "$PKG/.MainActivity" >>"$LOG" 2>&1
  if wait_for contains "Accessibility service: Enabled" 20; then note "DARK RESULT: Accessibility service: Enabled"; else fail "service is not Enabled in dark theme"; fi
  shot walk-final-dark
  adb shell cmd uimode night no
}

adb wait-for-device
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
note "latest release: $LATEST_TAG, sdk: $(adb shell getprop ro.build.version.sdk | tr -d '\r')"
case "$1" in
  update) scenario_update ;;
  guidance) scenario_fresh ;;
  *) fail "unknown scenario $1" ;;
esac
rm -f "$CUR"
adb logcat -d -s UpdateCheckWorker InstallApkActivity > "$OUT/app-logcat.txt" 2>&1
note "FAILS=$FAILS"
[ "$FAILS" -eq 0 ]
