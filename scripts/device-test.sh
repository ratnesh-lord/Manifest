#!/usr/bin/env bash
# Runs on a booted emulator: install, run device tests, then relaunch to confirm data survives.
set -euo pipefail
./gradlew installDebug installDebugAndroidTest
adb logcat -c
out=$(adb shell am instrument -w com.manifest.app.test/androidx.test.runner.AndroidJUnitRunner)
echo "$out"
mkdir -p screenshots
adb pull /sdcard/Android/data/com.manifest.app/files screenshots || true
if ! grep -q "^OK (" <<<"$out"; then adb logcat -d -s AndroidRuntime:E; exit 1; fi

adb shell am force-stop com.manifest.app
adb shell am start -W -n com.manifest.app/.MainActivity
sleep 8
adb shell uiautomator dump /sdcard/ui.xml
adb shell cat /sdcard/ui.xml | grep -q "TODAY'S INTENTION\|TODAY&apos;S INTENTION" || { echo "Home not shown after restart"; adb logcat -d -s AndroidRuntime:E; exit 1; }
adb shell pidof com.manifest.app
echo "Restart check passed"
