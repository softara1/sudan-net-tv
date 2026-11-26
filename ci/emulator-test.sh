#!/usr/bin/env bash
# Diagnostic batch: (A) Espresso in-process nav test, (B) home+search regression
# shots, (C) direct player launch via privileged shell am start (no manifest /
# exported change), with frame-change + ExoPlayer log evidence.
set -uo pipefail
mkdir -p shots
adb wait-for-device
while [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" != "1" ]; do sleep 2; done
sleep 5
adb shell wm size | tee shots/wm-size.txt
SIZE=$(adb shell wm size | awk -F': ' '{print $2}' | tr -d '\r')
W=${SIZE%x*}; H=${SIZE#*x}

adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk

echo '=== (A) Espresso navigation test ==='
adb shell am instrument -w -e class net.sudannet.tv.NavClickTest \
  net.sudannet.tv.test/androidx.test.runner.AndroidJUnitRunner 2>&1 | tee shots/espresso-navclick.txt

echo '=== (B) home + search regression shots ==='
adb shell monkey -p net.sudannet.tv -c android.intent.category.LAUNCHER 1 >/dev/null
sleep 10
adb exec-out screencap -p > shots/01-home-grid.png
adb shell input tap "$(( W * 50 / 100 ))" "$(( H * 12 / 100 ))"; sleep 1
adb shell input text "beIN"; sleep 3
adb exec-out screencap -p > shots/02-search-beIN.png
adb shell input keyevent KEYCODE_BACK; sleep 1

echo '=== (C) direct player launch (shell is privileged; PlayerActivity stays non-exported) ==='
adb shell am start -n net.sudannet.tv/.PlayerActivity \
  --esal ids x-beINSPORTSXTRAenEspanol.us --ei pos 0 | tee shots/am-start-player.txt
sleep 20
adb shell dumpsys activity activities | grep -i -m2 -e 'topResumedActivity' | tee shots/activity-player.txt
adb exec-out screencap -p > shots/10-player-20s.png
sleep 10
adb exec-out screencap -p > shots/11-player-30s.png
md5sum shots/10-player-20s.png shots/11-player-30s.png | tee shots/frames-md5.txt
adb logcat -d | grep -i -E 'ExoPlayerImpl|HlsSampleStream|MediaCodecRenderer|PlaybackException|ERROR_CODE|EventLogger' | tail -80 > shots/logcat-player.txt
adb logcat -d > shots/logcat.txt
echo DONE
