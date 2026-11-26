package net.sudannet.tv;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private static final String CAT_ALL = "الكل", CAT_FAV = "المفضلة";
    private final ExecutorService ex = Executors.newSingleThreadExecutor();
    private RecyclerView grid;
    private LinearLayout catsBox, loading;
    private TextView status;
    private String selCat = CAT_ALL, query = "";
    private List<Channel> all = new ArrayList<>();
    private String shownKey = null;

    private static int dp(android.content.Context c, float v) {
        return (int) (v * c.getResources().getDisplayMetrics().density + 0.5f);
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Window w = getWindow();
        w.setStatusBarColor(Color.parseColor("#0B1522"));
        w.setNavigationBarColor(Color.parseColor("#0B1522"));
        getWindow().getDecorView().setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#0E1B2A"));

        // Header
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setGravity(Gravity.CENTER);
        header.setPadding(0, dp(this, 18), 0, dp(this, 6));
        TextView title = new TextView(this);
        title.setText("تلفزيون سودان نت");
        title.setTextColor(Color.WHITE);
        title.setTextSize(21);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setGravity(Gravity.CENTER);
        header.addView(title);
        status = new TextView(this);
        status.setTextColor(Color.parseColor("#8FA8C4"));
        status.setTextSize(12);
        status.setGravity(Gravity.CENTER);
        status.setPadding(0, dp(this, 2), 0, 0);
        header.addView(status);
        root.addView(header, new LinearLayout.LayoutParams(-1, -2));

        // Search
        EditText search = new EditText(this);
        search.setHint("ابحث عن قناة…");
        search.setHintTextColor(Color.parseColor("#5E7A9A"));
        search.setTextColor(Color.WHITE);
        search.setSingleLine(true);
        search.setTextSize(14);
        search.setGravity(Gravity.CENTER_VERTICAL | Gravity.RIGHT);
        GradientDrawable sbg = new GradientDrawable();
        sbg.setColor(Color.parseColor("#17293E"));
        sbg.setCornerRadius(dp(this, 10));
        search.setBackground(sbg);
        search.setPadding(dp(this, 14), 0, dp(this, 14), 0);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, dp(this, 44));
        sp.setMargins(dp(this, 12), dp(this, 6), dp(this, 12), dp(this, 4));
        root.addView(search, sp);
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int c, int d) { }
            public void onTextChanged(CharSequence s, int a, int c2, int d) { query = s.toString().trim(); applyFilter(); }
            public void afterTextChanged(Editable s) { }
        });

        // Category chips
        HorizontalScrollView catsScroll = new HorizontalScrollView(this);
        catsScroll.setHorizontalScrollBarEnabled(false);
        catsBox = new LinearLayout(this);
        catsBox.setOrientation(LinearLayout.HORIZONTAL);
        catsBox.setPadding(dp(this, 8), dp(this, 4), dp(this, 8), dp(this, 4));
        catsScroll.addView(catsBox);
        root.addView(catsScroll, new LinearLayout.LayoutParams(-1, -2));

        // Grid
        grid = new RecyclerView(this);
        root.addView(grid, new LinearLayout.LayoutParams(-1, 0, 1f));

        // Loading overlay
        loading = new LinearLayout(this);
        loading.setOrientation(LinearLayout.VERTICAL);
        loading.setGravity(Gravity.CENTER);
        loading.setBackgroundColor(Color.parseColor("#0E1B2A"));
        ProgressBar pb = new ProgressBar(this);
        loading.addView(pb);
        TextView lt = new TextView(this);
        lt.setText("يجري تحميل القنوات…");
        lt.setTextColor(Color.parseColor("#8FA8C4"));
        lt.setPadding(0, dp(this, 12), 0, 0);
        loading.addView(lt);

        android.widget.FrameLayout frame = new android.widget.FrameLayout(this);
        frame.addView(root, new android.widget.FrameLayout.LayoutParams(-1, -1));
        frame.addView(loading, new android.widget.FrameLayout.LayoutParams(-1, -1));
        setContentView(frame);

        loadData();
    }

    private void loadData() {
        ex.execute(() -> {
            try {
                List<Channel> list = DataLoader.load(this);
                // Best-effort refresh from network for next launch freshness
                runOnUiThread(() -> { all = list; buildCats(); applyFilter(); loading.setVisibility(View.GONE); });
                try {
                    DataLoader.refresh(this);
                    List<Channel> fresh = DataLoader.getCached();
                    runOnUiThread(() -> { all = fresh; buildCats(); applyFilter(); updateStatus(); });
                } catch (Exception ignored) { }
            } catch (Exception e) {
                runOnUiThread(() -> {
                    loading.setVisibility(View.GONE);
                    Toast.makeText(this, "تعذر تحميل قائمة القنوات", Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    private void updateStatus() {
        status.setText("نسخة تجريبية خاصة · " + all.size() + " قناة مفتوحة بمصادر رسمية · تحديث " + DataLoader.dataUpdated);
    }

    private void buildCats() {
        catsBox.removeAllViews();
        addChip(CAT_ALL);
        addChip(CAT_FAV);
        for (String c : DataLoader.categories()) addChip(c);
        updateStatus();
    }

    private void addChip(String cat) {
        TextView chip = new TextView(this);
        chip.setText(cat);
        chip.setTextSize(13);
        chip.setPadding(dp(this, 14), dp(this, 7), dp(this, 14), dp(this, 7));
        styleChip(chip, cat.equals(selCat));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.setMargins(dp(this, 4), 0, dp(this, 4), 0);
        catsBox.addView(chip, lp);
        chip.setOnClickListener(v -> {
            selCat = cat;
            for (int i = 0; i < catsBox.getChildCount(); i++)
                styleChip((TextView) catsBox.getChildAt(i), ((TextView) catsBox.getChildAt(i)).getText().toString().equals(selCat));
            applyFilter();
        });
    }

    private void styleChip(TextView chip, boolean sel) {
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(this, 18));
        bg.setColor(Color.parseColor(sel ? "#2E7CD6" : "#17293E"));
        chip.setBackground(bg);
        chip.setTextColor(sel ? Color.WHITE : Color.parseColor("#9DB6D2"));
    }

    private void applyFilter() {
        List<Channel> out = new ArrayList<>();
        Set<String> favs = FavStore.all(this);
        for (Channel c : all) {
            if (CAT_FAV.equals(selCat) && !favs.contains(c.id)) continue;
            if (!CAT_ALL.equals(selCat) && !CAT_FAV.equals(selCat) && !selCat.equals(c.cat)) continue;
            if (!query.isEmpty() && !c.name.contains(query)) continue;
            out.add(c);
        }
        // Skip rebuilding when nothing visible changed (same channels, same order, same
        // favourite states): avoids replacing stable cards under the user's finger.
        StringBuilder kb = new StringBuilder();
        for (Channel c : out) kb.append(c.id).append(favs.contains(c.id) ? '*' : '.').append(';');
        String key = kb.toString();
        if (grid.getAdapter() != null && key.equals(shownKey)) return;
        shownKey = key;
        ChannelAdapter ad = new ChannelAdapter(out, favs, new ChannelAdapter.Listener() {
            @Override public void onPlay(Channel c) {
                ArrayList<String> ids = new ArrayList<>();
                int idx = 0, k = 0;
                for (Channel ch : out) { ids.add(ch.id); if (ch == c) idx = k; k++; }
                Intent i = new Intent(MainActivity.this, PlayerActivity.class);
                i.putStringArrayListExtra("ids", ids);
                i.putExtra("pos", idx);
                startActivity(i);
            }
            @Override public void onToggleFav(Channel c) {
                FavStore.toggle(MainActivity.this, c.id);
                applyFilter();
            }
        });
        if (grid.getLayoutManager() == null) {
            int span = Math.max(2, getResources().getDisplayMetrics().widthPixels / dp(this, 170));
            grid.setLayoutManager(new GridLayoutManager(this, span));
        }
        grid.setAdapter(ad);
    }

    @Override protected void onResume() {
        super.onResume();
        if (grid.getAdapter() != null) applyFilter(); // refresh stars after returning from player
    }
}
