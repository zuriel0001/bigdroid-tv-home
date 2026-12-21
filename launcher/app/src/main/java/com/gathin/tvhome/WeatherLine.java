package com.gathin.tvhome;

import android.content.ContentResolver;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ProviderInfo;
import android.database.ContentObserver;
import android.database.Cursor;
import android.net.Uri;
import android.os.Handler;

import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;

/**
 * weather_line (config.xml): the weather now on one line under the clock, from an add-on such as Weather that
 * publishes it. The launcher only reads and stays offline; the add-on fetches. Contract: docs/modules.md.
 */
final class WeatherLine {
    static final String META = "com.gathin.tvhome.weather";
    /** A reading older than this is not shown: the TV was offline, or the add-on could not fetch. */
    static final long STALE_MS = 3 * 60 * 60_000L;
    /** While Home stays on screen it asks again this often, so the add-on can refresh a reading that aged. */
    static final long REREAD_MS = 15 * 60_000L;
    private static final String[] COLUMNS = {"temperature", "unit", "sky", "place", "updated_ms"};

    private final Context ctx;
    private final Uri uri;
    private final Handler main;
    private final Runnable onChange;
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final ContentObserver observer;
    private final Runnable reread = this::readAgainLater;
    private boolean watching;
    private Reading reading;

    /** One row from the add-on. */
    static final class Reading {
        final int temperature;
        final String unit;
        final String sky;
        final String place;
        final long updatedMs;

        Reading(int temperature, String unit, String sky, String place, long updatedMs) {
            this.temperature = temperature;
            this.unit = unit == null ? "" : unit.trim();
            this.sky = sky == null ? "" : sky.trim();
            this.place = place == null ? "" : place.trim();
            this.updatedMs = updatedMs;
        }
    }

    private WeatherLine(Context ctx, Uri uri, Handler main, Runnable onChange) {
        this.ctx = ctx;
        this.uri = uri;
        this.main = main;
        this.onChange = onChange;
        observer = new ContentObserver(main) {
            @Override
            public void onChange(boolean selfChange) {
                read();
            }
        };
    }

    /**
     * Null when the key is empty, the package is not installed, or it names no provider of its own in a
     * {@value #META} meta-data. Naming the package is the owner's opt-in.
     */
    static WeatherLine create(Context ctx, String pkg, Handler main, Runnable onChange) {
        if (pkg == null || pkg.trim().isEmpty()) return null;
        try {
            PackageManager pm = ctx.getPackageManager();
            ApplicationInfo info = pm.getApplicationInfo(pkg.trim(), PackageManager.GET_META_DATA);
            String authority = info.metaData == null ? null : info.metaData.getString(META);
            if (authority == null || authority.trim().isEmpty()) return null;
            // The provider must be the named package's own, not another app's that claims the authority.
            ProviderInfo provider = pm.resolveContentProvider(authority.trim(), 0);
            if (provider == null || !pkg.trim().equals(provider.packageName)) return null;
            Uri uri = new Uri.Builder().scheme(ContentResolver.SCHEME_CONTENT).authority(authority.trim()).appendPath("now").build();
            return new WeatherLine(ctx, uri, main, onChange);
        } catch (PackageManager.NameNotFoundException e) {
            return null;
        }
    }

    /** Home is on screen: read now, watch for changes, and ask again every {@link #REREAD_MS}. */
    void start() {
        if (!watching) {
            try {
                ctx.getContentResolver().registerContentObserver(uri, false, observer);
                watching = true;
            } catch (SecurityException e) {
                // The add-on's provider went away; the line keeps what it had.
            }
        }
        read();
        main.removeCallbacks(reread);
        main.postDelayed(reread, REREAD_MS);
    }

    /** Home is off screen: nothing runs until it is back. */
    void stop() {
        main.removeCallbacks(reread);
        if (watching) ctx.getContentResolver().unregisterContentObserver(observer);
        watching = false;
    }

    void shutdown() {
        stop();
        io.shutdownNow();
    }

    private void readAgainLater() {
        if (!watching) return;
        read();
        main.postDelayed(reread, REREAD_MS);
    }

    /** One query off the main thread (the provider lives in the add-on's process), then onChange on the main thread. */
    void read() {
        try {
            io.execute(() -> {
                Reading r = null;
                try (Cursor c = ctx.getContentResolver().query(uri, COLUMNS, null, null, null)) {
                    if (c != null && c.moveToFirst() && !c.isNull(0)) {
                        r = new Reading(c.getInt(0), c.getString(1), c.getString(2), c.getString(3), c.getLong(4));
                    }
                } catch (RuntimeException gone) {
                    // Uninstalled or crashed mid-query: keep what is on screen.
                    return;
                }
                Reading parsed = r;
                main.post(() -> {
                    reading = parsed;
                    onChange.run();
                });
            });
        } catch (RejectedExecutionException shutDown) {
            // Home is being destroyed.
        }
    }

    /** The line to show now, or null to hide it. */
    String line(long nowMs) {
        return format(reading, nowMs);
    }

    /** "31°C  Partly cloudy · Accra"; null with no reading or one older than {@link #STALE_MS}. */
    static String format(Reading r, long nowMs) {
        if (r == null || r.updatedMs <= 0 || nowMs - r.updatedMs > STALE_MS) return null;
        StringBuilder s = new StringBuilder(String.format(Locale.getDefault(), "%d°%s", r.temperature, r.unit));
        if (!r.sky.isEmpty()) s.append("  ").append(r.sky);
        if (!r.place.isEmpty()) s.append(" · ").append(r.place);
        return s.toString();
    }
}
