package io.github.justinnewman.gameday;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * The day's top football matches out of whole-league calendars, for the launcher's sport_matches: today's that are not
 * over, or those of the next day that has any, the biggest first. A calendar lists every match alike, so how big one is
 * comes from the clubs below and the competition; equals go by kickoff.
 */
final class TopMatches {
    /** How far ahead a day with matches is looked for: over an international break or a winter one. */
    static final Duration AHEAD = Duration.ofDays(21);
    static final int MOST = 6;
    /** Calendars end a match after 105 minutes; with stoppage time it is still on then. */
    private static final Duration LENGTH = Duration.ofHours(2);

    private static final Map<String, Integer> CLUBS = new HashMap<>();
    /** What a club is called on a scoreline, where the calendar writes it longer or in Dutch. */
    private static final Map<String, String> SHORT = new HashMap<>();

    static {
        clubs(5, "Arsenal", "Chelsea", "Liverpool", "Manchester City", "Manchester United", "Barcelona", "Real Madrid",
                "Bayern Munich", "Paris Saint-Germain");
        clubs(3, "Tottenham", "Atlético Madrid", "AC Milan", "Inter", "Juventus", "Napoli", "Borussia Dortmund");
        clubs(2, "Aston Villa", "Newcastle United", "Everton", "West Ham United", "Athletic Bilbao", "Real Betis",
                "Real Sociedad", "Sevilla", "Valencia", "Villarreal", "AS Roma", "Atalanta", "Lazio", "Fiorentina",
                "Bayer Leverkusen", "RB Leipzig", "Eintracht Frankfurt", "VfB Stuttgart", "Marseille", "Lyon",
                "AS Monaco", "Lille", "Ajax", "PSV", "Feyenoord", "Benfica", "FC Porto", "Sporting", "Celtic", "Rangers",
                "Galatasaray", "Fenerbahçe");

        String[] names = {
                "Brighton & Hove Albion", "Brighton", "Tottenham Hotspur", "Tottenham", "Wolverhampton Wanderers", "Wolves",
                "Athletic de Bilbao", "Athletic Bilbao", "Celta de Vigo", "Celta Vigo", "FC Barcelona", "Barcelona",
                "RC Deportivo", "Deportivo La Coruña", "Racing de Santander", "Racing Santander", "Malaga", "Málaga",
                "FC Genoa", "Genoa", "S.S. Lazio", "Lazio", "US Sassuolo", "Sassuolo", "AC Monza", "Monza",
                "Bayern München", "Bayern Munich", "1. FC Union Berlin", "Union Berlin", "1.FC Köln", "Köln",
                "1899 Hoffenheim", "Hoffenheim", "FSV Mainz 05", "Mainz", "FC Schalke 04", "Schalke 04",
                "SC Paderborn 07", "Paderborn", "FC Augsburg", "Augsburg", "SC Freiburg", "Freiburg",
                "Borussia Mönchengladbach", "Mönchengladbach",
                "Olympique Marseille", "Marseille", "Olympique Lyonnais", "Lyon", "Estac Troyes", "Troyes",
                "OGC Nice", "Nice", "RC Strasbourg", "Strasbourg", "Stade Brestois 29", "Brest", "Stade Rennais", "Rennes",
                "Angers SCO", "Angers", "AEK Athene", "AEK Athens", "Olympiakos Piraeus", "Olympiacos",
                "Sparta Praag", "Sparta Prague", "SK Slavia Praha", "Slavia Prague", "Sporting Portugal", "Sporting",
                "Ferencvarosi", "Ferencváros"};
        for (int i = 0; i < names.length; i += 2) SHORT.put(key(names[i]), names[i + 1]);
    }

    private static void clubs(int weight, String... names) {
        for (String n : names) CLUBS.put(key(n), weight);
    }

    static final class Match {
        final String home;
        final String away;
        /** The calendar's name: "Premier League". */
        final String competition;
        final long startMs;
        final long endMs;

        Match(String home, String away, String competition, long startMs, long endMs) {
            this.home = home;
            this.away = away;
            this.competition = competition;
            this.startMs = startMs;
            this.endMs = endMs;
        }

        String title() {
            return home + " v " + away;
        }
    }

    private TopMatches() {
    }

    /** The match an entry of a soccer calendar names; null for anything else, and for an entry without a time. */
    static Match of(Ics.Event e, Calendar c) {
        if (c.sport != Sport.SOCCER || e.allDay) return null;
        String[] sides = Titles.matchup(bare(Titles.clean(e.title)), c.sport);
        if (sides == null) return null;
        Instant end = e.start.plus(LENGTH);
        if (e.end != null && e.end.isAfter(end)) end = e.end;
        return new Match(name(sides[1]), name(sides[0]), c.name, e.start.toEpochMilli(), end.toEpochMilli());
    }

    /** At most {@link #MOST} of the first day that still has a match, the biggest first; matches are in any order. */
    static List<Match> day(List<Match> matches, long nowMs, ZoneId zone) {
        LocalDate day = null;
        List<Match> left = new ArrayList<>();
        for (Match m : matches) {
            if (m.endMs <= nowMs) continue;
            left.add(m);
            // One that kicked off before midnight and is still on belongs to today.
            LocalDate d = dayOf(m, nowMs, zone);
            if (day == null || d.isBefore(day)) day = d;
        }
        List<Match> out = new ArrayList<>();
        for (Match m : left) if (dayOf(m, nowMs, zone).equals(day)) out.add(m);
        out.sort(Comparator.comparingInt((Match m) -> -size(m)).thenComparingLong(m -> m.startMs));
        Set<String> seen = new HashSet<>();
        out.removeIf(m -> !seen.add(key(m.title())));
        return out.size() > MOST ? new ArrayList<>(out.subList(0, MOST)) : out;
    }

    private static LocalDate dayOf(Match m, long nowMs, ZoneId zone) {
        return Instant.ofEpochMilli(Math.max(m.startMs, nowMs)).atZone(zone).toLocalDate();
    }

    /** Two big clubs count for more than one: the smaller of the two is added again. */
    static int size(Match m) {
        int home = CLUBS.getOrDefault(key(m.home), 0);
        int away = CLUBS.getOrDefault(key(m.away), 0);
        return home + away + Math.min(home, away) + competition(m.competition);
    }

    private static int competition(String name) {
        String n = name.toLowerCase(Locale.ROOT);
        if (n.contains("champions league")) return 3;
        if (n.contains("premier league")) return 2;
        return n.contains("europa league") ? 1 : 0;
    }

    /** Without the calendar's "[CL]" or a result, "(1-6)": Home shows no scores. */
    private static String bare(String title) {
        return title.replaceAll("(\\s*(\\[[^\\]]*\\]|\\([^)]*\\)))+$", "");
    }

    static String name(String club) {
        String n = club.trim().replaceAll("\\s+(FC|CF|KV)$", "");
        String known = SHORT.get(key(n));
        return known == null ? n : known;
    }

    private static String key(String name) {
        return name.toLowerCase(Locale.ROOT);
    }
}
