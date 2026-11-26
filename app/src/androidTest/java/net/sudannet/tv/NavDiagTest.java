package net.sudannet.tv;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.intent.Intents.intending;
import static androidx.test.espresso.intent.matcher.IntentMatchers.hasComponent;
import static androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom;
import static org.junit.Assert.assertTrue;

import android.app.Instrumentation;
import android.os.SystemClock;
import android.util.Log;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;

import androidx.recyclerview.widget.RecyclerView;
import androidx.test.espresso.contrib.RecyclerViewActions;
import androidx.test.espresso.intent.Intents;
import androidx.test.ext.junit.rules.ActivityScenarioRule;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Three-way probe of the channel-card click path, run once in one session:
 *   p1 View.performClick      -> is the adapter listener attached at all?
 *   p2 decorView.dispatchTouchEvent (synthetic down/up at card center)
 *                             -> does ViewGroup hit-testing reach the card?
 *   p3 Espresso click (window-level injection) -> the realistic harness path.
 * PlayerActivity launches are STUBBED (intending) so probes do not navigate;
 * recorded intents still prove which path fired. Logcat lines NAVDIAG_*.
 */
@RunWith(AndroidJUnit4.class)
public class NavDiagTest {

    private static final String T = "NAVDIAG";

    @Rule
    public ActivityScenarioRule<MainActivity> rule =
            new ActivityScenarioRule<>(MainActivity.class);

    @Test
    public void diagnoseChannelCardClick() throws Exception {
        long deadline = System.currentTimeMillis() + 90_000;
        int count = 0;
        while (System.currentTimeMillis() < deadline) {
            count = gridItemCount();
            if (count > 0) break;
            Thread.sleep(1000);
        }
        assertTrue("channel grid populated, got " + count, count > 0);
        InstrumentationRegistry.getInstrumentation().waitForIdleSync();

        Intents.init();
        try {
            intending(hasComponent(PlayerActivity.class.getName()))
                    .respondWith(new Instrumentation.ActivityResult(0, null));

            // Probe 1: View.performClick directly on the first card.
            int before = Intents.getIntents().size();
            rule.getScenario().onActivity(a -> {
                RecyclerView rv = findRecyclerView(a.getWindow().getDecorView());
                RecyclerView.ViewHolder h = rv == null ? null : rv.findViewHolderForAdapterPosition(0);
                if (h != null) h.itemView.performClick();
            });
            Thread.sleep(1000);
            boolean p1 = Intents.getIntents().size() > before;
            Log.i(T, "NAVDIAG performClick fired=" + p1);

            // Probe 2: synthetic MotionEvent through decorView hit-testing.
            before = Intents.getIntents().size();
            rule.getScenario().onActivity(a -> {
                View decor = a.getWindow().getDecorView();
                RecyclerView rv = findRecyclerView(decor);
                RecyclerView.ViewHolder h = rv == null ? null : rv.findViewHolderForAdapterPosition(0);
                if (h == null) return;
                View card = h.itemView;
                int[] loc = new int[2];
                card.getLocationOnScreen(loc);
                float x = loc[0] + card.getWidth() / 2f;
                float y = loc[1] + card.getHeight() / 2f;
                long now = SystemClock.uptimeMillis();
                MotionEvent down = MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, x, y, 0);
                decor.dispatchTouchEvent(down);
                SystemClock.sleep(80);
                MotionEvent up = MotionEvent.obtain(now, now + 80, MotionEvent.ACTION_UP, x, y, 0);
                decor.dispatchTouchEvent(up);
                down.recycle();
                up.recycle();
            });
            Thread.sleep(1000);
            boolean p2 = Intents.getIntents().size() > before;
            Log.i(T, "NAVDIAG dispatchTouchEvent fired=" + p2);

            // Probe 3: Espresso full-stack click.
            before = Intents.getIntents().size();
            onView(isAssignableFrom(RecyclerView.class))
                    .perform(RecyclerViewActions.actionOnItemAtPosition(0, click()));
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            Thread.sleep(1000);
            boolean p3 = Intents.getIntents().size() > before;
            Log.i(T, "NAVDIAG espressoClick fired=" + p3);

            Log.i(T, "NAVDIAG_RESULT performClick=" + p1 + " dispatch=" + p2 + " espresso=" + p3);
            assertTrue("performClick must fire the card listener (else adapter wiring is broken)", p1);
        } finally {
            Intents.release();
        }
    }

    private int gridItemCount() {
        final int[] n = {0};
        rule.getScenario().onActivity(a -> {
            RecyclerView rv = findRecyclerView(a.getWindow().getDecorView());
            if (rv != null && rv.getAdapter() != null) n[0] = rv.getAdapter().getItemCount();
        });
        return n[0];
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
