package com.gathin.tvhome.posters;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

public class TitleLookupTest {
    private static final List<TitleLookup.Match> ALL = Arrays.asList(
            new TitleLookup.Match("The Crack: Inception", "2019", "crack", "movie", ""),
            new TitleLookup.Match("Dune", "1984", "old", "movie", ""),
            new TitleLookup.Match("Dune", "2021", "new", "movie", ""),
            new TitleLookup.Match("Loki", "2021\u20132023", "loki", "movie", ""));

    private static String pick(String title, int year) {
        TitleLookup.Match m = TitleLookup.pick(ALL, title, year);
        return m == null ? null : m.picture;
    }

    private static String find(String title, int year, boolean wide, String kind, int tmdb, TitleLookup.Fetcher fetcher)
            throws java.io.IOException {
        return TitleLookup.find(new TitleLookup.Wanted(title, year, wide, kind, tmdb), fetcher);
    }

    private static String meta(String id, String name) {
        return "{\"id\":\"" + id + "\",\"name\":\"" + name + "\",\"background\":\"https://" + id + "\"}";
    }

    @Test
    public void theNumberTellsNamesakesApart() throws java.io.IOException {
        TitleLookup.Fetcher f = (url, max) -> {
            if (url.contains("/catalog/")) {
                return "{\"metas\":[" + meta("tt1", "Emma") + "," + meta("tt2", "Emma") + "," + meta("tt3", "Emma (alt)")
                        + "," + meta("tt4", "Other Name") + "]}";
            }
            if (url.endsWith("/tt1.json")) return "{\"meta\":{\"moviedb_id\":11}}";
            if (url.endsWith("/tt2.json")) return "{\"meta\":{\"moviedb_id\":22}}";
            if (url.endsWith("/tt4.json")) return "{\"meta\":{\"moviedb_id\":44}}";
            throw new java.io.IOException("HTTP 404");
        };
        assertEquals("https://tt2", find("Emma", 0, true, "movie", 22, f));
        assertEquals("https://tt4", find("Emma", 0, true, "movie", 44, f));
        assertNull(find("Emma", 0, true, "movie", 99, f));
        assertEquals("https://tt1", find("Emma", 0, true, "movie", 0, f));
    }

    @Test
    public void withoutANumberOnlyALoneNamesakeDoes() throws java.io.IOException {
        TitleLookup.Fetcher f = (url, max) -> {
            if (url.contains("/catalog/")) return "{\"metas\":[" + meta("tt1", "New Film") + "]}";
            if (url.endsWith("/tt1.json")) return "{\"meta\":{}}";
            throw new java.io.IOException("HTTP 404");
        };
        assertEquals("https://tt1", find("New Film", 0, true, "movie", 7, f));
        assertNull(find("Another", 0, true, "movie", 7, f));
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
        assertEquals("https://p", find("Dune", 2021, false, null, 0, (url, max) -> json));
        assertNull(find("Dune", 2021, true, null, 0, (url, max) -> json));
        String both = json.replace("}]}", ",\"background\":\"https://b\"}]}");
        assertEquals("https://b", find("Dune", 2021, true, null, 0, (url, max) -> both));
    }

    @Test
    public void anEpisodeIsNotAFilmOfTheSameName() throws java.io.IOException {
        TitleLookup.Fetcher both = (url, max) -> "{\"metas\":[{\"name\":\"Emma\",\"background\":\"https://"
                + (url.contains("/series/") ? "series" : "film") + "\"}]}";
        assertEquals("https://film", find("Emma", 0, true, null, 0, both));
        assertEquals("https://series", find("Emma", 0, true, "series", 0, both));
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
