package com.gathin.tvhome;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class MovieBoxKeeperTest {
    private static String list(String now, boolean on) {
        return MovieBoxKeeper.list(now, "a/.R", "a/a.R", on);
    }

    @Test
    public void addsItselfOnceAndLeavesOthersAlone() {
        assertEquals("a/.R", list(null, true));
        assertEquals("a/.R", list("", true));
        assertEquals("a/.R", list("null", true));
        assertEquals("a/.R", list("a/a.R", true));
        assertEquals("b/.S:a/.R", list("b/.S", true));
    }

    @Test
    public void takesOnlyItselfOff() {
        assertEquals("", list("a/.R", false));
        assertEquals("b/.S:c/.T", list("b/.S:a/a.R:c/.T", false));
        assertEquals("", list(null, false));
    }
}
