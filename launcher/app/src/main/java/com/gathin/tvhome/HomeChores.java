package com.gathin.tvhome;

import android.app.ActivityManager;
import android.content.Context;
import android.provider.Settings;
import android.util.Log;
import java.util.ArrayList;
import java.util.List;

/**
 * Small jobs Home does when it comes to the front, each behind its own config.xml switch (off by default):
 * sound_effects_off turns the system click sounds off again (firmware that turns them back on at every start), and
 * home_stops_apps closes listed apps that are still running in the background (an app that keeps playing hidden audio
 * after Home and holds the decoders). See docs/voice-typing.md.
 */
final class HomeChores {
    static final String TAG = "TvHomeChores";

    private HomeChores() {
    }

    /** sound_effects_off: needs "Modify system settings" (appops WRITE_SETTINGS); without it nothing happens. */
    static void soundEffectsOff(Context context) {
        try {
            if (!Settings.System.canWrite(context)) return;
            if (Settings.System.getInt(context.getContentResolver(), Settings.System.SOUND_EFFECTS_ENABLED, 1) == 0) return;
            Settings.System.putInt(context.getContentResolver(), Settings.System.SOUND_EFFECTS_ENABLED, 0);
            Log.i(TAG, "click sounds switched off again");
        } catch (RuntimeException e) {
            Log.w(TAG, "click sounds not switched off: " + e);
        }
    }

    /** The listed packages that can be stopped: no blanks, never Home itself. */
    static List<String> packagesToStop(String[] listed, String self) {
        List<String> out = new ArrayList<>();
        if (listed == null) return out;
        for (String pkg : listed) {
            if (pkg == null) continue;
            String p = pkg.trim();
            if (!p.isEmpty() && !p.equals(self) && !out.contains(p)) out.add(p);
        }
        return out;
    }

    /**
     * home_stops_apps: Android closes only processes in the background; an app on screen, or one with a foreground
     * service (a visible notification), is left alone.
     */
    static void stopInBackground(Context context, String[] listed) {
        ActivityManager am = context.getSystemService(ActivityManager.class);
        if (am == null) return;
        for (String pkg : packagesToStop(listed, context.getPackageName())) {
            try {
                am.killBackgroundProcesses(pkg);
            } catch (RuntimeException e) {
                Log.w(TAG, pkg + " not stopped: " + e);
            }
        }
    }
}
