package com.gathin.tvhome;

import android.content.ContentResolver;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ProviderInfo;
import android.database.ContentObserver;
import android.database.Cursor;
import android.net.Uri;
import android.os.Handler;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;

/**
 * sport_matches (config.xml): the day's top matches while a sport app's tile has focus, from an add-on such as Game Day.
 * The apps are those of sport_matches_apps, and the owner's own choice in a tile's hold-OK menu goes before that list.
 * The launcher only reads what the add-on publishes and stays offline. Contract: docs/modules.md.
 */
final class SportMatches {
    static final String META = "com.gathin.tvhome.matches";
    /** Rows above the dock; the add-on may hand more, which move up as matches end. */
    static final int SHOWN = 3;
    /** The owner's choices from the hold-OK menu: a package, and whether its tile shows the matches. */
    private static final String PREFS = "sport_matches";
    private static final String[] COLUMNS = {"title", "competition", "start_ms", "end_ms"};

    /** One row from the add-on. */
    static final class Match {
        final String title;
        final String competition;
        final long startMs;
        final long endMs;

        Match(String title, String competition, long startMs, long endMs) {
            this.title = title;
            this.competition = competition == null ? "" : competition.trim();
            this.startMs = startMs;
            this.endMs = endMs;
        }

        boolean live(long nowMs) {
            return nowMs >= startMs && nowMs < endMs;
        }
    }

    private final Context ctx;
    private final Uri uri;
    private final Handler main;
    private final Runnable onChange;
    private final Set<String> apps;
    private final SharedPreferences choices;
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final ContentObserver observer;
    private boolean watching;
    /** The biggest first, as the add-on ranks them. */
    private List<Match> matches = Collections.emptyList();

    private SportMatches(Context ctx, Uri uri, String[] apps, Handler main, Runnable onChange) {
        this.ctx = ctx;
        this.uri = uri;
        this.apps = new HashSet<>(Arrays.asList(apps));
        choices = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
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
    static SportMatches create(Context ctx, String pkg, String[] apps, Handler main, Runnable onChange) {
        if (pkg == null || pkg.trim().isEmpty()) return null;
        try {
            PackageManager pm = ctx.getPackageManager();
            ApplicationInfo info = pm.getApplicationInfo(pkg.trim(), PackageManager.GET_META_DATA);
            String authority = info.metaData == null ? null : info.metaData.getString(META);
            if (authority == null || authority.trim().isEmpty()) return null;
            // The provider must be the named package's own, not another app's that claims the authority.
            ProviderInfo provider = pm.resolveContentProvider(authority.trim(), 0);
            if (provider == null || !pkg.trim().equals(provider.packageName)) return null;
            Uri uri = new Uri.Builder().scheme(ContentResolver.SCHEME_CONTENT).authority(authority.trim()).appendPath("matches").build();
            return new SportMatches(ctx, uri, apps, main, onChange);
        } catch (PackageManager.NameNotFoundException e) {
            return null;
        }
    }

    /** Home is on screen: read now and watch for changes. */
    void start() {
        if (!watching) {
            try {
                ctx.getContentResolver().registerContentObserver(uri, false, observer);
                watching = true;
            } catch (SecurityException e) {
                // The add-on's provider went away; the list keeps what it had.
            }
        }
        read();
    }

    /** Home is off screen: nothing runs until it is back. */
    void stop() {
        if (watching) ctx.getContentResolver().unregisterContentObserver(observer);
        watching = false;
    }

    void shutdown() {
        stop();
        io.shutdownNow();
    }

    /** One query off the main thread (the provider lives in the add-on's process), then onChange on the main thread. */
    void read() {
        try {
            io.execute(() -> {
                List<Match> rows = new ArrayList<>();
                try (Cursor c = ctx.getContentResolver().query(uri, COLUMNS, null, null, null)) {
                    while (c != null && c.moveToNext()) {
                        String title = c.getString(0);
                        long start = c.getLong(2);
                        long end = c.getLong(3);
                        if (title != null && !title.trim().isEmpty() && start > 0 && end > start) {
                            rows.add(new Match(title.trim(), c.getString(1), start, end));
                        }
                    }
                } catch (RuntimeException gone) {
                    // Uninstalled or crashed mid-query: keep what is on screen.
                    return;
                }
                main.post(() -> {
                    matches = rows;
                    onChange.run();
                });
            });
        } catch (RejectedExecutionException shutDown) {
            // Home is being destroyed.
        }
    }

    boolean isFor(String pkg) {
        return pkg != null && wanted(choices.getAll(), apps, pkg);
    }

    /** Hold OK on a tile, Show matches or Hide matches: kept for that app from now on. */
    void show(String pkg, boolean on) {
        choices.edit().putBoolean(pkg, on).apply();
    }

    static boolean wanted(Map<String, ?> choices, Set<String> apps, String pkg) {
        Object choice = choices.get(pkg);
        return choice instanceof Boolean ? (Boolean) choice : apps.contains(pkg);
    }

    /** The matches not over yet, the biggest first. */
    List<Match> left(long nowMs) {
        return left(matches, nowMs);
    }

    /** A match ended since the last read, so the add-on may have the next day's by now. */
    boolean stale(long nowMs) {
        return left(nowMs).size() < matches.size();
    }

    static List<Match> left(List<Match> matches, long nowMs) {
        List<Match> out = new ArrayList<>();
        for (Match m : matches) if (m.endMs > nowMs) out.add(m);
        return out;
    }

    /** The {@link #SHOWN} biggest, in the order they kick off. */
    static List<Match> rows(List<Match> left) {
        List<Match> out = new ArrayList<>(left.subList(0, Math.min(SHOWN, left.size())));
        out.sort(Comparator.comparingLong(m -> m.startMs));
        return out;
    }

    /** Days from today to the kickoff; 0 for one already on, even when it started before midnight. */
    static long daysAhead(long startMs, long nowMs, ZoneId zone) {
        LocalDate today = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate();
        LocalDate day = Instant.ofEpochMilli(Math.max(startMs, nowMs)).atZone(zone).toLocalDate();
        return ChronoUnit.DAYS.between(today, day);
    }

    /** "Today", "Tomorrow" (the caller's words), or "Saturday 2 January" in the clock's date order. */
    static String day(long startMs, long nowMs, String today, String tomorrow, String datePattern, Locale locale, ZoneId zone) {
        long days = daysAhead(startMs, nowMs, zone);
        if (days <= 0) return today;
        if (days == 1) return tomorrow;
        DateTimeFormatter f;
        try {
            f = DateTimeFormatter.ofPattern(datePattern, locale);
        } catch (IllegalArgumentException badPattern) {
            f = DateTimeFormatter.ofPattern("EEEE d MMMM", locale);
        }
        return f.withZone(zone).format(Instant.ofEpochMilli(startMs));
    }

    static String time(long startMs, boolean is24, Locale locale, ZoneId zone) {
        return DateTimeFormatter.ofPattern(is24 ? "HH:mm" : "h:mm a", locale).withZone(zone).format(Instant.ofEpochMilli(startMs));
    }
}
