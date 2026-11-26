package net.sudannet.tv;

import static org.junit.Assert.*;
import androidx.media3.exoplayer.hls.playlist.HlsMultivariantPlaylist;
import androidx.media3.exoplayer.hls.playlist.HlsMediaPlaylist;
import androidx.media3.exoplayer.hls.playlist.HlsPlaylist;
import androidx.media3.exoplayer.hls.playlist.HlsPlaylistParser;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/** Fetches and parses every whitelisted channel's live playlist with Media3's own HLS parser. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class HlsStreamTest {
    @Test public void allWhitelistedPlaylistsParse() throws Exception {
        List<Channel> list = DataLoader.load(RuntimeEnvironment.getApplication());
        assertEquals(12, list.size());
        HlsPlaylistParser parser = new HlsPlaylistParser();
        for (Channel c : list) {
            HttpURLConnection con = (HttpURLConnection) new URL(c.src).openConnection();
            con.setConnectTimeout(12000);
            con.setReadTimeout(12000);
            con.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android) SudanNetTV/0.3");
            int code = con.getResponseCode();
            InputStream in = con.getInputStream();
            HlsPlaylist pl = parser.parse(android.net.Uri.parse(c.src), in);
            in.close(); con.disconnect();
            assertEquals(c.id + " http", 200, code);
            if (pl instanceof HlsMultivariantPlaylist)
                assertTrue(c.id + " variants", ((HlsMultivariantPlaylist) pl).variants.size() >= 1);
            else
                assertTrue(c.id + " segments", ((HlsMediaPlaylist) pl).segments.size() >= 1);
        }
    }
}
