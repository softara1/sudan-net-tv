package net.sudannet.tv;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.pm.ActivityInfo;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.ui.PlayerView;
import java.util.ArrayList;
import java.util.List;

public class PlayerActivity extends Activity {
    private ExoPlayer player;
    private PlayerView playerView;
    private TextView titleView, errView;
    private FrameLayout errBox;
    private TextView favBtn;
    private List<String> ids = new ArrayList<>();
    private boolean fullscreen = false;

    private static int dp(android.content.Context c, float v) {
        return (int) (v * c.getResources().getDisplayMetrics().density + 0.5f);
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setStatusBarColor(Color.BLACK);
        getWindow().getDecorView().setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        ids = getIntent().getStringArrayListExtra("ids");
        int pos = getIntent().getIntExtra("pos", 0);
        if (ids == null || ids.isEmpty()) { finish(); return; }

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);

        playerView = new PlayerView(this);
        playerView.setUseController(true);
        playerView.setControllerShowTimeoutMs(4000);
        root.addView(playerView, new FrameLayout.LayoutParams(-1, -1));

        // Top overlay bar
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(this, 6), dp(this, 6), dp(this, 6), dp(this, 6));
        GradientDrawable barBg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{0xB3000000, 0x00000000});
        bar.setBackground(barBg);

        TextView back = btn("→");
        bar.addView(back);
        titleView = new TextView(this);
        titleView.setTextColor(Color.WHITE);
        titleView.setTextSize(15);
        titleView.setMaxLines(1);
        titleView.setEllipsize(android.text.TextUtils.TruncateAt.END);
        titleView.setPadding(dp(this, 8), 0, dp(this, 8), 0);
        bar.addView(titleView, new LinearLayout.LayoutParams(0, -2, 1f));
        favBtn = btn("☆");
        bar.addView(favBtn);
        TextView prev = btn("|◀◀");
        TextView next = btn("▶▶|");
        bar.addView(prev);
        bar.addView(next);
        TextView fs = btn("⛶");
        bar.addView(fs);
        FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(-1, -2, Gravity.TOP);
        root.addView(bar, bp);

        // Error overlay
        errBox = new FrameLayout(this);
        errBox.setBackgroundColor(0xCC0B1522);
        LinearLayout errIn = new LinearLayout(this);
        errIn.setOrientation(LinearLayout.VERTICAL);
        errIn.setGravity(Gravity.CENTER);
        errView = new TextView(this);
        errView.setTextColor(Color.WHITE);
        errView.setTextSize(14);
        errView.setGravity(Gravity.CENTER);
        errIn.addView(errView);
        TextView retry = btn("إعادة المحاولة");
        retry.setTextSize(15);
        errIn.addView(retry);
        errBox.addView(errIn, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        errBox.setVisibility(View.GONE);
        root.addView(errBox, new FrameLayout.LayoutParams(-1, -1));

        setContentView(root);

        DefaultHttpDataSource.Factory http = new DefaultHttpDataSource.Factory()
            .setUserAgent("Mozilla/5.0 (Linux; Android) SudanNetTV/0.1")
            .setConnectTimeoutMs(10000)
            .setReadTimeoutMs(15000);
        player = new ExoPlayer.Builder(this)
            .setMediaSourceFactory(new DefaultMediaSourceFactory(this).setDataSourceFactory(http))
            .build();
        playerView.setPlayer(player);

        List<MediaItem> items = new ArrayList<>();
        for (String id : ids) {
            Channel c = DataLoader.byId(id);
            if (c != null) items.add(new MediaItem.Builder().setMediaId(id).setUri(c.src).build());
        }
        player.setMediaItems(items, pos, 0);
        player.setPlayWhenReady(true);
        player.prepare();

        player.addListener(new Player.Listener() {
            @Override public void onMediaItemTransition(MediaItem item, int reason) { updateTitle(); updateFav(); errBox.setVisibility(View.GONE); }
            @Override public void onPlayerError(PlaybackException error) {
                errView.setText("تعذر تشغيل القناة الآن");
                errBox.setVisibility(View.VISIBLE);
            }
        });

        updateTitle();
        updateFav();

        back.setOnClickListener(v -> finish());
        prev.setOnClickListener(v -> { if (player.hasPreviousMediaItem()) player.seekToPreviousMediaItem(); });
        next.setOnClickListener(v -> { if (player.hasNextMediaItem()) player.seekToNextMediaItem(); });
        favBtn.setOnClickListener(v -> {
            Channel c = current();
            if (c != null) { FavStore.toggle(this, c.id); updateFav(); }
        });
        retry.setOnClickListener(v -> { errBox.setVisibility(View.GONE); player.prepare(); player.play(); });
        fs.setOnClickListener(v -> toggleFullscreen());
    }

    private TextView btn(String t) {
        TextView v = new TextView(this);
        v.setText(t);
        v.setTextColor(Color.WHITE);
        v.setTextSize(18);
        v.setGravity(Gravity.CENTER);
        v.setPadding(dp(this, 10), dp(this, 6), dp(this, 10), dp(this, 6));
        return v;
    }

    private Channel current() {
        MediaItem mi = player.getCurrentMediaItem();
        return mi == null ? null : DataLoader.byId(mi.mediaId);
    }

    private void updateTitle() {
        Channel c = current();
        titleView.setText(c == null ? "" : c.name + (c.country.isEmpty() ? "" : " · " + c.country));
    }

    private void updateFav() {
        Channel c = current();
        boolean fav = c != null && FavStore.isFav(this, c.id);
        favBtn.setText(fav ? "★" : "☆");
        favBtn.setTextColor(fav ? Color.parseColor("#FFC84A") : Color.WHITE);
    }

    @SuppressLint("SourceLockedOrientationActivity")
    private void toggleFullscreen() {
        fullscreen = !fullscreen;
        if (fullscreen) {
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
            getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        } else {
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
            getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_VISIBLE);
        }
    }

    @Override protected void onStop() {
        super.onStop();
        if (player != null) { player.release(); player = null; }
    }
}
