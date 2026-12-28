package com.gathin.tvhome;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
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
 * it. The name and password stay Android's: Home cannot read them, and opens the box's own pages to change them.
 */
final class Hotspot {
    private static final String SETTINGS = "com.android.tv.settings";
    static final String NAME_PAGE = SETTINGS + ".connectivity.HotspotNameActivity";
    static final String PASSWORD_PAGE = SETTINGS + ".connectivity.HotspotPasswordActivity";
    /** TetheringManager.TETHERING_WIFI and the broadcast Android keeps with what is being shared now. */
    private static final int WIFI = 0;
    private static final String STATE = "android.net.conn.TETHER_STATE_CHANGED";
    private static final String SHARED = "tetherArray";

    private Hotspot() {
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

    /** The box's page for the name or the password, or null when it has none. */
    static Intent page(Context ctx, String activity) {
        Intent i = new Intent().setClassName(SETTINGS, activity);
        return i.resolveActivity(ctx.getPackageManager()) != null ? i : null;
    }

    /** Starts the hotspot; done gets true once it runs, false when the box refuses. */
    @SuppressLint({"PrivateApi", "WrongConstant"})
    static void start(Context ctx, Consumer<Boolean> done) {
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
        try {
            Class.forName("android.net.TetheringManager").getMethod("stopTethering", int.class)
                    .invoke(ctx.getSystemService("tethering"), WIFI);
            return true;
        } catch (ReflectiveOperationException | RuntimeException e) {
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
