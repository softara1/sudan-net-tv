#!/usr/bin/env bash
# Drives the FINAL signed release APK (ci/app-release.apk) with adb + uiautomator. No instrumentation, no debug build.
set -uo pipefail
mkdir -p shots; R=shots/RESULT.txt; : > $R
APK=ci/app-release.apk; PKG=net.sudannet.tv
note(){ echo "$*" | tee -a $R; }
shot(){ adb exec-out screencap -p > "shots/$1.png"; }
sha256sum $APK | tee shots/apk-sha256.txt
unzip -l $APK | grep -E 'assets/|classes' > shots/apk-contents.txt
unzip -p $APK assets/channels-snapshot.js | python3 -c "
import sys,json;s=sys.stdin.read();r=json.loads(s[s.index('{'):s.rindex('}')+1]);print('SNAPSHOT_ITEMS',len(r['items']))" | tee -a $R
adb install -r $APK > shots/install.txt 2>&1; cat shots/install.txt
grep -q Success shots/install.txt || { note "FAIL install"; exit 1; }
adb shell dumpsys package $PKG | grep -E "versionName|versionCode|debuggable|flags=" | head -5 | tee shots/pkginfo.txt
adb logcat -c; adb logcat > shots/full-logcat.txt & LOG=$!
# network egress record: sockets/hosts contacted are visible via logcat/dumpsys; also capture tcp conns later
adb shell am start -W -n $PKG/.MainActivity | tee shots/launch.txt
sleep 12; shot 01-home
python3 ci/ui.py texts > shots/home-texts.txt; note "HOME_STAR_NODES $(python3 ci/ui.py count-stars)"; grep -c . shots/home-texts.txt | sed 's/^/HOME_TEXT_NODES /' | tee -a $R
grep -m1 "قناة مفتوحة" shots/home-texts.txt | tee -a $R
# search
python3 ci/ui.py tap-class android.widget.EditText | tee -a $R; sleep 1
adb shell input text TRT; sleep 3; shot 02-search-TRT
python3 ci/ui.py texts > shots/search-texts.txt; note "SEARCH_STAR_NODES(after typing TRT) $(python3 ci/ui.py count-stars)"
adb shell input keyevent 4 >/dev/null; sleep 1  # hide keyboard if open
# clear search
adb shell input keyevent KEYCODE_MOVE_END; for i in 1 2 3 4 5; do adb shell input keyevent 67; done; sleep 2
# favourites: star first card, open favourites chip
python3 ci/ui.py tap "☆" 0 | tee -a $R; sleep 2; shot 03-after-fav-tap
python3 ci/ui.py tap "المفضلة" | tee -a $R; sleep 2; shot 04-favourites-tab
python3 ci/ui.py texts > shots/fav-texts.txt; note "FAV_TAB_STAR_NODES $(python3 ci/ui.py count-stars)"
python3 ci/ui.py tap "الكل" | tee -a $R; sleep 2
# play first channel card: tap the name text of first card
FIRST=$(python3 ci/ui.py texts | awk 'NR>0' | grep -m1 -E "^(الجزيرة|العربية|سكاي|TRT|فرانس|قطر|beIN)" | sed 's/ \[.*//')
note "FIRST_CARD_TEXT=$FIRST"
python3 ci/ui.py tap "$FIRST" | tee -a $R; sleep 8
adb shell dumpsys activity activities | grep -E "topResumedActivity" > shots/activity-a.txt; cat shots/activity-a.txt | tee -a $R
grep -q PlayerActivity shots/activity-a.txt && note "PLAYER_OPEN yes" || note "FAIL player not open"
sleep 12; shot 10-player-a
adb shell dumpsys media_session 2>/dev/null | grep -iE "state=PlaybackState|package=$PKG" | head -4 > shots/media-session-a.txt
sleep 12; shot 11-player-b
adb shell dumpsys media_session 2>/dev/null | grep -iE "state=PlaybackState" | head -4 > shots/media-session-b.txt
adb shell dumpsys audio 2>/dev/null | grep -iE "$PKG|player" | head -10 > shots/audio.txt
md5sum shots/10-player-a.png shots/11-player-b.png | tee shots/frames-md5.txt | tee -a $R
python3 ci/ui.py texts > shots/player-texts.txt
python3 ci/ui.py tap "☆" 0 | tee -a $R; sleep 1; shot 12-player-fav
python3 ci/ui.py tap "▶▶|" | tee -a $R; sleep 12; shot 13-next-channel
python3 ci/ui.py texts > shots/next-texts.txt
python3 ci/ui.py tap "⛶" | tee -a $R; sleep 6; shot 14-fullscreen-landscape
adb shell dumpsys window displays | grep -E "mCurrentRotation|cur=|init=" | head -3 > shots/rotation.txt; cat shots/rotation.txt | tee -a $R
sleep 10; shot 15-fullscreen-b
adb shell input keyevent 4; sleep 2; adb shell input keyevent 4; sleep 2; shot 16-back-home
adb shell dumpsys activity activities | grep -E "topResumedActivity" | tee -a $R
kill $LOG 2>/dev/null
grep -E "ExoPlayer|PlaybackException|FATAL EXCEPTION|AndroidRuntime" shots/full-logcat.txt | head -30 > shots/player-log-errors.txt
adb shell "cat /proc/net/tcp /proc/net/tcp6" > shots/tcp.txt 2>&1
note "FATAL_EXCEPTIONS $(grep -c 'FATAL EXCEPTION' shots/full-logcat.txt)"
note DONE
