package net.sudannet.tv;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.HashSet;
import java.util.Set;

public class FavStore {
    private static final String PREF = "sntv", KEY = "favs";

    public static boolean isFav(Context ctx, String id) {
        return ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getStringSet(KEY, new HashSet<String>()).contains(id);
    }

    public static Set<String> all(Context ctx) {
        return new HashSet<>(ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getStringSet(KEY, new HashSet<String>()));
    }

    public static boolean toggle(Context ctx, String id) {
        SharedPreferences p = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE);
        Set<String> s = new HashSet<>(p.getStringSet(KEY, new HashSet<String>()));
        boolean now;
        if (s.contains(id)) { s.remove(id); now = false; } else { s.add(id); now = true; }
        p.edit().putStringSet(KEY, s).apply();
        return now;
    }
}
