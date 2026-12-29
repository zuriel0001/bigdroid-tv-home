package com.gathin.tvhome;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;

import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.function.Consumer;

/**
 * hotspot_menu (config.xml): the box's own Wi-Fi hotspot, switched from the network button. Some boxes can share their
 * connection but hide the page for it in Settings. Android lets an app holding "Modify system settings" start and stop
 * it. The name and password stay Android's: Home can neither read nor change them.
 */
final class Hotspot {
    /** TetheringManager.TETHERING_WIFI and the broadcast Android keeps with what is being shared now. */
    private static final int WIFI = 0;
    static final String STATE = "android.net.conn.TETHER_STATE_CHANGED";
    private static final String SHARED = "tetherArray";

    /** What the owner left it at, and the start of the TV (BOOT_COUNT) that was noted for. */
    private static final String PREFS = "hotspot";
    private static final String LEFT_ON = "left_on";
    private static final String BOOT = "boot";
    /** Right after a start Wi-Fi may not be up yet: try for about a minute. */
    private static final int TRIES = 7;
    private static final long RETRY_MS = 10_000;
    private static boolean returning;

    private Hotspot() {
    }

    /** Android forgets the hotspot at a restart. Home puts it back once per start, only when it had been left on. */
    static void comeBack(Context app) {
        if (isOn(app)) {
            note(app, true);
            return;
        }
        if (returning || !shouldReturn(app)) return;
        returning = true;
        attempt(app, TRIES);
    }

    private static void attempt(Context app, int left) {
        // Switched by hand while waiting: that choice stands.
        if (isOn(app) || !shouldReturn(app)) {
            returning = false;
            return;
        }
        start(app, started -> {
            if (started || left <= 1) returning = false;
            else new Handler(Looper.getMainLooper()).postDelayed(() -> attempt(app, left - 1), RETRY_MS);
        });
    }

    private static boolean shouldReturn(Context ctx) {
        SharedPreferences p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        return shouldReturn(p.getBoolean(LEFT_ON, false), p.getInt(BOOT, -1), OpenOnStart.boot(ctx));
    }

    static boolean shouldReturn(boolean leftOn, int notedBoot, int boot) {
        return leftOn && boot != -1 && boot != notedBoot;
    }

    private static void note(Context ctx, boolean on) {
        SharedPreferences p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        int boot = OpenOnStart.boot(ctx);
        if (p.contains(LEFT_ON) && p.getBoolean(LEFT_ON, false) == on && p.getInt(BOOT, -1) == boot) return;
        p.edit().putBoolean(LEFT_ON, on).putInt(BOOT, boot).apply();
    }

    /** Whether the owner's last choice was on. */
    static boolean leftOn(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(LEFT_ON, false);
    }

    /** A hotspot found running before any choice was noted counts as switched on. */
    static void noteFirst(Context ctx) {
        if (!ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).contains(LEFT_ON) && isOn(ctx)) note(ctx, true);
    }

    static boolean isOn(Context ctx) {
        Intent now = ctx.registerReceiver(null, new IntentFilter(STATE));
        return now != null && sharesWifi(now.getStringArrayListExtra(SHARED));
    }

    /** Whether a Wi-Fi interface is among the shared ones; USB and Bluetooth sharing are not the hotspot. */
    static boolean sharesWifi(List<String> shared) {
        if (shared == null) return false;
        for (String name : shared) {
            if (name != null && (name.startsWith("wlan") || name.startsWith("ap") || name.startsWith("swlan"))) return true;
        }
        return false;
    }

    /** Starts the hotspot and notes that it was left on; done gets true once it runs, false when the box refuses. */
    static void start(Context ctx, Consumer<Boolean> done) {
        request(ctx, started -> {
            if (started) note(ctx, true);
            done.accept(started);
        });
    }

    /** Asks Android for the hotspot without noting anything. */
    @SuppressLint({"PrivateApi", "WrongConstant"})
    static void request(Context ctx, Consumer<Boolean> done) {
        try {
            if (!Settings.System.canWrite(ctx)) {
                done.accept(false);
                return;
            }
            Executor main = new Handler(Looper.getMainLooper())::post;
            Class<?> manager = Class.forName("android.net.TetheringManager");
            Class<?> request = Class.forName("android.net.TetheringManager$TetheringRequest");
            Class<?> builder = Class.forName("android.net.TetheringManager$TetheringRequest$Builder");
            Class<?> callback = Class.forName("android.net.TetheringManager$StartTetheringCallback");
            Object ask = builder.getMethod("build").invoke(builder.getConstructor(int.class).newInstance(WIFI));
            Object answer = Proxy.newProxyInstance(callback.getClassLoader(), new Class<?>[]{callback}, (self, m, args) -> {
                if (m.getDeclaringClass() == Object.class) return objectMethod(self, m, args);
                if ("onTetheringStarted".equals(m.getName())) done.accept(true);
                else if ("onTetheringFailed".equals(m.getName())) done.accept(false);
                return null;
            });
            manager.getMethod("startTethering", request, Executor.class, callback)
                    .invoke(ctx.getSystemService("tethering"), ask, main, answer);
        } catch (ReflectiveOperationException | RuntimeException e) {
            done.accept(false);
        }
    }

    /** Stops the hotspot; false when the box has no way to. */
    @SuppressLint({"PrivateApi", "WrongConstant"})
    static boolean stop(Context ctx) {
        // Noted first: hotspot_stays_on would otherwise take the stop for one to undo.
        boolean before = leftOn(ctx);
        note(ctx, false);
        try {
            Class.forName("android.net.TetheringManager").getMethod("stopTethering", int.class)
                    .invoke(ctx.getSystemService("tethering"), WIFI);
            return true;
        } catch (ReflectiveOperationException | RuntimeException e) {
            note(ctx, before);
            return false;
        }
    }

    private static Object objectMethod(Object self, Method m, Object[] args) {
        switch (m.getName()) {
            case "equals": return self == args[0];
            case "hashCode": return System.identityHashCode(self);
            default: return "HotspotCallback";
        }
    }
}
