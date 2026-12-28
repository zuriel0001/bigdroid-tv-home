package com.gathin.tvhome.posters;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

public class TitleLookupTest {
    private static final List<TitleLookup.Match> ALL = Arrays.asList(
            new TitleLookup.Match("The Crack: Inception", "2019", "crack"),
            new TitleLookup.Match("Dune", "1984", "old"),
            new TitleLookup.Match("Dune", "2021", "new"),
            new TitleLookup.Match("Loki", "2021\u20132023", "loki"));

    private static String pick(String title, int year) {
        TitleLookup.Match m = TitleLookup.pick(ALL, title, year);
        return m == null ? null : m.picture;
    }

    @Test
    public void onlyTheExactTitleCounts() {
        assertNull(pick("Inception", 0));
        assertNull(pick("Dune Part Two", 0));
        assertNull(pick("...", 0));
        assertNull(TitleLookup.pick(Collections.emptyList(), "Dune", 0));
        assertEquals("crack", pick("the crack - inception", 0));
    }

    @Test
    public void theYearTellsNamesakesApart() {
        assertEquals("old", pick("Dune", 1984));
        assertEquals("new", pick("Dune", 2021));
        assertEquals("new", pick("Dune", 2020));
        assertNull(pick("Dune", 2000));
        assertEquals("loki", pick("Loki S2", 2021));
    }

    @Test
    public void aTallPosterIsNoWidePicture() throws java.io.IOException {
        String json = "{\"metas\":[{\"name\":\"Dune\",\"releaseInfo\":\"2021\",\"poster\":\"https://p\"}]}";
        assertEquals("https://p", TitleLookup.find("Dune", 2021, false, false, (url, max) -> json));
        assertNull(TitleLookup.find("Dune", 2021, true, false, (url, max) -> json));
        String both = json.replace("}]}", ",\"background\":\"https://b\"}]}");
        assertEquals("https://b", TitleLookup.find("Dune", 2021, true, false, (url, max) -> both));
    }

    @Test
    public void anEpisodeIsNotAFilmOfTheSameName() throws java.io.IOException {
        TitleLookup.Fetcher both = (url, max) -> "{\"metas\":[{\"name\":\"Emma\",\"background\":\"https://"
                + (url.contains("/series/") ? "series" : "film") + "\"}]}";
        assertEquals("https://film", TitleLookup.find("Emma", 0, true, false, both));
        assertEquals("https://series", TitleLookup.find("Emma", 0, true, true, both));
    }

    @Test
    public void titlesAreComparedWithoutTheirDecoration() {
        assertEquals("Dune", TitleLookup.plain("Dune [English]"));
        assertEquals("Loki", TitleLookup.plain("Loki Season 2"));
        assertEquals("Loki", TitleLookup.plain("Loki S1 E4"));
        assertEquals("(500)", TitleLookup.plain("(500)"));
        assertEquals("amelie and the oceans 11", TitleLookup.key("Am\u00e9lie & the Ocean\u2019s 11"));
        assertEquals(2020, TitleLookup.firstYear("2020-2024"));
        assertEquals(0, TitleLookup.firstYear(""));
    }
}
