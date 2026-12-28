package com.gathin.tvhome;

import android.accessibilityservice.AccessibilityService;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

import java.util.ArrayList;
import java.util.List;

/**
 * moviebox_history (config.xml): reads the titles MovieBox shows as watched into MovieBoxHistory. The system sends it
 * events from MovieBox only (packageNames in xml/moviebox_reader.xml), it checks the package again before it looks,
 * and it reads three pages: MovieBox's home (the last title), its Watch History, and a film's page once it has been
 * open for WATCHED_MS. It presses nothing, takes no keys and sends nothing anywhere.
 */
public class MovieBoxReader extends AccessibilityService {
    private static final String ID = MovieBoxHistory.PKG + ":id/";
    /** MovieBox changes its pages many times a second: one look when things settle, at most this often. */
    private static final long SETTLE_MS = 800;
    /** Opening a film's page starts it. Browsed past sooner than this, it was not watched. */
    private static final long WATCHED_MS = 60_000;
    /** An empty history page may still be loading: only one that stays empty this long means it was cleared. */
    private static final long EMPTY_MS = 4_000;

    /** Switched on by MovieBoxKeeper but another app is in front this long after: MovieBox was left without Home. */
    private static final long LEFT_MS = 5_000;

    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable look = this::look;
    private final Runnable watched = this::watched;
    private boolean pending;
    private String filmTitle;
    private int filmYear;
    private long emptySince;

    /** Bound again after every page change (MovieBoxKeeper), when the page is already drawn: look without an event. */
    @Override
    protected void onServiceConnected() {
        if (!MovieBoxHistory.enabled(this)) return;
        pending = true;
        main.postDelayed(look, SETTLE_MS);
        main.postDelayed(() -> {
            AccessibilityNodeInfo root = getRootInActiveWindow();
            if (root != null && !isMovieBox(root.getPackageName())) MovieBoxKeeper.closed();
        }, LEFT_MS);
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (pending || !MovieBoxHistory.enabled(this) || !isMovieBox(event.getPackageName())) return;
        pending = true;
        main.postDelayed(look, SETTLE_MS);
    }

    @Override
    public void onInterrupt() {
    }

    @Override
    public void onDestroy() {
        main.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    private static boolean isMovieBox(CharSequence pkg) {
        return pkg != null && MovieBoxHistory.PKG.contentEquals(pkg);
    }

    private void look() {
        pending = false;
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null || !isMovieBox(root.getPackageName())) return;
        if (first(root, "historyRecycler") != null) {
            leaveFilm();
            readHistoryPage(root);
            return;
        }
        emptySince = 0;
        AccessibilityNodeInfo recent = first(root, "shortcutRecentHistory");
        if (recent != null) {
            leaveFilm();
            touch(MovieBoxHistory.clean(recent.getContentDescription()), 0);
            return;
        }
        AccessibilityNodeInfo title = first(root, "tvTitle");
        if (title != null && first(root, "playerClickArea") != null) readFilmPage(root, title);
    }

    private void readHistoryPage(AccessibilityNodeInfo root) {
        List<MovieBoxHistory.Row> page = new ArrayList<>();
        for (AccessibilityNodeInfo card : all(root, "historyCardRoot")) {
            String title = text(card, "historyCardTitle");
            if (title != null) {
                page.add(new MovieBoxHistory.Row(title, 0, MovieBoxHistory.percent(text(card, "historyWatchProgress")), 0));
            }
        }
        AccessibilityNodeInfo tab = first(root, "tabAll");
        AccessibilityNodeInfo list = first(root, "historyRecycler");
        boolean whole = tab != null && tab.isSelected() && list != null && !list.isScrollable();
        long now = SystemClock.elapsedRealtime();
        if (page.isEmpty()) {
            if (!whole) return;
            if (emptySince == 0) {
                emptySince = now;
                pending = true;
                main.postDelayed(look, EMPTY_MS);
                return;
            }
            if (now - emptySince < EMPTY_MS) return;
        } else {
            emptySince = 0;
        }
        MovieBoxHistory.save(this, MovieBoxHistory.merged(MovieBoxHistory.load(this), page, whole, System.currentTimeMillis()));
    }

    private void readFilmPage(AccessibilityNodeInfo root, AccessibilityNodeInfo titleNode) {
        String title = MovieBoxHistory.clean(titleNode.getText());
        if (title == null) return;
        AccessibilityNodeInfo details = first(root, "bannerMetaDetails");
        int year = details == null ? 0 : MovieBoxHistory.year(details.getText());
        if (title.equals(filmTitle)) {
            if (year != 0) filmYear = year;
            return;
        }
        leaveFilm();
        filmTitle = title;
        filmYear = year;
        main.postDelayed(watched, WATCHED_MS);
    }

    /** The film's page or its full screen player has been up all this time: no other page was seen since. */
    private void watched() {
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root != null && isMovieBox(root.getPackageName())) touch(filmTitle, filmYear);
        else filmTitle = null;
    }

    private void leaveFilm() {
        main.removeCallbacks(watched);
        filmTitle = null;
        filmYear = 0;
    }

    private void touch(String title, int year) {
        if (title == null) return;
        List<MovieBoxHistory.Row> rows = MovieBoxHistory.load(this);
        List<MovieBoxHistory.Row> next = MovieBoxHistory.touched(rows, title, year, System.currentTimeMillis());
        if (next != rows) MovieBoxHistory.save(this, next);
    }

    private static String text(AccessibilityNodeInfo node, String id) {
        AccessibilityNodeInfo found = first(node, id);
        return found == null ? null : MovieBoxHistory.clean(found.getText());
    }

    private static AccessibilityNodeInfo first(AccessibilityNodeInfo node, String id) {
        List<AccessibilityNodeInfo> found = all(node, id);
        return found.isEmpty() ? null : found.get(0);
    }

    private static List<AccessibilityNodeInfo> all(AccessibilityNodeInfo node, String id) {
        List<AccessibilityNodeInfo> found = node.findAccessibilityNodeInfosByViewId(ID + id);
        return found == null ? new ArrayList<>() : found;
    }
}
