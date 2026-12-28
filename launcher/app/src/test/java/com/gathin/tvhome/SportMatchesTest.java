package com.gathin.tvhome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.junit.Test;

public class SportMatchesTest {
    private static final ZoneId ACCRA = ZoneId.of("Africa/Accra");

    private static long at(String t) {
        return Instant.parse(t).toEpochMilli();
    }

    private static SportMatches.Match match(String title, String start) {
        long s = at(start);
        return new SportMatches.Match(title, "Premier League", s, s + 2 * 3_600_000L);
    }

    private static List<String> titles(List<SportMatches.Match> matches) {
        List<String> out = new ArrayList<>();
        for (SportMatches.Match m : matches) out.add(m.title);
        return out;
    }

    private static String day(String start, String now) {
        return SportMatches.day(at(start), at(now), "Today", "Tomorrow", "EEEE d MMMM", Locale.UK, ACCRA);
    }

    @Test
    public void theThreeBiggestInKickoffOrder() {
        List<SportMatches.Match> ranked = Arrays.asList(match("Big", "2026-12-29T20:15:00Z"), match("Second", "2026-12-29T12:30:00Z"),
                match("Third", "2026-12-29T17:30:00Z"), match("Fourth", "2026-12-29T11:00:00Z"));
        assertEquals(Arrays.asList("Second", "Third", "Big"), titles(SportMatches.rows(ranked)));
        assertEquals(Arrays.asList("Big"), titles(SportMatches.rows(ranked.subList(0, 1))));
        // Once two are over, the fourth would have moved up; it is over too.
        assertEquals(Arrays.asList("Big", "Third"), titles(SportMatches.left(ranked, at("2026-12-29T14:30:00Z"))));
    }

    @Test
    public void theOwnersChoiceGoesBeforeTheList() {
        Set<String> listed = Collections.singleton("sport.app");
        Map<String, Object> choices = new HashMap<>();
        assertTrue(SportMatches.wanted(choices, listed, "sport.app"));
        assertFalse(SportMatches.wanted(choices, listed, "new.app"));
        choices.put("sport.app", false);
        choices.put("new.app", true);
        assertFalse(SportMatches.wanted(choices, listed, "sport.app"));
        assertTrue(SportMatches.wanted(choices, listed, "new.app"));
    }

    @Test
    public void liveFromKickoffToTheEnd() {
        SportMatches.Match m = match("A v B", "2026-12-29T20:00:00Z");
        assertFalse(m.live(at("2026-12-29T19:59:59Z")));
        assertTrue(m.live(at("2026-12-29T20:00:00Z")));
        assertFalse(m.live(at("2026-12-29T22:00:00Z")));
    }

    @Test
    public void theDayInWords() {
        assertEquals("Tomorrow", day("2026-12-29T19:30:00Z", "2026-12-28T21:00:00Z"));
        assertEquals("Today", day("2026-12-29T19:30:00Z", "2026-12-29T00:00:00Z"));
        assertEquals("Today", day("2026-12-29T23:00:00Z", "2026-12-30T00:30:00Z"));
        assertEquals("Saturday 2 January", day("2027-01-02T12:30:00Z", "2026-12-31T12:00:00Z"));
    }

    @Test
    public void timesFollowTheClock() {
        assertEquals("7:30 PM", SportMatches.time(at("2026-12-29T19:30:00Z"), false, Locale.US, ACCRA));
        assertEquals("19:30", SportMatches.time(at("2026-12-29T19:30:00Z"), true, Locale.US, ACCRA));
    }
}
