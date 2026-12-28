package com.gathin.tvhome;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.provider.MediaStore;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * music_button (config.xml): the ♪ button in the top bar. OK lists the music players, the one used last first; holding
 * OK opens that one straight away. Opening a player any other way from Home (a tile, the dock) makes it the last used too.
 * A player is an app that says it plays music (the music category, MediaStore's music player action, or opening an
 * audio file), or one of the well-known streaming apps.
 */
final class MusicButton {
    private static final String PREFS = "music_button";
    private static final String LAST = "last";
    /** Streaming apps that do not all declare the music category, and YouTube, where much TV music is played. */
    static final List<String> KNOWN = Arrays.asList(
            "com.spotify.tv.android", "com.spotify.music", "com.google.android.apps.youtube.music",
            "com.google.android.youtube.tvmusic",
            "com.audiomack", "com.afmobi.boomplayer", "deezer.android.tv", "deezer.android.app",
            "com.aspiro.tidal", "com.soundcloud.android", "tunein.player", "radio.garden",
            "com.amazon.mp3", "com.apple.android.music", "com.plexapp.plexamp",
            "com.google.android.youtube.tv");

    private MusicButton() {
    }

    /** The installed players, each with a way to launch it; never Home itself. */
    static Set<String> players(Context ctx) {
        PackageManager pm = ctx.getPackageManager();
        Set<String> found = new LinkedHashSet<>();
        List<Intent> asks = Arrays.asList(
                new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MUSIC),
                new Intent(MediaStore.INTENT_ACTION_MUSIC_PLAYER),
                new Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse("content://media/external/audio/media/1"), "audio/*"),
                new Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse("file:///sdcard/a.mp3"), "audio/mpeg"));
        for (Intent ask : asks) {
            try {
                for (ResolveInfo r : pm.queryIntentActivities(ask, 0)) found.add(r.activityInfo.packageName);
            } catch (RuntimeException ignored) {
                // A broken package on the TV: skip this way of asking.
            }
        }
        found.addAll(KNOWN);
        Set<String> out = new LinkedHashSet<>();
        for (String pkg : found) {
            if (!pkg.equals(ctx.getPackageName()) && launchIntent(pm, pkg) != null) out.add(pkg);
        }
        return out;
    }

    static Intent launchIntent(PackageManager pm, String pkg) {
        Intent i = pm.getLeanbackLaunchIntentForPackage(pkg);
        return i != null ? i : pm.getLaunchIntentForPackage(pkg);
    }

    /** The player used last, if it can still be launched; null otherwise. */
    static String last(Context ctx) {
        String pkg = prefs(ctx).getString(LAST, null);
        return pkg != null && launchIntent(ctx.getPackageManager(), pkg) != null ? pkg : null;
    }

    static void remember(Context ctx, String pkg) {
        prefs(ctx).edit().putString(LAST, pkg).apply();
    }

    /** A tile or the dock opened this app: a player becomes the one the button opens. */
    static void noteOpened(Context ctx, String pkg) {
        if (pkg == null || !ctx.getResources().getBoolean(R.bool.music_button)) return;
        if (players(ctx).contains(pkg)) remember(ctx, pkg);
    }

    /** The chooser's order: the last used first, then the rest by name. */
    static List<String> order(String last, Collection<String> pkgs, Map<String, String> labels) {
        List<String> rest = new ArrayList<>();
        for (String p : pkgs) {
            if (!p.equals(last)) rest.add(p);
        }
        rest.sort(Comparator.comparing(p -> labels.getOrDefault(p, p).toLowerCase(Locale.ROOT)));
        List<String> out = new ArrayList<>();
        if (last != null && pkgs.contains(last)) out.add(last);
        out.addAll(rest);
        return out;
    }

    private static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }
}
