package com.gathin.tvhome;

import android.annotation.SuppressLint;
import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.util.Log;

/**
 * hotspot_stays_on (config.xml, off by default): a hotspot that was switched on stays on until it is switched off by
 * hand, also while the TV sleeps. Android's data saver, which some firmware turns on half an hour into standby, stops
 * every hotspot; Home hears that and starts it again. While the hotspot is wanted Home also keeps the box from
 * suspending, as nothing could be shared then. Home has to be on the battery optimisation exception list for that to
 * hold in deep standby (docs/modules.md). Main thread only.
 */
final class HotspotKeeper {
    private static final String TAG = "TvHomeHotspot";

    /** The first tries come quickly; a box that keeps refusing is then asked every few minutes. */
    private static final int QUICK_TRIES = 7;
    private static final long FIRST_MS = 1_000;
    private static final long QUICK_MS = 10_000;
    private static final long SLOW_MS = 5 * 60_000;
    /** A hotspot that ran this long was fine: the next stop is answered quickly again. */
    private static final long SETTLED_MS = 60_000;
    /** An answer to a start that never comes must not block the next try. */
    private static final long ANSWER_MS = 30_000;

    private static final long LOOK_MS = 10 * 60_000;

    private static Handler main;
    private static Context app;
    private static PowerManager.WakeLock awake;
    private static Runnable next;
    private static int tries;
    private static long askedAt;
    private static long startedAt;

    private HotspotKeeper() {
    }

    /** Looks after the hotspot from now on; safe to call again and again. */
    static void keep(Context context) {
        if (app == null) {
            app = context.getApplicationContext();
            main = new Handler(Looper.getMainLooper());
            IntentFilter changes = new IntentFilter(Hotspot.STATE);
            BroadcastReceiver receiver = new BroadcastReceiver() {
                @Override public void onReceive(Context c, Intent i) {
                    check();
                }
            };
            // Only Android may send this one, but it comes from its network process, which counts as another app.
            if (Build.VERSION.SDK_INT >= 33) app.registerReceiver(receiver, changes, Context.RECEIVER_EXPORTED);
            else app.registerReceiver(receiver, changes);
        }
        Hotspot.noteFirst(app);
        check();
    }

    /** The owner switched it on or off, or Android reports a change. */
    static void check() {
        if (app == null) return;
        boolean wanted = Hotspot.leftOn(app);
        stayAwake(wanted);
        lookAgain(wanted);
        if (!wanted || Hotspot.isOn(app)) {
            if (next != null) main.removeCallbacks(next);
            next = null;
            if (!wanted) tries = 0;
            return;
        }
        if (next != null) return;
        long now = SystemClock.elapsedRealtime();
        if (startedAt != 0 && now - startedAt > SETTLED_MS) tries = 0;
        startedAt = 0;
        next = HotspotKeeper::attempt;
        main.postDelayed(next, delay(tries));
    }

    static long delay(int tries) {
        if (tries == 0) return FIRST_MS;
        return tries < QUICK_TRIES ? QUICK_MS : SLOW_MS;
    }

    private static void attempt() {
        next = null;
        if (!Hotspot.leftOn(app) || Hotspot.isOn(app)) {
            check();
            return;
        }
        long now = SystemClock.elapsedRealtime();
        if (askedAt != 0 && now - askedAt < ANSWER_MS) {
            next = HotspotKeeper::attempt;
            main.postDelayed(next, QUICK_MS);
            return;
        }
        tries++;
        askedAt = now;
        Hotspot.request(app, started -> {
            askedAt = 0;
            Log.i(TAG, started ? "hotspot started again" : "hotspot did not start, try " + tries);
            if (!started) {
                check();
                return;
            }
            startedAt = SystemClock.elapsedRealtime();
            // Switched off by hand while it was starting: that choice stands.
            if (!Hotspot.leftOn(app)) Hotspot.stop(app);
        });
    }

    /** Android may close Home while a film plays: an alarm brings it back to look, also in deep standby. */
    private static void lookAgain(boolean wanted) {
        AlarmManager alarms = app.getSystemService(AlarmManager.class);
        if (alarms == null) return;
        PendingIntent look = PendingIntent.getBroadcast(app, 0, new Intent(app, HotspotCheck.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        if (wanted) {
            alarms.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, SystemClock.elapsedRealtime() + LOOK_MS, look);
        } else {
            alarms.cancel(look);
        }
    }

    /** Held for as long as the owner wants the hotspot, so without a time limit. */
    @SuppressLint("WakelockTimeout")
    private static void stayAwake(boolean wanted) {
        if (awake == null) {
            if (!wanted) return;
            PowerManager power = app.getSystemService(PowerManager.class);
            if (power == null) return;
            awake = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "tvhome:hotspot");
            awake.setReferenceCounted(false);
        }
        if (wanted && !awake.isHeld()) awake.acquire();
        else if (!wanted && awake.isHeld()) awake.release();
    }
}
