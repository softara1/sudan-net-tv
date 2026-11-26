package net.sudannet.tv;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.LruCache;
import android.widget.ImageView;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class LogoLoader {
    private static final LruCache<String, Bitmap> CACHE = new LruCache<String, Bitmap>(150) {
        @Override protected int sizeOf(String k, Bitmap b) { return 1; }
    };
    private static final ExecutorService EX = Executors.newFixedThreadPool(4);

    public static void into(ImageView v, String url) {
        v.setTag(url);
        if (url == null || url.isEmpty()) { v.setImageBitmap(null); return; }
        Bitmap hit = CACHE.get(url);
        if (hit != null) { v.setImageBitmap(hit); return; }
        v.setImageBitmap(null);
        EX.execute(() -> {
            Bitmap b = fetch(url);
            if (b != null) CACHE.put(url, b);
            v.post(() -> { if (url.equals(v.getTag()) && b != null) v.setImageBitmap(b); });
        });
    }

    private static Bitmap fetch(String url) {
        HttpURLConnection con = null;
        try {
            con = (HttpURLConnection) new URL(url).openConnection();
            con.setConnectTimeout(6000);
            con.setReadTimeout(8000);
            con.setRequestProperty("User-Agent", "SudanNetTV/0.1");
            InputStream in = con.getInputStream();
            Bitmap b = BitmapFactory.decodeStream(in);
            in.close();
            return b;
        } catch (Exception e) { return null; }
        finally { if (con != null) con.disconnect(); }
    }
}
