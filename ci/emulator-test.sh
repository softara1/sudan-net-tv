#!/usr/bin/env bash
# Run 7 scope (parent-approved focus): navigation diagnosis + real playback proof.
# No home/search re-verification (already proven 3x), no am start (impossible:
# PlayerActivity not exported and google_apis shell has no root).
set -uo pipefail
mkdir -p shots
ADB=adb

$ADB logcat -c
$ADB logcat > shots/full-logcat.txt &
LOGPID=$!

# Both instrumented tests in one session (same app process):
#  - NavDiagTest: 3-way click-path probe (performClick / dispatchTouchEvent / espresso)
#  - PlayerPlaybackTest: internal PlayerActivity launch + ExoPlayer state/position checks
$ADB shell am instrument -w -e class net.sudannet.tv.NavDiagTest,net.sudannet.tv.PlayerPlaybackTest \
  net.sudannet.tv.test/androidx.test.runner.AndroidJUnitRunner > shots/instrument.txt 2>&1 &
INSTR=$!

# When the playback test logs PLAYDIAG_READY, capture two live frames 10s apart
# as pixel-level corroboration of the in-test position/video-size evidence.
READY=0
for i in $(seq 1 90); do
  if grep -q 'PLAYDIAG_READY' shots/full-logcat.txt 2>/dev/null; then READY=1; break; fi
  if ! kill -0 $INSTR 2>/dev/null; then break; fi
  sleep 2
done
if [ "$READY" = "1" ]; then
  $ADB exec-out screencap -p > shots/10-player-live-a.png
  sleep 10
  $ADB exec-out screencap -p > shots/11-player-live-b.png
  md5sum shots/10-player-live-a.png shots/11-player-live-b.png > shots/frames-md5.txt
else
  echo "no PLAYDIAG_READY seen; no live player frames captured" > shots/frames-md5.txt
fi
wait $INSTR
kill $LOGPID 2>/dev/null

grep -E 'NAVDIAG|PLAYDIAG' shots/full-logcat.txt > shots/diag-lines.txt
echo "phase-done ready=$READY"
