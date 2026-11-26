#!/usr/bin/env bash
# Run 7b: install both APKs, verify instrumentation registered, run NavDiagTest and
# PlayerPlaybackTest as SEPARATE instrument calls (one failing never blocks the other).
# Exit 0 is NOT evidence: each result is parsed; missing tests / INSTRUMENTATION_FAILED => FAIL.
set -uo pipefail
mkdir -p shots
APP=app/build/outputs/apk/debug/app-debug.apk
TST=app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
PKG=net.sudannet.tv
RUNNER=$PKG.test/androidx.test.runner.AndroidJUnitRunner
RESULT=shots/RESULT.txt
: > $RESULT
fail() { echo "FAIL: $*" | tee -a $RESULT; }

for f in $APP $TST; do [ -f "$f" ] || { fail "missing apk $f"; ls -R app/build/outputs/apk > shots/apk-tree.txt; exit 1; }; done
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

# ---- Test 1: click-path probe
adb shell am instrument -w -e class net.sudannet.tv.NavDiagTest $RUNNER > shots/instrument-nav.txt 2>&1
if grep -q 'INSTRUMENTATION_FAILED' shots/instrument-nav.txt || ! grep -qE '^(OK \(1 test\)|FAILURES)' shots/instrument-nav.txt; then
  if grep -q 'FAILURES!!!' shots/instrument-nav.txt; then echo "NAV: test ran and FAILED (see instrument-nav.txt)" >> $RESULT
  else fail "NAV: test did not run / instrumentation failed"; fi
else echo "NAV: test ran and PASSED" >> $RESULT; fi

# ---- Test 2: playback, with live frames when it reaches READY
adb shell am instrument -w -e class net.sudannet.tv.PlayerPlaybackTest $RUNNER > shots/instrument-play.txt 2>&1 &
INSTR=$!
READY=0
for i in $(seq 1 90); do
  grep -q 'PLAYDIAG_READY' shots/full-logcat.txt 2>/dev/null && { READY=1; break; }
  kill -0 $INSTR 2>/dev/null || break
  sleep 2
done
if [ "$READY" = "1" ]; then
  adb exec-out screencap -p > shots/10-player-live-a.png
  sleep 10
  adb exec-out screencap -p > shots/11-player-live-b.png
  md5sum shots/10-player-live-a.png shots/11-player-live-b.png > shots/frames-md5.txt
else
  echo "no PLAYDIAG_READY; no live frames" > shots/frames-md5.txt
fi
wait $INSTR
sleep 2
kill $LOGPID 2>/dev/null
if grep -q 'INSTRUMENTATION_FAILED' shots/instrument-play.txt || ! grep -qE '^(OK \(1 test\)|FAILURES)' shots/instrument-play.txt; then
  if grep -q 'FAILURES!!!' shots/instrument-play.txt; then echo "PLAY: test ran and FAILED (see instrument-play.txt)" >> $RESULT
  else fail "PLAY: test did not run / instrumentation failed"; fi
else echo "PLAY: test ran and PASSED" >> $RESULT; fi

grep -E 'NAVDIAG|PLAYDIAG' shots/full-logcat.txt > shots/diag-lines.txt
cat $RESULT
# Job conclusion: red when any test did not run; test assertion failures are kept as results.
grep -q '^FAIL' $RESULT && exit 1
exit 0
