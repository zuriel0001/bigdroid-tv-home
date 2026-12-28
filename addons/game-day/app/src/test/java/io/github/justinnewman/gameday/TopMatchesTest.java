package io.github.justinnewman.gameday;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class TopMatchesTest {
    private static final ZoneId ACCRA = ZoneId.of("Africa/Accra");
    private static final Calendar PL = cal("Premier League", Sport.SOCCER);
    private static final Calendar ITALY = cal("Serie A", Sport.SOCCER);
    private static final Calendar CL = cal("Champions League", Sport.SOCCER);

    @Rule public TemporaryFolder tmp = new TemporaryFolder();

    private static Calendar cal(String name, Sport sport) {
        String link = "https://h.example/" + name.replace(' ', '-');
        return new Calendar(Links.id(link), name, link, sport, 1);
    }

    private static long at(String t) {
        return Instant.parse(t).toEpochMilli();
    }

    private static TopMatches.Match match(String title, Calendar c, String start) {
        Instant s = Instant.parse(start);
        return TopMatches.of(new Ics.Event(title, s, s.plusSeconds(105 * 60), false), c);
    }

    private static List<String> titles(List<TopMatches.Match> matches) {
        List<String> out = new ArrayList<>();
        for (TopMatches.Match m : matches) out.add(m.title());
        return out;
    }

    @Test public void readsATitleHomeFirstWithoutTagOrScore() {
        assertEquals("Aston Villa v Borussia Dortmund",
                match("Aston Villa - Borussia Dortmund [CL]", CL, "2027-01-19T20:00:00Z").title());
        assertEquals("Aston Villa v Manchester City",
                match("Aston Villa - Manchester City (1-6)", PL, "2027-01-19T20:00:00Z").title());
        assertEquals("Tottenham v Brighton",
                match("Tottenham Hotspur - Brighton & Hove Albion FC", PL, "2026-12-29T19:30:00Z").title());
        assertEquals("Brentford v AFC Bournemouth",
                match("Brentford FC - AFC Bournemouth", PL, "2026-12-29T19:30:00Z").title());
        assertEquals("Paris Saint-Germain v Marseille",
                match("Paris Saint-Germain - Olympique Marseille", cal("Ligue 1", Sport.SOCCER), "2026-12-29T19:30:00Z").title());
    }

    @Test public void onlyMatchesOfSoccerCalendars() {
        assertNull(match("Transfer window opens", PL, "2027-01-01T00:00:00Z"));
        assertNull(match("Dallas Stars - Minnesota Wild", cal("NHL", Sport.byLabel("Hockey")), "2027-01-01T00:00:00Z"));
        assertNull(TopMatches.of(new Ics.Event("Arsenal - Chelsea", Instant.parse("2027-01-01T00:00:00Z"), null, true), PL));
    }

    @Test public void theBiggestComeFirstNotTheEarliest() {
        List<TopMatches.Match> day = TopMatches.day(Arrays.asList(
                match("Cagliari - FC Genoa", ITALY, "2027-01-02T11:30:00Z"),
                match("AS Roma - Frosinone", ITALY, "2027-01-02T17:00:00Z"),
                match("Hull City - Leeds United", PL, "2027-01-02T15:00:00Z"),
                match("Arsenal - Chelsea", PL, "2027-01-02T17:30:00Z"),
                match("Espanyol - FC Barcelona", cal("La Liga", Sport.SOCCER), "2027-01-02T20:00:00Z"),
                match("Inter - Juventus", ITALY, "2027-01-02T19:45:00Z")), at("2027-01-02T08:00:00Z"), ACCRA);
        assertEquals(Arrays.asList("Arsenal v Chelsea", "Inter v Juventus", "Espanyol v Barcelona"), titles(day).subList(0, 3));
        assertEquals("Cagliari v Genoa", day.get(5).title());
    }

    @Test public void aMatchStaysUntilTwoHoursAfterKickoffThenTheNextDayComes() {
        List<TopMatches.Match> all = Arrays.asList(
                match("Everton - Manchester City", PL, "2026-12-29T20:15:00Z"),
                match("Manchester United - Sunderland", PL, "2026-12-30T19:30:00Z"),
                match("Inter - Juventus", ITALY, "2027-01-03T19:45:00Z"));
        assertEquals(Arrays.asList("Everton v Manchester City"), titles(TopMatches.day(all, at("2026-12-28T21:00:00Z"), ACCRA)));
        assertEquals(Arrays.asList("Everton v Manchester City"), titles(TopMatches.day(all, at("2026-12-29T22:14:00Z"), ACCRA)));
        assertEquals(Arrays.asList("Manchester United v Sunderland"), titles(TopMatches.day(all, at("2026-12-29T22:15:00Z"), ACCRA)));
        assertTrue(TopMatches.day(all, at("2027-01-04T00:00:00Z"), ACCRA).isEmpty());
    }

    @Test public void theDayIsTheTvs() {
        List<TopMatches.Match> all = Arrays.asList(
                match("Arsenal - Everton", PL, "2027-01-02T12:00:00Z"),
                match("Inter - Juventus", ITALY, "2027-01-02T16:00:00Z"));
        // In Tokyo the second kicks off at 1 AM the next day.
        assertEquals(1, TopMatches.day(all, at("2027-01-02T08:00:00Z"), ZoneId.of("Asia/Tokyo")).size());
        assertEquals(2, TopMatches.day(all, at("2027-01-02T08:00:00Z"), ACCRA).size());
        // At half past midnight the late match still on and today's are one day.
        List<TopMatches.Match> night = Arrays.asList(
                match("Arsenal - Everton", PL, "2027-01-02T23:00:00Z"), match("Inter - Juventus", ITALY, "2027-01-03T16:00:00Z"));
        assertEquals(2, TopMatches.day(night, at("2027-01-03T00:30:00Z"), ACCRA).size());
    }

    @Test public void atMostSixAndEachOnce() {
        List<TopMatches.Match> all = new ArrayList<>();
        for (int i = 0; i < 9; i++) all.add(match("Club " + i + " - Other " + i, PL, "2027-01-02T15:00:00Z"));
        all.add(match("Arsenal - Chelsea", PL, "2027-01-02T17:30:00Z"));
        all.add(match("Arsenal - Chelsea [PL]", cal("My team", Sport.SOCCER), "2027-01-02T17:30:00Z"));
        List<TopMatches.Match> day = TopMatches.day(all, at("2027-01-02T08:00:00Z"), ACCRA);
        assertEquals(TopMatches.MOST, day.size());
        assertEquals("Arsenal v Chelsea", day.get(0).title());
        assertEquals("Club 0 v Other 0", day.get(1).title());
    }

    @Test public void theRepositoryKeepsWhatItReadUntilACopyChanges() throws Exception {
        File dir = tmp.newFolder();
        Repository repo = new Repository(dir);
        repo.save(Arrays.asList(PL));
        long now = at("2026-12-28T21:00:00Z");
        File copy = cache(dir, "Hull City - Leeds United");
        assertEquals(Arrays.asList("Hull City v Leeds United"), titles(repo.topMatches(now, ZoneOffset.UTC)));
        long stamp = copy.lastModified();
        cache(dir, "Everton - Manchester City");
        assertTrue(copy.setLastModified(stamp));
        assertEquals(Arrays.asList("Hull City v Leeds United"), titles(repo.topMatches(now, ZoneOffset.UTC)));
        assertTrue(copy.setLastModified(stamp + 5000));
        assertEquals(Arrays.asList("Everton v Manchester City"), titles(repo.topMatches(now, ZoneOffset.UTC)));
        repo.save(new ArrayList<>());
        assertTrue(repo.topMatches(now, ZoneOffset.UTC).isEmpty());
    }

    private static File cache(File dir, String summary) throws Exception {
        String ics = "BEGIN:VCALENDAR\r\nBEGIN:VEVENT\r\nDTSTART:20261229T193000Z\r\nDTEND:20261229T211500Z\r\nSUMMARY:" + summary
                + "\r\nEND:VEVENT\r\nEND:VCALENDAR\r\n";
        File f = Fetcher.cacheFile(dir, PL.id);
        Files.write(f.toPath(), ics.getBytes(StandardCharsets.UTF_8));
        return f;
    }
}
