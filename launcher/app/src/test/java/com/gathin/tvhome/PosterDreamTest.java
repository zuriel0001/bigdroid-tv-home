package com.gathin.tvhome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.List;
import org.junit.Test;

public class PosterDreamTest {
    private static ContinueWatching.Item item(String pkg, String title, long engaged) {
        return new ContinueWatching.Item(pkg, title, null, null, -1f, "content://x/" + title, engaged);
    }

    @Test
    public void portraitIsTallerThanWide() {
        assertTrue(PosterDream.isPortrait(600, 900));
        assertFalse(PosterDream.isPortrait(1280, 720));
        assertFalse(PosterDream.isPortrait(800, 800));
    }

    @Test
    public void onePerShowNewestFirst() {
        List<ContinueWatching.Item> out = ContinueWatching.onePerShow(Arrays.asList(
                item("a", "Dune", 1), item("a", "Loki", 5), item("a", "Dune", 9), item("b", "Dune", 3)));
        assertEquals(3, out.size());
        assertEquals("Dune", out.get(0).title);
        assertEquals(9, out.get(0).engaged);
        assertEquals("Loki", out.get(1).title);
        assertEquals("b", out.get(2).pkg);
    }
}
