package com.gathin.tvhome;

import android.Manifest;
import android.content.ComponentName;
import android.content.ContentResolver;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.ContentObserver;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.Log;

import java.util.ArrayList;
import java.util.List;

/**
 * Keeps MovieBoxReader on the enabled accessibility list while MovieBox is open, and off it the rest of the time.
 *
 * Allwinner firmware with Netflix's helper (com.android.nfx; seen on XH728, Android 14) empties the whole list each time
 * another activity takes the focus (DisplayContent.enableNfxAccessibility), so a service switched on in Settings is gone
 * a moment later. From the press that opens MovieBox until Home is back, an emptied list gets this one entry again.
 * Needs WRITE_SECURE_SETTINGS (pm grant); without it nothing here runs and the reader is whatever Settings says.
 */
final class MovieBoxKeeper {
    private static final String TAG = "TvHomeMovieBox";
    /** The firmware writes its two settings one after the other, and this is also the fastest it is answered. */
    private static final long SETTLE_MS = 500;

    private static Handler main;
    private static Context app;
    private static ContentObserver observer;
    private static final Runnable PUT_BACK = () -> {
        if (app != null) write(app, true);
    };

    private MovieBoxKeeper() {
    }

    /** Home opened this app. Main thread. */
    static void opened(Context context, String pkg) {
        if (!MovieBoxHistory.PKG.equals(pkg) || !MovieBoxHistory.enabled(context) || !allowed(context)) return;
        if (observer == null) {
            main = new Handler(Looper.getMainLooper());
            app = context.getApplicationContext();
            observer = new ContentObserver(main) {
                @Override
                public void onChange(boolean selfChange) {
                    putBackSoon();
                }
            };
            app.getContentResolver().registerContentObserver(
                    Settings.Secure.getUriFor(Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES), false, observer);
        }
        putBackSoon();
    }

    /** MovieBox is no longer in front. Main thread. */
    static void closed() {
        if (observer == null) return;
        main.removeCallbacks(PUT_BACK);
        app.getContentResolver().unregisterContentObserver(observer);
        observer = null;
        write(app, false);
        app = null;
    }

    private static void putBackSoon() {
        main.removeCallbacks(PUT_BACK);
        main.postDelayed(PUT_BACK, SETTLE_MS);
    }

    private static boolean allowed(Context context) {
        return context.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED;
    }

    private static void write(Context context, boolean on) {
        try {
            ContentResolver cr = context.getContentResolver();
            String now = Settings.Secure.getString(cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
            String next = list(now, new ComponentName(context, MovieBoxReader.class).flattenToShortString(),
                    new ComponentName(context, MovieBoxReader.class).flattenToString(), on);
            if (!next.equals(now == null ? "" : now)) {
                Settings.Secure.putString(cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, next);
            }
            if (on) Settings.Secure.putInt(cr, Settings.Secure.ACCESSIBILITY_ENABLED, 1);
            else if (next.isEmpty()) Settings.Secure.putInt(cr, Settings.Secure.ACCESSIBILITY_ENABLED, 0);
        } catch (RuntimeException e) {
            Log.w(TAG, "accessibility list not changed: " + e);
        }
    }

    /** The list with or without this service; every other entry stays as it is. */
    static String list(String now, String shortName, String longName, boolean on) {
        List<String> entries = new ArrayList<>();
        if (now != null && !now.equals("null")) {
            for (String entry : now.split(":")) {
                if (!entry.isEmpty() && !entry.equals(shortName) && !entry.equals(longName)) entries.add(entry);
            }
        }
        if (on) entries.add(shortName);
        return String.join(":", entries);
    }
}
