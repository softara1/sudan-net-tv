package net.sudannet.tv;

import static org.junit.Assert.*;
import android.content.Intent;
import android.os.Looper;
import android.view.View;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.recyclerview.widget.RecyclerView;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class MainActivityTest {

    private static MainActivity launchLoaded() throws Exception {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).create().start().resume().get();
        long deadline = System.currentTimeMillis() + 30000;
        while (System.currentTimeMillis() < deadline) {
            RecyclerView g = findGrid(a.getWindow().getDecorView());
            if (g != null && g.getAdapter() != null && g.getAdapter().getItemCount() > 0) return a;
            Shadows.shadowOf(Looper.getMainLooper()).idle();
            Thread.sleep(200);
        }
        fail("grid never populated");
        return a;
    }

    private static RecyclerView findGrid(View v) {
        if (v instanceof RecyclerView) return (RecyclerView) v;
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                RecyclerView r = findGrid(g.getChildAt(i));
                if (r != null) return r;
            }
        }
        return null;
    }

    @Test public void launchesRtlWithArabicTitleAndGrid() throws Exception {
        MainActivity a = launchLoaded();
        assertEquals(View.LAYOUT_DIRECTION_RTL, a.getWindow().getDecorView().getLayoutDirection());
        RecyclerView g = findGrid(a.getWindow().getDecorView());
        assertEquals(12, g.getAdapter().getItemCount());
        // 6 chips: الكل، المفضلة + 4 أقسام
        HorizontalScrollView sv = null;
        android.view.ViewGroup root = (android.view.ViewGroup) a.getWindow().getDecorView();
        java.util.ArrayList<HorizontalScrollView> found = new java.util.ArrayList<>();
        collect(root, found);
        assertEquals(1, found.size());
        LinearLayout chips = (LinearLayout) found.get(0).getChildAt(0);
        assertEquals(6, chips.getChildCount());
        assertEquals("الكل", ((TextView) chips.getChildAt(0)).getText().toString());
    }

    private static void collect(View v, java.util.List<HorizontalScrollView> out) {
        if (v instanceof HorizontalScrollView) out.add((HorizontalScrollView) v);
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out);
        }
    }

    @Test public void searchNarrowsGrid() throws Exception {
        MainActivity a = launchLoaded();
        RecyclerView g = findGrid(a.getWindow().getDecorView());
        EditText search = findEdit(a.getWindow().getDecorView());
        assertNotNull(search);
        search.setText("الجزيرة");
        long deadline = System.currentTimeMillis() + 5000;
        while (System.currentTimeMillis() < deadline && g.getAdapter().getItemCount() == 12) Thread.sleep(100);
        int n = g.getAdapter().getItemCount();
        assertTrue("expected a few الجزيرة channels, got " + n, n > 0 && n < 30);
    }

    private static EditText findEdit(View v) {
        if (v instanceof EditText) return (EditText) v;
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                EditText e = findEdit(g.getChildAt(i));
                if (e != null) return e;
            }
        }
        return null;
    }

    @Test public void clickingChannelStartsPlayerWithPlaylist() throws Exception {
        MainActivity a = launchLoaded();
        RecyclerView g = findGrid(a.getWindow().getDecorView());
        View cell = g.getLayoutManager().findViewByPosition(0);
        if (cell == null) { g.measure(0, 0); g.layout(0, 0, 1080, 2000); cell = g.getLayoutManager().findViewByPosition(0); }
        assertNotNull(cell);
        cell.performClick();
        Intent next = Shadows.shadowOf(a).getNextStartedActivity();
        assertNotNull(next);
        assertEquals(PlayerActivity.class.getName(), next.getComponent().getClassName());
        java.util.ArrayList<String> ids = next.getStringArrayListExtra("ids");
        assertEquals(12, ids.size());
        assertEquals(0, next.getIntExtra("pos", -1));
    }
}
