#!/usr/bin/env bash
set -euo pipefail
mkdir -p shots
adb wait-for-device
while [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" != "1" ]; do sleep 2; done
sleep 5
adb shell wm size | tee shots/wm-size.txt
SIZE=$(adb shell wm size | awk -F': ' '{print $2}' | tr -d '\r')
W=${SIZE%x*}; H=${SIZE#*x}
echo "W=$W H=$H" | tee -a shots/wm-size.txt
tap_pct() { adb shell input tap "$(( W * $1 / 100 ))" "$(( H * $2 / 100 ))"; }
shot() { adb exec-out screencap -p > "shots/$1.png"; }

adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell monkey -p net.sudannet.tv -c android.intent.category.LAUNCHER 1 >/dev/null
sleep 10
shot 01-home-grid
# Search: type Latin text (adb input text cannot send Arabic)
tap_pct 50 12; sleep 1
adb shell input text "beIN"; sleep 3
shot 02-search-beIN
adb shell input keyevent KEYCODE_BACK; sleep 1
adb shell input keyevent KEYCODE_BACK; sleep 2
# Open first channel in the grid
tap_pct 25 45; sleep 3
shot 03-player-opened
# Let the HLS stream actually buffer and render
sleep 25
shot 04-player-playing-25s
# Bring up player controls (single tap on video surface)
tap_pct 50 50; sleep 2
shot 05-player-controls
# Back to channel list
adb shell input keyevent KEYCODE_BACK; sleep 3
shot 06-back-to-list
adb logcat -d > shots/logcat.txt || true
echo OK
