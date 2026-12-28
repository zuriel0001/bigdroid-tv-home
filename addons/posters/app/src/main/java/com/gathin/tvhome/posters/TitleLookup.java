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
 * Only an exact title counts, and with a year given only that year. An app that says which film it is (its number at The
 * Movie Database) gets that film's picture: the results are asked for their number, which Cinemeta records too.
 */
final class TitleLookup {
    private static final String SEARCH = "https://v3-cinemeta.strem.io/catalog/%s/top/search=%s.json";
    private static final String META = "https://v3-cinemeta.strem.io/meta/%s/%s.json";
    private static final int MAX_JSON = 1024 * 1024;
    /** At most this many results are asked for their number. */
    private static final int MAX_ASKED = 6;

    static final class Match {
        final String name;
        final String year;
        final String picture;
        final String type;
        final String id;

        Match(String name, String year, String picture, String type, String id) {
            this.name = name;
            this.year = year;
            this.picture = picture;
            this.type = type;
            this.id = id;
        }
    }

    interface Fetcher {
        String text(String url, int maxBytes) throws IOException;
    }

    private TitleLookup() {
    }

    /** What is looked for. */
    static final class Wanted {
        final String title;
        /** 0: not known. */
        final int year;
        /** A tall poster does not do. */
        final boolean wideOnly;
        /** "movie" or "series", or null for either: a film is not the series of the same name. */
        final String kind;
        /** The Movie Database's number for it, or 0. */
        final int tmdb;

        Wanted(String title, int year, boolean wideOnly, String kind, int tmdb) {
            this.title = title;
            this.year = year;
            this.wideOnly = wideOnly;
            this.kind = "movie".equals(kind) || "series".equals(kind) ? kind : null;
            this.tmdb = tmdb;
        }
    }

    /** The picture's https address, or null when nothing matches. */
    static String find(Wanted wanted, Fetcher fetcher) throws IOException {
        List<Match> all = new ArrayList<>();
        for (String type : wanted.kind != null ? new String[] {wanted.kind} : new String[] {"movie", "series"}) {
            String url = String.format(Locale.ROOT, SEARCH, type,
                    URLEncoder.encode(plain(wanted.title), "UTF-8").replace("+", "%20"));
            all.addAll(parse(fetcher.text(url, MAX_JSON), type, wanted.wideOnly));
            if (wanted.year > 0 && wanted.tmdb == 0) {
                Match m = pick(all, wanted.title, wanted.year);
                if (m != null) return m.picture;
            }
        }
        Match m = wanted.tmdb > 0 ? byNumber(all, wanted, fetcher) : pick(all, wanted.title, wanted.year);
        return m == null ? null : m.picture;
    }

    /** The one with this number, namesakes asked first. Without it, a title only one result has and that has no number. */
    private static Match byNumber(List<Match> all, Wanted wanted, Fetcher fetcher) {
        String title = key(wanted.title);
        List<Match> order = new ArrayList<>();
        for (Match m : all) if (key(m.name).equals(title)) order.add(m);
        int namesakes = order.size();
        for (Match m : all) if (!key(m.name).equals(title)) order.add(m);
        boolean onlyOneUnnumbered = false;
        for (int i = 0; i < order.size() && i < MAX_ASKED; i++) {
            int number = number(order.get(i), fetcher);
            if (number == wanted.tmdb) return order.get(i);
            if (i == 0 && namesakes == 1) onlyOneUnnumbered = number == 0;
        }
        return onlyOneUnnumbered ? order.get(0) : null;
    }

    /** 0 when Cinemeta has no page or no number for it. */
    private static int number(Match m, Fetcher fetcher) {
        if (!m.id.matches("tt\\d+")) return 0;
        try {
            JSONObject meta = new JSONObject(fetcher.text(String.format(Locale.ROOT, META, m.type, m.id), MAX_JSON))
                    .optJSONObject("meta");
            return meta == null ? 0 : meta.optInt("moviedb_id", 0);
        } catch (IOException | JSONException e) {
            return 0;
        }
    }

    private static List<Match> parse(String json, String type, boolean wideOnly) throws IOException {
        List<Match> out = new ArrayList<>();
        try {
            JSONArray metas = new JSONObject(json).optJSONArray("metas");
            for (int i = 0; metas != null && i < metas.length(); i++) {
                JSONObject m = metas.getJSONObject(i);
                String picture = m.optString("background", "");
                if (!picture.startsWith("https://") && !wideOnly) picture = m.optString("poster", "");
                if (picture.startsWith("https://")) {
                    out.add(new Match(m.optString("name", ""), m.optString("releaseInfo", ""), picture, type,
                            m.optString("id", "")));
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
