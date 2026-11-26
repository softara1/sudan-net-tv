package net.sudannet.tv;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

/** Loads the channel list: the reviewed pinned release (same build the Sudan Net TV page serves), bundled snapshot as fallback. Only player-supported types (hls, mp4) are kept. */
public class DataLoader {
    public static final String DATA_URL =
        "https://cdn.jsdelivr.net/gh/softara1/softara@v3.0.2/tv/live/data/softara-live-data.js";
    /** Trial build: only these reviewed channels (official broadcaster streams) are shown. */
    private static final java.util.Set<String> ALLOWED = new java.util.HashSet<>(java.util.Arrays.asList(
        "ch-aj", "ch-ajm", "ch-aje", "ch-alarabiya", "ch-alarabiya-biz", "ch-sna",
        "ch-trt", "ch-trt-world", "ch-f24-ar", "ch-f24-en", "ch-quran-qatar",
        "x-beINSPORTSXTRAenEspanol.us"));
    public static String dataVersion = "";
    public static String dataUpdated = "";
    private static List<Channel> cached;
    private static List<String> cachedCats;

    public static synchronized List<Channel> load(Context ctx) throws Exception {
        if (cached != null) return cached;
        String raw = null;
        try { raw = fetch(DATA_URL); } catch (Exception ignored) { }
        if (raw == null) raw = readAsset(ctx);
        cached = parse(raw);
        return cached;
    }

    public static synchronized void refresh(Context ctx) throws Exception {
        String raw = fetch(DATA_URL);
        List<Channel> fresh = parse(raw);
        cached = fresh;
        cachedCats = null;
    }

    public static List<Channel> getCached() { return cached; }

    public static synchronized List<String> categories() {
        if (cachedCats == null && cached != null) {
            cachedCats = new ArrayList<>();
            for (Channel c : cached) if (!cachedCats.contains(c.cat)) cachedCats.add(c.cat);
        }
        return cachedCats == null ? new ArrayList<String>() : cachedCats;
    }

    public static Channel byId(String id) {
        if (cached != null) for (Channel c : cached) if (c.id.equals(id)) return c;
        return null;
    }

    private static List<Channel> parse(String raw) throws Exception {
        int i = raw.indexOf('{'), j = raw.lastIndexOf('}');
        if (i < 0 || j <= i) throw new IllegalStateException("bad data");
        JSONObject root = new JSONObject(raw.substring(i, j + 1));
        dataVersion = root.optString("version");
        dataUpdated = root.optString("updated");
        JSONArray arr = root.getJSONArray("items");
        List<Channel> out = new ArrayList<>(arr.length());
        for (int k = 0; k < arr.length(); k++) {
            JSONObject o = arr.getJSONObject(k);
            Channel c = new Channel();
            c.id = o.optString("id");
            c.name = o.optString("name");
            c.cat = o.optString("cat");
            c.country = o.optString("country");
            c.type = o.optString("type");
            c.src = o.optString("src");
            c.desc = o.optString("desc");
            c.logo = o.optString("logo");
            c.lang = o.optString("lang");
            c.hd = o.optBoolean("hd");
            boolean supported = "hls".equals(c.type) || "mp4".equals(c.type);
            if (supported && ALLOWED.contains(c.id) && c.src.length() > 0) out.add(c);
        }
        return out;
    }

    private static String fetch(String url) throws Exception {
        HttpURLConnection con = (HttpURLConnection) new URL(url).openConnection();
        con.setConnectTimeout(7000);
        con.setReadTimeout(9000);
        con.setRequestProperty("User-Agent", "SudanNetTV/0.1");
        try {
            if (con.getResponseCode() != 200) throw new IllegalStateException("http " + con.getResponseCode());
            return slurp(con.getInputStream());
        } finally { con.disconnect(); }
    }

    private static String readAsset(Context ctx) throws Exception {
        return slurp(ctx.getAssets().open("channels-snapshot.js"));
    }

    private static String slurp(InputStream in) throws Exception {
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        byte[] b = new byte[8192];
        int n;
        try { while ((n = in.read(b)) > 0) buf.write(b, 0, n); } finally { in.close(); }
        return buf.toString("UTF-8");
    }
}
