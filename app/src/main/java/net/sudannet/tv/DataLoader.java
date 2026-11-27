package net.sudannet.tv;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/** Loads the channel list: the bundled snapshot of the 12 reviewed channels only (no network list fetch). Only player-supported types (hls, mp4) are kept. */
public class DataLoader {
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
        // Trial build: reads ONLY the bundled snapshot, which holds the 12 reviewed channels.
        // The full CDN list is never downloaded.
        cached = parse(readAsset(ctx));
        return cached;
    }

    public static synchronized void refresh(Context ctx) throws Exception {
        // No network refresh in the trial build: reload the bundled 12-channel snapshot.
        cached = parse(readAsset(ctx));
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
