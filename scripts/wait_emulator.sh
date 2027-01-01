#!/bin/bash
# Waits for the emulator, lays the phone flat and switches animations off.
set -e
export PATH="$ANDROID_HOME/platform-tools:$PATH"
echo "$ANDROID_HOME/platform-tools" >> "${GITHUB_PATH:-/dev/null}"
logs() { for f in /tmp/start.log /tmp/sdk.log /tmp/emulator.log; do echo "== $f"; tail -n 40 "$f" || true; done; exit 1; }
timeout 400 adb wait-for-device || logs
for _ in $(seq 150); do [ "$(adb shell getprop sys.boot_completed | tr -d '\r')" = 1 ] && break; sleep 2; done
[ "$(adb shell getprop sys.boot_completed | tr -d '\r')" = 1 ] || logs
adb emu sensor set acceleration 0:0:9.81
for s in window_animation_scale transition_animation_scale animator_duration_scale; do adb shell settings put global $s 0; done
adb shell input keyevent 82
adb shell settings put secure immersive_mode_confirmations confirmed
# A slow machine makes the system itself stop answering for a moment. Its dialog would cover the app.
adb shell settings put global hide_error_dialogs 1
# One that is already open belongs to the launcher, which starts while the build still uses every core.
LAUNCHER=$(adb shell cmd package resolve-activity --brief -c android.intent.category.HOME -a android.intent.action.MAIN | tr -d '\r' | tail -1 | cut -d/ -f1)
adb shell am force-stop "$LAUNCHER" || true
sleep 5
