package net.sudannet.tv;

import static org.junit.Assert.*;
import android.content.Context;

import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class DataLoadTest {
    @Test public void loadsFullList() throws Exception {
        Context ctx = org.robolectric.RuntimeEnvironment.getApplication();
        List<Channel> list = DataLoader.load(ctx);
        assertEquals(12, list.size());
        assertEquals("3.0.2", DataLoader.dataVersion);
        for (Channel c : list)
            assertTrue("unsupported type slipped in: " + c.type, "hls".equals(c.type) || "mp4".equals(c.type));
        assertEquals(4, DataLoader.categories().size());
        Channel first = list.get(0);
        assertEquals("ch-aj", first.id);
        assertEquals("الجزيرة", first.name);
        assertTrue(first.src.endsWith(".m3u8"));
    }

    @Test public void favouritesRoundTrip() {
        Context ctx = org.robolectric.RuntimeEnvironment.getApplication();
        assertFalse(FavStore.isFav(ctx, "ch-aj"));
        assertTrue(FavStore.toggle(ctx, "ch-aj"));
        assertTrue(FavStore.isFav(ctx, "ch-aj"));
        assertTrue(FavStore.all(ctx).contains("ch-aj"));
        assertFalse(FavStore.toggle(ctx, "ch-aj"));
        assertFalse(FavStore.isFav(ctx, "ch-aj"));
    }
}
