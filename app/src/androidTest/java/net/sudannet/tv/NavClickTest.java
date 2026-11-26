package net.sudannet.tv;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.intent.Intents.intended;
import static androidx.test.espresso.intent.matcher.IntentMatchers.hasComponent;
import static androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom;
import static org.junit.Assert.assertTrue;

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
 * Proves the live navigation path: an actual click on the first channel card
 * in the grid must fire the intent that launches PlayerActivity.
 * Runs in-process (no adb tap / IME involvement), so a failure here is an
 * app bug, and a pass separates the app from emulator touch-delivery issues.
 */
@RunWith(AndroidJUnit4.class)
public class NavClickTest {

    @Rule
    public ActivityScenarioRule<MainActivity> rule =
            new ActivityScenarioRule<>(MainActivity.class);

    @Test
    public void tappingChannelCardLaunchesPlayer() throws Exception {
        // Wait for the async channel data load (network) to populate the grid.
        long deadline = System.currentTimeMillis() + 90_000;
        int count = 0;
        while (System.currentTimeMillis() < deadline) {
            count = gridItemCount();
            if (count > 0) break;
            Thread.sleep(1000);
        }
        assertTrue("channel grid populated with trial channels, got " + count, count > 0);

        Intents.init();
        try {
            onView(isAssignableFrom(RecyclerView.class))
                    .perform(RecyclerViewActions.actionOnItemAtPosition(0, click()));
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            intended(hasComponent(PlayerActivity.class.getName()));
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
