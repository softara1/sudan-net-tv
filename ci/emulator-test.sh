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
# Dismiss the IME first: while the keyboard window is touch-modal, the first
# outside tap is consumed as dismiss and never reaches the card.
adb shell input keyevent KEYCODE_BACK; sleep 1
shot 02b-keyboard-dismissed
# Open the beIN channel straight from the search results: locate its card
# via the UI hierarchy instead of guessed coordinates.
adb shell uiautomator dump /sdcard/ui-search.xml >/dev/null
adb pull /sdcard/ui-search.xml shots/ui-search.xml >/dev/null
B=$(grep -o 'text="beIN SPORTS[^"]*"[^>]*bounds="\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]"' shots/ui-search.xml | grep -o '\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]' | head -1)
echo "beIN bounds: $B" | tee shots/bein-bounds.txt
if [ -n "$B" ]; then
  CO=$(echo "$B" | tr -d '[]' | tr ',' ' ')
  X1=$(echo $CO | awk '{print $1}'); Y1=$(echo $CO | awk '{print $2}')
  X2=$(echo $CO | awk '{print $3}'); Y2=$(echo $CO | awk '{print $4}')
  adb shell input tap $(( (X1+X2)/2 )) $(( (Y1+Y2)/2 ))
else
  tap_pct 75 45
fi
sleep 4
adb shell dumpsys activity activities | grep -i -m2 -e 'topResumedActivity' -e 'ResumedActivity' | tee shots/activity-after-open.txt
shot 03-player-opened
# Let the HLS stream actually buffer and render
sleep 25
adb shell dumpsys activity activities | grep -i -m2 -e 'topResumedActivity' -e 'ResumedActivity' | tee shots/activity-after-25s.txt
shot 04-player-playing-25s
# Bring up player controls (single tap on video surface)
tap_pct 50 50; sleep 2
shot 05-player-controls
# Back to channel list
adb shell input keyevent KEYCODE_BACK; sleep 3
shot 06-back-to-list
adb logcat -d > shots/logcat.txt || true
echo OK
