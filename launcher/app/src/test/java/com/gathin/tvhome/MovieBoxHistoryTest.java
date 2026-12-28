package com.gathin.tvhome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.Test;

public class MovieBoxHistoryTest {
    private static MovieBoxHistory.Row row(String title, int year, int percent, long engaged) {
        return new MovieBoxHistory.Row(title, year, percent, engaged);
    }

    private static String shape(List<MovieBoxHistory.Row> rows) {
        StringBuilder s = new StringBuilder();
        for (MovieBoxHistory.Row r : rows) s.append(r.title).append('/').append(r.year).append('/').append(r.percent)
                .append('@').append(r.engaged).append(' ');
        return s.toString().trim();
    }

    @Test
    public void aNewTitleGoesFirstAndANewestOneStaysPut() {
        List<MovieBoxHistory.Row> rows = Arrays.asList(row("Dune", 2021, 40, 90), row("Loki", 0, 10, 50));
        assertSame(rows, MovieBoxHistory.touched(rows, "Dune", 0, 100));
        assertEquals("Loki/2023/10@100 Dune/2021/40@90", shape(MovieBoxHistory.touched(rows, "Loki", 2023, 100)));
        assertEquals("Heat/1995/-1@100 Dune/2021/40@90 Loki/0/10@50", shape(MovieBoxHistory.touched(rows, "Heat", 1995, 100)));
        assertEquals("Dune/2024/40@90 Loki/0/10@50", shape(MovieBoxHistory.touched(rows, "Dune", 2024, 100)));
        assertEquals("Heat/0/-1@5", shape(MovieBoxHistory.touched(new ArrayList<>(), "Heat", 0, 5)));
    }

    @Test
    public void theHistoryPageKeepsItsOrderAndWhatWasKnown() {
        List<MovieBoxHistory.Row> rows = Arrays.asList(row("Dune", 2021, -1, 90), row("Gone", 0, 5, 50));
        List<MovieBoxHistory.Row> page = Arrays.asList(row("Dune", 0, 9, 0), row("Loki", 0, 0, 0));
        assertEquals("Dune/2021/9@90 Loki/0/0@89", shape(MovieBoxHistory.merged(rows, page, true, 100)));
        assertEquals("Dune/2021/9@90 Loki/0/0@89 Gone/0/5@50", shape(MovieBoxHistory.merged(rows, page, false, 100)));
        assertEquals("", shape(MovieBoxHistory.merged(rows, Collections.emptyList(), true, 100)));
    }

    @Test
    public void storedAndReadBack() {
        List<MovieBoxHistory.Row> rows = Arrays.asList(row("Avengers: Doomsday", 2026, 9, 7), row("Café", 0, -1, 3));
        assertEquals(shape(rows), shape(MovieBoxHistory.decode(MovieBoxHistory.encode(rows))));
        assertEquals("", shape(MovieBoxHistory.decode("")));
        assertEquals("", shape(MovieBoxHistory.decode("x\ty\tz\tDune\nbroken")));
    }

    @Test
    public void readsPercentYearAndTitle() {
        assertEquals(9, MovieBoxHistory.percent("9% watched"));
        assertEquals(-1, MovieBoxHistory.percent(null));
        assertEquals(2026, MovieBoxHistory.year("\u20282026\u2028United States\u2028Action\u20282h 30m"));
        assertEquals(0, MovieBoxHistory.year("120261 min"));
        assertEquals("A B", MovieBoxHistory.clean(" A\t B\n"));
        assertNull(MovieBoxHistory.clean("  "));
    }
}
