package net.sudannet.tv;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.recyclerview.widget.RecyclerView;
import java.util.List;

public class ChannelAdapter extends RecyclerView.Adapter<ChannelAdapter.VH> {
    public interface Listener { void onPlay(Channel c); void onToggleFav(Channel c); }

    private final List<Channel> items;
    private final Listener listener;
    private final java.util.Set<String> favs;

    public ChannelAdapter(List<Channel> items, java.util.Set<String> favs, Listener l) {
        this.items = items; this.favs = favs; this.listener = l;
    }

    static class VH extends RecyclerView.ViewHolder {
        ImageView logo; TextView letter, name, sub, star;
        VH(View v, ImageView logo, TextView letter, TextView name, TextView sub, TextView star) {
            super(v); this.logo = logo; this.letter = letter; this.name = name; this.sub = sub; this.star = star;
        }
    }

    private static int dp(Context c, float v) { return (int) (v * c.getResources().getDisplayMetrics().density + 0.5f); }

    @Override public VH onCreateViewHolder(ViewGroup parent, int viewType) {
        Context ctx = parent.getContext();
        FrameLayout card = new FrameLayout(ctx);
        RecyclerView.LayoutParams lp = new RecyclerView.LayoutParams(
            RecyclerView.LayoutParams.MATCH_PARENT, RecyclerView.LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(ctx, 5), dp(ctx, 5), dp(ctx, 5), dp(ctx, 5));
        card.setLayoutParams(lp);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#17293E"));
        bg.setCornerRadius(dp(ctx, 12));
        card.setBackground(bg);
        card.setForeground(ctx.obtainStyledAttributes(new int[]{android.R.attr.selectableItemBackground}).getDrawable(0));

        FrameLayout logoBox = new FrameLayout(ctx);
        FrameLayout.LayoutParams lbp = new FrameLayout.LayoutParams(dp(ctx, 72), dp(ctx, 72), Gravity.CENTER_HORIZONTAL);
        lbp.topMargin = dp(ctx, 14);
        logoBox.setLayoutParams(lbp);
        GradientDrawable lbg = new GradientDrawable();
        lbg.setColor(Color.parseColor("#0E1B2A"));
        lbg.setCornerRadius(dp(ctx, 36));
        logoBox.setBackground(lbg);

        TextView letter = new TextView(ctx);
        letter.setTextColor(Color.parseColor("#7FB2E5"));
        letter.setTextSize(26);
        letter.setGravity(Gravity.CENTER);
        logoBox.addView(letter, new FrameLayout.LayoutParams(-1, -1));

        ImageView logo = new ImageView(ctx);
        logo.setScaleType(ImageView.ScaleType.FIT_CENTER);
        int pad = dp(ctx, 10);
        FrameLayout.LayoutParams lip = new FrameLayout.LayoutParams(-1, -1);
        logo.setPadding(pad, pad, pad, pad);
        logoBox.addView(logo, lip);
        card.addView(logoBox);

        TextView name = new TextView(ctx);
        name.setTextColor(Color.WHITE);
        name.setTextSize(13);
        name.setGravity(Gravity.CENTER);
        name.setMaxLines(1);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        FrameLayout.LayoutParams np = new FrameLayout.LayoutParams(-1, -2, Gravity.TOP);
        np.topMargin = dp(ctx, 92);
        np.leftMargin = dp(ctx, 8); np.rightMargin = dp(ctx, 8);
        card.addView(name, np);

        TextView sub = new TextView(ctx);
        sub.setTextColor(Color.parseColor("#8FA8C4"));
        sub.setTextSize(11);
        sub.setGravity(Gravity.CENTER);
        sub.setMaxLines(1);
        sub.setEllipsize(android.text.TextUtils.TruncateAt.END);
        FrameLayout.LayoutParams sp = new FrameLayout.LayoutParams(-1, -2, Gravity.TOP);
        sp.topMargin = dp(ctx, 112);
        sp.leftMargin = dp(ctx, 8); sp.rightMargin = dp(ctx, 8);
        card.addView(sub, sp);

        TextView star = new TextView(ctx);
        star.setTextSize(18);
        star.setPadding(dp(ctx, 8), dp(ctx, 4), dp(ctx, 8), dp(ctx, 4));
        FrameLayout.LayoutParams stp = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.START);
        card.addView(star, stp);

        card.setMinimumHeight(dp(ctx, 140));
        return new VH(card, logo, letter, name, sub, star);
    }

    @Override public void onBindViewHolder(VH h, int pos) {
        Channel c = items.get(pos);
        h.name.setText(c.name);
        h.sub.setText(c.country == null || c.country.isEmpty() ? c.cat : c.country + " · " + (c.hd ? "HD" : c.cat));
        h.letter.setText(c.name.isEmpty() ? "؟" : c.name.substring(0, 1));
        LogoLoader.into(h.logo, c.logo);
        boolean fav = favs.contains(c.id);
        h.star.setText(fav ? "★" : "☆");
        h.star.setTextColor(fav ? Color.parseColor("#FFC84A") : Color.parseColor("#5E7A9A"));
        h.itemView.setOnClickListener(v -> listener.onPlay(c));
        h.star.setOnClickListener(v -> listener.onToggleFav(c));
    }

    @Override public int getItemCount() { return items.size(); }
}
