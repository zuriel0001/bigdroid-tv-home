package com.gathin.tvhome;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.ForegroundColorSpan;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TableLayout;
import android.widget.TableRow;
import android.widget.TextView;

import java.time.ZoneId;
import java.util.List;
import java.util.Locale;

/**
 * What sport_matches shows: above the dock a small heading and up to three matches (time, teams, competition), lined up
 * in columns; with a tile of the grid focused, where the dock takes that room, only the top match on one line. Text
 * alone, no panel and nothing to focus.
 */
final class MatchList {
    private static final int LIVE_RED = 0xFFFF3B2F;
    private final Context ctx;
    private final float density;
    /** Above the dock. */
    final TableLayout list;
    /** Beside the weather. */
    final TextView line;
    private final Typeface medium;

    MatchList(Context ctx) {
        this.ctx = ctx;
        density = ctx.getResources().getDisplayMetrics().density;
        medium = UiFont.get(ctx, R.string.font_medium);
        list = new TableLayout(ctx);
        line = text(17, 0xD9FFFFFF);
        line.setEllipsize(TextUtils.TruncateAt.END);
        for (View v : new View[] {list, line}) {
            v.setFocusable(false);
            v.setVisibility(View.GONE);
        }
    }

    private TextView text(int sp, int colour) {
        TextView t = new TextView(ctx);
        t.setSingleLine(true);
        t.setTextSize(sp);
        t.setTextColor(colour);
        t.setTypeface(medium);
        t.setLetterSpacing(0.02f);
        t.setShadowLayer(6, 0, 1, 0x99000000);
        t.setFocusable(false);
        return t;
    }

    /** Fills the list above the dock; left is the biggest first and not empty. */
    void fillList(List<SportMatches.Match> left, long now, boolean is24) {
        list.removeAllViews();
        List<SportMatches.Match> rows = SportMatches.rows(left);
        TextView head = text(12, 0xB3FFFFFF);
        head.setLetterSpacing(0.22f);
        head.setText((day(rows.get(0), now) + "  \u00B7  " + ctx.getString(R.string.top_matches)).toUpperCase(Locale.getDefault()));
        head.setPadding(0, 0, 0, Math.round(6 * density));
        // Straight into the table, not in a row, so the heading does not widen the column of times.
        list.addView(head, new TableLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        for (SportMatches.Match m : rows) {
            TableRow row = new TableRow(ctx);
            row.setPadding(0, Math.round(5 * density), 0, Math.round(5 * density));
            TextView when = text(18, 0xB3FFFFFF);
            when.setFontFeatureSettings("tnum");
            when.setText(m.live(now) ? live() : time(m, is24));
            when.setPadding(0, 0, Math.round(20 * density), 0);
            TextView teams = text(20, Color.WHITE);
            teams.setText(m.title);
            teams.setMaxWidth(Math.round(520 * density));
            teams.setEllipsize(TextUtils.TruncateAt.END);
            teams.setPadding(0, 0, Math.round(24 * density), 0);
            TextView competition = text(14, 0x99FFFFFF);
            competition.setText(m.competition);
            row.addView(when);
            row.addView(teams);
            row.addView(competition);
            list.addView(row);
        }
    }

    /** The biggest match on one line: "Tomorrow 8:15 PM · Everton v Manchester City". */
    void fillLine(SportMatches.Match m, long now, boolean is24) {
        CharSequence when = m.live(now) ? live() : day(m, now) + " " + time(m, is24);
        line.setText(TextUtils.concat(when, " \u00B7 " + m.title));
    }

    private String day(SportMatches.Match m, long now) {
        return SportMatches.day(m.startMs, now, ctx.getString(R.string.matches_today), ctx.getString(R.string.matches_tomorrow),
                ctx.getString(R.string.date_format), Locale.getDefault(), ZoneId.systemDefault());
    }

    private static String time(SportMatches.Match m, boolean is24) {
        return SportMatches.time(m.startMs, is24, Locale.getDefault(), ZoneId.systemDefault());
    }

    private SpannableString live() {
        SpannableString s = new SpannableString("\u25CF " + ctx.getString(R.string.game_live));
        s.setSpan(new ForegroundColorSpan(LIVE_RED), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return s;
    }
}
