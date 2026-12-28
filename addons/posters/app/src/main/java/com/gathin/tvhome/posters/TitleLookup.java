package com.gathin.tvhome.posters;

import java.io.IOException;
import java.net.URLEncoder;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Finds the picture of a film or series by its title, for an app that gives the launcher no poster of its own. It asks
 * Cinemeta (v3-cinemeta.strem.io), a public film database that needs no key, and sends it the title and nothing else.
 * Only an exact title counts, and with a year given only that year, so a wrong poster is never shown for a missing one.
 */
final class TitleLookup {
    private static final String SEARCH = "https://v3-cinemeta.strem.io/catalog/%s/top/search=%s.json";
    private static final int MAX_JSON = 1024 * 1024;

    static final class Match {
        final String name;
        final String year;
        final String picture;

        Match(String name, String year, String picture) {
            this.name = name;
            this.year = year;
            this.picture = picture;
        }
    }

    interface Fetcher {
        String text(String url, int maxBytes) throws IOException;
    }

    private TitleLookup() {
    }

    /** The picture's https address, or null when no title matches. wideOnly: a poster does not do, only a wide picture.
     *  series: what was watched is an episode, so a film of the same name is not it. */
    static String find(String title, int year, boolean wideOnly, boolean series, Fetcher fetcher) throws IOException {
        List<Match> all = new ArrayList<>();
        for (String type : series ? new String[] {"series"} : new String[] {"movie", "series"}) {
            String url = String.format(Locale.ROOT, SEARCH, type, URLEncoder.encode(plain(title), "UTF-8").replace("+", "%20"));
            all.addAll(parse(fetcher.text(url, MAX_JSON), wideOnly));
            if (year > 0) {
                Match m = pick(all, title, year);
                if (m != null) return m.picture;
            }
        }
        Match m = pick(all, title, year);
        return m == null ? null : m.picture;
    }

    private static List<Match> parse(String json, boolean wideOnly) throws IOException {
        List<Match> out = new ArrayList<>();
        try {
            JSONArray metas = new JSONObject(json).optJSONArray("metas");
            for (int i = 0; metas != null && i < metas.length(); i++) {
                JSONObject m = metas.getJSONObject(i);
                String picture = m.optString("background", "");
                if (!picture.startsWith("https://") && !wideOnly) picture = m.optString("poster", "");
                if (picture.startsWith("https://")) {
                    out.add(new Match(m.optString("name", ""), m.optString("releaseInfo", ""), picture));
                }
            }
        } catch (JSONException e) {
            throw new IOException("unreadable answer");
        }
        return out;
    }

    /** The first with the same title; when both years are known they may differ by one, as release dates do. */
    static Match pick(List<Match> all, String title, int year) {
        String wanted = key(title);
        if (wanted.isEmpty()) return null;
        Match close = null;
        for (Match m : all) {
            if (!key(m.name).equals(wanted)) continue;
            int y = firstYear(m.year);
            if (year == 0 || y == 0 || y == year) return m;
            if (close == null && Math.abs(y - year) == 1) close = m;
        }
        return close;
    }

    /** "Dune [English]", "Loki (2021)" and "Loki S2" are filed as "Dune" and "Loki". */
    static String plain(String title) {
        String s = title.replaceAll("\\s*[\\[(][^\\])]*[\\])]", " ").replaceAll("(?i)\\s+(s\\d{1,2}(\\s*[-e].*)?|season\\s+\\d+)\\s*$", " ")
                .replaceAll("\\s+", " ").trim();
        return s.isEmpty() ? title.trim() : s;
    }

    static String key(String title) {
        return Normalizer.normalize(plain(title), Normalizer.Form.NFD).replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT)
                .replace("&", " and ").replaceAll("['\u2019]", "").replaceAll("[^\\p{L}\\p{N}]+", " ").trim();
    }

    static int firstYear(String s) {
        return s != null && s.matches("(?s)\\d{4}.*") ? Integer.parseInt(s.substring(0, 4)) : 0;
    }
}
