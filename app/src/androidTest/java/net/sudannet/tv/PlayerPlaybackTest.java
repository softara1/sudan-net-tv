package net.sudannet.tv;

import static org.junit.Assert.assertTrue;

import android.content.Intent;
import android.util.Log;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.rules.ActivityScenarioRule;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

/**
 * Proves real playback: launches PlayerActivity INTERNALLY (same-uid test
 * process, ActivityScenario.launch with the exact intent MainActivity.onPlay
 * builds - no exported=true needed, no manifest change), then reads the
 * private ExoPlayer by reflection and requires:
 *   - playbackState == READY (3) AND isPlaying within 120 s
 *   - getCurrentPosition() advances over an 8 s window
 *   - decoded video size is non-zero
 * ExoPlayer methods must run on the app thread, so every read goes through
 * ActivityScenario.onActivity. Logcat lines PLAYDIAG_*.
 */
@RunWith(AndroidJUnit4.class)
public class PlayerPlaybackTest {

    private static final String T = "PLAYDIAG";

    @Rule
    public ActivityScenarioRule<MainActivity> rule =
            new ActivityScenarioRule<>(MainActivity.class);

    @Test
    public void playerActuallyStreamsChannel() throws Exception {
        long deadline = System.currentTimeMillis() + 90_000;
        int count = 0;
        while (System.currentTimeMillis() < deadline) {
            List<Channel> c = DataLoader.getCached();
            count = c == null ? 0 : c.size();
            if (count > 0) break;
            Thread.sleep(1000);
        }
        assertTrue("channel data loaded, got " + count, count > 0);

        ArrayList<String> ids = new ArrayList<>();
        for (Channel c : DataLoader.getCached()) ids.add(c.id);
        Intent i = new Intent(
                InstrumentationRegistry.getInstrumentation().getTargetContext(),
                PlayerActivity.class);
        i.putStringArrayListExtra("ids", ids);
        i.putExtra("pos", 0);

        try (ActivityScenario<PlayerActivity> ps = ActivityScenario.launch(i)) {
            final Object[] playerBox = new Object[1];
            long t0 = System.currentTimeMillis() + 30_000;
            while (System.currentTimeMillis() < t0 && playerBox[0] == null) {
                ps.onActivity(a -> {
                    try {
                        Field f = PlayerActivity.class.getDeclaredField("player");
                        f.setAccessible(true);
                        playerBox[0] = f.get(a);
                    } catch (Exception e) {
                        Log.w(T, "reflect player failed: " + e);
                    }
                });
                if (playerBox[0] == null) Thread.sleep(500);
            }
            assertTrue("ExoPlayer instance created in PlayerActivity", playerBox[0] != null);
            Object player = playerBox[0];

            Method mState = player.getClass().getMethod("getPlaybackState");
            Method mPlaying = player.getClass().getMethod("isPlaying");
            Method mPos = player.getClass().getMethod("getCurrentPosition");
            Method mVs = player.getClass().getMethod("getVideoSize");

            final int[] state = {0};
            final boolean[] playing = {false};
            final long[] posA = {-1};
            long end = System.currentTimeMillis() + 120_000;
            boolean ready = false;
            while (System.currentTimeMillis() < end) {
                ps.onActivity(a -> {
                    try {
                        state[0] = (Integer) mState.invoke(player);
                        playing[0] = (Boolean) mPlaying.invoke(player);
                        posA[0] = (Long) mPos.invoke(player);
                    } catch (Exception e) {
                        Log.w(T, "read player: " + e);
                    }
                });
                Log.i(T, "PLAYDIAG_STATE state=" + state[0] + " playing=" + playing[0] + " pos=" + posA[0]);
                if (state[0] == 3 && playing[0]) {
                    ready = true;
                    Log.i(T, "PLAYDIAG_READY posA=" + posA[0]);
                    break;
                }
                Thread.sleep(2000);
            }
            assertTrue("player reached READY+playing within 120s (last state=" + state[0] + ")", ready);

            Thread.sleep(8000);
            final long[] posB = {-1};
            final int[] vw = {0};
            final int[] vh = {0};
            ps.onActivity(a -> {
                try {
                    posB[0] = (Long) mPos.invoke(player);
                    Object vs = mVs.invoke(player);
                    if (vs != null) {
                        vw[0] = vs.getClass().getField("width").getInt(vs);
                        vh[0] = vs.getClass().getField("height").getInt(vs);
                    }
                } catch (Exception e) {
                    Log.w(T, "read player2: " + e);
                }
            });
            Log.i(T, "PLAYDIAG_ADV posA=" + posA[0] + " posB=" + posB[0]
                    + " delta=" + (posB[0] - posA[0]) + " video=" + vw[0] + "x" + vh[0]);
            assertTrue("playback position advanced (A=" + posA[0] + " B=" + posB[0] + ")", posB[0] > posA[0]);
            assertTrue("decoded video size non-zero, got " + vw[0] + "x" + vh[0], vw[0] > 0 && vh[0] > 0);
        }
    }
}
