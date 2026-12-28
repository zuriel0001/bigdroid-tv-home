package com.gathin.tvhome;

import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.graphics.RenderEffect;
import android.graphics.Shader;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.service.dreams.DreamService;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.LinearInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextClock;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;

/**
 * Screensaver (poster_dream, config.xml): the posters of what was watched, from the TV's Watch Next list, one at a
 * time full screen with a slow zoom and a crossfade, the title small at the bottom left and the time at the bottom
 * right. poster_dream_apps limits it to some apps. A portrait poster stands sharp in the middle over a blurred, dimmed
 * copy of itself instead of being cropped and stretched. No posters: the clock screensaver instead. Offline: it shows
 * only what the apps already published.
 */
public class PosterDream extends DreamService {
    static final long SHOW_MS = 12_000;
    static final long FADE_MS = 1_500;
    private static final float ZOOM = 1.06f;

    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Runnable next = this::showNext;
    private ClockScene clockScene;
    private FrameLayout[] slides;
    private TextView title;
    private TextView subtitle;
    private View caption;
    private List<ContinueWatching.Item> items = Collections.emptyList();
    private int index = -1;
    private int front;
    private boolean running;

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(LauncherLocale.wrap(base));
    }

    @Override
    public void onAttachedToWindow() {
        super.onAttachedToWindow();
        setInteractive(false);   // any key wakes the TV back to where it was
        setFullscreen(true);
        setScreenBright(true);
    }

    @Override
    public void onDreamingStarted() {
        super.onDreamingStarted();
        if (!getResources().getBoolean(R.bool.poster_dream)) {
            finish();   // switched off since it was chosen: the manifest keeps it disabled after the next install
            return;
        }
        running = true;
        Set<String> apps = new HashSet<>(Arrays.asList(getResources().getStringArray(R.array.poster_dream_apps)));
        try {
            io.execute(() -> {
                List<ContinueWatching.Item> found = ContinueWatching.withPosters(this, apps);
                main.post(() -> begin(found));
            });
        } catch (RejectedExecutionException gone) {
            // Detached already.
        }
    }

    private void begin(List<ContinueWatching.Item> found) {
        if (!running) return;
        if (found.isEmpty()) {
            // Nothing watched with a poster: the clock, as ClockDream.
            setContentView(R.layout.dream_clock);
            ClockFormat.apply(getWindow().getDecorView(), Config.load(this).clockFormat);
            clockScene = new ClockScene(getWindow().getDecorView());
            clockScene.useHomeWallpaper(this);
            clockScene.start();
            return;
        }
        items = new ArrayList<>(found);
        Collections.shuffle(items);
        setContentView(buildViews());
        showNext();
    }

    private View buildViews() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        slides = new FrameLayout[] {slide(), slide()};
        for (FrameLayout s : slides) root.addView(s, match());

        // The bottom third darkens, only behind the caption and the time.
        View shade = new View(this);
        shade.setBackground(new GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP,
                new int[] {0xB3000000, 0x40000000, 0x00000000}));
        root.addView(shade, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(300), Gravity.BOTTOM));

        LinearLayout text = new LinearLayout(this);
        text.setOrientation(LinearLayout.VERTICAL);
        title = label(30, 0xEBFFFFFF, R.font.outfit_medium);
        subtitle = label(18, 0xA6FFFFFF, R.font.outfit_regular);
        // WRAP_CONTENT, not the column's default MATCH_PARENT: a TextView of set width does not ask to be measured again
        // for a new text, so each title was cut to the width of the one before it.
        for (TextView line : new TextView[] {title, subtitle}) {
            text.addView(line, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        caption = text;
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.START);
        lp.setMargins(dp(64), 0, dp(184), dp(52));   // up to the clock ("12:36 PM" at its own margin) and a gap
        root.addView(text, lp);

        TextClock clock = new TextClock(this);
        clock.setFormat12Hour("h:mm a");
        clock.setFormat24Hour("HH:mm");
        ClockFormat.apply(clock, Config.load(this).clockFormat);
        clock.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        clock.setTextColor(0xA6FFFFFF);
        clock.setTypeface(getResources().getFont(R.font.outfit_regular));
        clock.setLetterSpacing(0.04f);
        FrameLayout.LayoutParams cp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.END);
        cp.setMargins(0, 0, dp(64), dp(56));
        root.addView(clock, cp);
        for (View v : new View[] {shade, text, clock}) v.setTranslationZ(2f);
        return root;
    }

    /** One slide: a blurred, dimmed fill behind (portrait posters only) and the picture itself. */
    private FrameLayout slide() {
        FrameLayout s = new FrameLayout(this);
        s.setAlpha(0f);
        ImageView fill = new ImageView(this);
        fill.setScaleType(ImageView.ScaleType.CENTER_CROP);
        fill.setColorFilter(Color.rgb(90, 90, 90), PorterDuff.Mode.MULTIPLY);
        if (Build.VERSION.SDK_INT >= 31) {
            fill.setRenderEffect(RenderEffect.createBlurEffect(dp(40), dp(40), Shader.TileMode.CLAMP));
        }
        ImageView picture = new ImageView(this);
        s.addView(fill, match());
        s.addView(picture, match());
        return s;
    }

    private void showNext() {
        if (!running || items.isEmpty()) return;
        index = (index + 1) % items.size();
        if (index == 0 && items.size() > 2) Collections.shuffle(items);
        ContinueWatching.Item item = items.get(index);
        try {
            io.execute(() -> {
                Bitmap b = ContinueWatching.loadBackdrop(this, item, true);
                main.post(() -> {
                    if (!running) return;
                    if (b == null) {
                        // Unreadable poster: try the next one soon, not after a whole turn.
                        main.postDelayed(next, 500);
                        return;
                    }
                    show(item, b);
                });
            });
        } catch (RejectedExecutionException gone) {
            // Detached.
        }
    }

    private void show(ContinueWatching.Item item, Bitmap b) {
        FrameLayout out = slides[front];
        front = 1 - front;
        FrameLayout in = slides[front];
        ImageView fill = (ImageView) in.getChildAt(0);
        ImageView picture = (ImageView) in.getChildAt(1);
        boolean portrait = isPortrait(b.getWidth(), b.getHeight());
        picture.setScaleType(portrait ? ImageView.ScaleType.FIT_CENTER : ImageView.ScaleType.CENTER_CROP);
        picture.setImageBitmap(b);
        fill.setImageBitmap(portrait ? b : null);
        fill.setVisibility(portrait ? View.VISIBLE : View.GONE);

        // Slow zoom, towards a different corner each time, so nothing sits still on the panel.
        in.animate().cancel();
        in.setScaleX(1f);
        in.setScaleY(1f);
        in.setPivotX((index % 2 == 0 ? 0.3f : 0.7f) * Math.max(1, in.getWidth()));
        in.setPivotY((index % 3 == 0 ? 0.35f : 0.65f) * Math.max(1, in.getHeight()));
        // The incoming slide draws over the outgoing one; the shade, caption and time (Z 2) over both.
        in.setTranslationZ(1f);
        out.setTranslationZ(0f);
        in.animate().alpha(1f).setDuration(FADE_MS).start();
        in.animate().scaleX(ZOOM).scaleY(ZOOM).setDuration(SHOW_MS + FADE_MS)
                .setInterpolator(new LinearInterpolator()).start();
        out.animate().alpha(0f).setDuration(FADE_MS).withEndAction(() -> {
            ((ImageView) out.getChildAt(1)).setImageDrawable(null);
            ((ImageView) out.getChildAt(0)).setImageDrawable(null);
        }).start();

        caption.animate().alpha(0f).setDuration(FADE_MS / 2).withEndAction(() -> {
            title.setText(item.title);
            subtitle.setText(item.subtitle == null ? "" : item.subtitle);
            subtitle.setVisibility(item.subtitle == null || item.subtitle.isEmpty() ? View.GONE : View.VISIBLE);
            caption.animate().alpha(1f).setDuration(FADE_MS / 2).start();
        }).start();
        main.removeCallbacks(next);
        main.postDelayed(next, SHOW_MS);
    }

    /** Taller than wide (a one-sheet): shown whole over its own blurred fill rather than cropped. */
    static boolean isPortrait(int width, int height) {
        return height > width;
    }

    @Override
    public void onDreamingStopped() {
        stopAll();
        super.onDreamingStopped();
    }

    @Override
    public void onDetachedFromWindow() {
        stopAll();
        io.shutdownNow();
        super.onDetachedFromWindow();
    }

    private void stopAll() {
        running = false;
        main.removeCallbacksAndMessages(null);
        if (clockScene != null) clockScene.stop();
    }

    private TextView label(int sp, int colour, int font) {
        TextView t = new TextView(this);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(colour);
        t.setTypeface(getResources().getFont(font));
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        t.setShadowLayer(dp(6), 0, 0, 0x99000000);
        return t;
    }

    private static FrameLayout.LayoutParams match() {
        return new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
