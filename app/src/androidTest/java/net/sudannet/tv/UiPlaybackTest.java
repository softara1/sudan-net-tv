package net.sudannet.tv;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;

import androidx.recyclerview.widget.RecyclerView;
import androidx.test.espresso.contrib.RecyclerViewActions;
import androidx.test.ext.junit.rules.ActivityScenarioRule;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry;
import androidx.test.runner.lifecycle.Stage;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collection;

/**
 * Automated UI test (not a substitute for a real user's touch):
 * real UI click on the first channel card, NO intent stubbing, then the real
 * PlayerActivity must reach RESUMED and its ExoPlayer must play and keep
 * rendering frames for ~25 s while the player stays open (so the CI script can
 * take two screenshots 10 s apart in that window). Live-stream position is NOT used.
 * Evidence lines: PLAYDIAG_*.
 */
@RunWith(AndroidJUnit4.class)
public class UiPlaybackTest {
    private static final String T = "PLAYDIAG";

    @Rule
    public ActivityScenarioRule<MainActivity> rule = new ActivityScenarioRule<>(MainActivity.class);

    @Test
    public void clickCardOpensPlayerAndStreams() throws Exception {
        // 1. wait for grid, then for the adapter to stay unchanged for 5 s (data refresh done)
        long deadline = System.currentTimeMillis() + 90_000;
        int stableMs = 0;
        int lastId = 0;
        int count = 0;
        while (System.currentTimeMillis() < deadline) {
            int[] r = gridState();
            count = r[0];
            if (count > 0 && r[1] == lastId) stableMs += 1000; else stableMs = 0;
            lastId = r[1];
            if (count > 0 && stableMs >= 5000) break;
            Thread.sleep(1000);
        }
        Log.i(T, "PLAYDIAG_GRID count=" + count + " stableMs=" + stableMs);
        assertTrue("grid populated and stable, count=" + count, count > 0 && stableMs >= 5000);

        // 2. real Espresso click on first card (no stubbing)
        onView(isAssignableFrom(RecyclerView.class))
                .perform(RecyclerViewActions.actionOnItemAtPosition(0, click()));
        Log.i(T, "PLAYDIAG_CLICKED");

        // 3. PlayerActivity must reach RESUMED
        final Activity[] pa = new Activity[1];
        long d2 = System.currentTimeMillis() + 20_000;
        while (System.currentTimeMillis() < d2 && pa[0] == null) {
            InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
                Collection<Activity> res = ActivityLifecycleMonitorRegistry.getInstance()
                        .getActivitiesInStage(Stage.RESUMED);
                for (Activity a : res) if (a instanceof PlayerActivity) pa[0] = a;
            });
            if (pa[0] == null) Thread.sleep(500);
        }
        assertTrue("PlayerActivity resumed after real click", pa[0] != null);
        Log.i(T, "PLAYDIAG_PLAYER_OPEN");

        Field f = PlayerActivity.class.getDeclaredField("player");
        f.setAccessible(true);
        final Object[] player = new Object[1];
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            try { player[0] = f.get(pa[0]); } catch (Exception e) { Log.w(T, "reflect " + e); }
        });
        assertTrue("ExoPlayer instance present", player[0] != null);

        Method mState = player[0].getClass().getMethod("getPlaybackState");
        Method mPlaying = player[0].getClass().getMethod("isPlaying");

        // 4. wait READY + playing (<=120 s)
        final int[] st = {0};
        final boolean[] pl = {false};
        boolean ready = false;
        long d3 = System.currentTimeMillis() + 120_000;
        while (System.currentTimeMillis() < d3) {
            InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
                try { st[0] = (Integer) mState.invoke(player[0]); pl[0] = (Boolean) mPlaying.invoke(player[0]); }
                catch (Exception e) { Log.w(T, "read " + e); }
            });
            Log.i(T, "PLAYDIAG_STATE state=" + st[0] + " playing=" + pl[0]);
            if (st[0] == 3 && pl[0]) { ready = true; break; }
            Thread.sleep(2000);
        }
        assertTrue("READY+playing within 120s, last state=" + st[0], ready);
        long r0 = rendered(player[0]);
        Log.i(T, "PLAYDIAG_READY rendered0=" + r0);

        // 5. keep the player open 25 s (script screenshots at READY and READY+10 s)
        Thread.sleep(25_000);
        long r1 = rendered(player[0]);
        final boolean[] stillTop = {false};
        final boolean[] stillPlaying = {false};
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            Collection<Activity> res = ActivityLifecycleMonitorRegistry.getInstance()
                    .getActivitiesInStage(Stage.RESUMED);
            for (Activity a : res) if (a instanceof PlayerActivity) stillTop[0] = true;
            try { stillPlaying[0] = (Boolean) mPlaying.invoke(player[0]); } catch (Exception e) { }
        });
        Log.i(T, "PLAYDIAG_FRAMES rendered0=" + r0 + " rendered1=" + r1 + " delta=" + (r1 - r0)
                + " stillResumed=" + stillTop[0] + " stillPlaying=" + stillPlaying[0]);
        assertTrue("player still open", stillTop[0]);
        assertTrue("still playing after 25s", stillPlaying[0]);
        assertTrue("rendered-frame counter available (r0=" + r0 + ")", r0 >= 0);
        assertTrue("rendered frames increased over 25s (" + r0 + " -> " + r1 + ")", r1 > r0);
    }

    /** Rendered video frames via ExoPlayer.getVideoDecoderCounters(); -1 if unavailable. */
    private long rendered(Object player) {
        final long[] out = {-1};
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            try {
                Object dc = player.getClass().getMethod("getVideoDecoderCounters").invoke(player);
                if (dc != null) {
                    try { dc.getClass().getMethod("ensureUpdated").invoke(dc); } catch (Exception ignore) { }
                    out[0] = dc.getClass().getField("renderedOutputBufferCount").getInt(dc);
                }
            } catch (Exception e) { Log.w(T, "decoder counters unavailable: " + e); }
        });
        return out[0];
    }

    /** [itemCount, adapterIdentityHash] */
    private int[] gridState() {
        final int[] n = {0, 0};
        rule.getScenario().onActivity(a -> {
            RecyclerView rv = findRecyclerView(a.getWindow().getDecorView());
            if (rv != null && rv.getAdapter() != null) {
                n[0] = rv.getAdapter().getItemCount();
                n[1] = System.identityHashCode(rv.getAdapter());
            }
        });
        return n;
    }

    private static RecyclerView findRecyclerView(View v) {
        if (v instanceof RecyclerView) return (RecyclerView) v;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                RecyclerView r = findRecyclerView(g.getChildAt(i));
                if (r != null) return r;
            }
        }
        return null;
    }
}
