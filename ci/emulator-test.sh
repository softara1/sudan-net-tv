#!/usr/bin/env bash
# Final verification: real UI click (no stubbing) -> PlayerActivity -> playback, player kept open 25 s.
# Exit 0 is NOT evidence: results are parsed; missing test / INSTRUMENTATION_FAILED => FAIL.
set -uo pipefail
mkdir -p shots
APP=app/build/outputs/apk/debug/app-debug.apk
TST=app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
PKG=net.sudannet.tv
RUNNER=$PKG.test/androidx.test.runner.AndroidJUnitRunner
RESULT=shots/RESULT.txt
: > $RESULT
fail() { echo "FAIL: $*" | tee -a $RESULT; }

for f in $APP $TST; do [ -f "$f" ] || { fail "missing apk $f"; exit 1; }; done
adb install -r $APP > shots/install-app.txt 2>&1; cat shots/install-app.txt
adb install -r $TST > shots/install-test.txt 2>&1; cat shots/install-test.txt
grep -q Success shots/install-app.txt  || { fail "app install"; exit 1; }
grep -q Success shots/install-test.txt || { fail "test apk install"; exit 1; }
adb shell pm list instrumentation > shots/instrumentation-list.txt 2>&1
grep -q "$PKG.test" shots/instrumentation-list.txt || { fail "instrumentation not registered"; exit 1; }
echo "OK instrumentation registered" >> $RESULT

adb logcat -c
adb logcat > shots/full-logcat.txt &
LOGPID=$!

adb shell am instrument -w -e class net.sudannet.tv.UiPlaybackTest $RUNNER > shots/instrument-ui.txt 2>&1 &
INSTR=$!

READY=0
for i in $(seq 1 120); do
  grep -q 'PLAYDIAG_READY' shots/full-logcat.txt 2>/dev/null && { READY=1; break; }
  kill -0 $INSTR 2>/dev/null || break
  sleep 2
done
if [ "$READY" = "1" ]; then
  adb exec-out screencap -p > shots/10-player-live-a.png
  adb shell dumpsys activity activities | grep -E 'topResumedActivity|ResumedActivity' > shots/activity-a.txt
  sleep 10
  adb exec-out screencap -p > shots/11-player-live-b.png
  adb shell dumpsys activity activities | grep -E 'topResumedActivity|ResumedActivity' > shots/activity-b.txt
  md5sum shots/10-player-live-a.png shots/11-player-live-b.png > shots/frames-md5.txt
else
  echo "no PLAYDIAG_READY; no live frames" > shots/frames-md5.txt
fi
wait $INSTR
sleep 2
kill $LOGPID 2>/dev/null

if grep -q 'INSTRUMENTATION_FAILED' shots/instrument-ui.txt || ! grep -qE '^(OK \(1 test\)|FAILURES)' shots/instrument-ui.txt; then
  fail "UI test did not run / instrumentation failed"
elif grep -q 'FAILURES!!!' shots/instrument-ui.txt; then
  echo "UI: test ran and FAILED (see instrument-ui.txt)" >> $RESULT
else
  echo "UI: test ran and PASSED" >> $RESULT
fi
grep -E 'PLAYDIAG' shots/full-logcat.txt > shots/diag-lines.txt
cat $RESULT
grep -q '^FAIL' $RESULT && exit 1
exit 0
