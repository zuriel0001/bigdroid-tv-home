package com.gathin.tvhome;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * moviebox_history (config.xml): what was watched in MovieBox, which cannot write to the system's Watch Next table (it
 * lacks WRITE_EPG_DATA). MovieBoxReader fills it from MovieBox's own screens; ContinueWatching adds it to its titles.
 * Kept in this app's private storage, newest first.
 */
final class MovieBoxHistory {
    static final String PKG = "com.community.mbox.tv";
    private static final String PREFS = "moviebox_history";
    private static final String KEY = "rows";
    private static final int MAX_ROWS = 40;
    private static final Pattern PERCENT = Pattern.compile("(\\d{1,3})\\s*%");
    private static final Pattern YEAR = Pattern.compile("(?<!\\d)((?:19|20)\\d\\d)(?!\\d)");

    static final class Row {
        final String title;
        final int year;        // 0 when not known
        final int percent;     // -1 when not known
        final long engaged;

        Row(String title, int year, int percent, long engaged) {
            this.title = title;
            this.year = year;
            this.percent = percent;
            this.engaged = engaged;
        }
    }

    private MovieBoxHistory() {
    }

    static boolean enabled(Context ctx) {
        return ctx.getResources().getBoolean(R.bool.moviebox_history);
    }

    static synchronized List<Row> load(Context ctx) {
        return decode(prefs(ctx).getString(KEY, ""));
    }

    static synchronized void save(Context ctx, List<Row> rows) {
        prefs(ctx).edit().putString(KEY, encode(rows)).apply();
    }

    /** This title was just watched: it becomes the newest. Already the newest: only what is new about it is kept. */
    static List<Row> touched(List<Row> rows, String title, int year, long now) {
        List<Row> out = new ArrayList<>();
        Row old = find(rows, title);
        if (old != null && rows.get(0) == old) {
            if (year == 0 || year == old.year) return rows;
            out.add(new Row(title, year, old.percent, old.engaged));
        } else {
            out.add(new Row(title, year != 0 || old == null ? year : old.year, old == null ? -1 : old.percent, now));
        }
        for (Row r : rows) {
            if (r != old && out.size() < MAX_ROWS) out.add(r);
        }
        return out;
    }

    /**
     * The history page's cards, newest first (year and engaged unset). whole: the page showed the entire history, so a
     * title that is not on it was removed there and goes here too.
     */
    static List<Row> merged(List<Row> rows, List<Row> page, boolean whole, long now) {
        List<Row> out = new ArrayList<>();
        long ceiling = now;
        for (Row p : page) {
            if (find(out, p.title) != null) continue;
            Row old = find(rows, p.title);
            // Each card is older than the one before it: a title first seen here goes just under its neighbour.
            long engaged = old != null && old.engaged <= ceiling ? old.engaged : ceiling;
            out.add(new Row(p.title, old == null ? 0 : old.year, p.percent, engaged));
            ceiling = engaged - 1;
        }
        if (!whole) {
            for (Row r : rows) {
                if (find(out, r.title) == null) out.add(r);
            }
            out.sort((a, b) -> Long.compare(b.engaged, a.engaged));
        }
        return out.size() > MAX_ROWS ? new ArrayList<>(out.subList(0, MAX_ROWS)) : out;
    }

    private static Row find(List<Row> rows, String title) {
        for (Row r : rows) {
            if (r.title.equals(title)) return r;
        }
        return null;
    }

    static int percent(CharSequence text) {
        Matcher m = PERCENT.matcher(text == null ? "" : text);
        return m.find() ? Math.min(100, Integer.parseInt(m.group(1))) : -1;
    }

    static int year(CharSequence text) {
        Matcher m = YEAR.matcher(text == null ? "" : text);
        return m.find() ? Integer.parseInt(m.group(1)) : 0;
    }

    /** One line, no tabs: the store's separators. Null when nothing is left. */
    static String clean(CharSequence text) {
        String s = text == null ? "" : text.toString().replaceAll("\\s+", " ").trim();
        return s.isEmpty() ? null : s;
    }

    static String encode(List<Row> rows) {
        StringBuilder s = new StringBuilder();
        for (Row r : rows) {
            s.append(r.engaged).append('\t').append(r.percent).append('\t').append(r.year).append('\t').append(r.title)
                    .append('\n');
        }
        return s.toString();
    }

    static List<Row> decode(String text) {
        List<Row> rows = new ArrayList<>();
        for (String line : text.split("\n")) {
            String[] f = line.split("\t", 4);
            if (f.length < 4) continue;
            try {
                rows.add(new Row(f[3], Integer.parseInt(f[2]), Integer.parseInt(f[1]), Long.parseLong(f[0])));
            } catch (NumberFormatException ignored) {
                // A damaged line: drop it.
            }
        }
        return rows;
    }

    private static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }
}
