package com.gathin.tvhome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class BlackBarsTest {
    @Test
    public void aLineIsBlackOnlyAllAlong() {
        assertTrue(BlackBars.isBlack(new int[] {0xFF000000, 0xFF0A0A0A, 0xFF100000}));
        assertFalse(BlackBars.isBlack(new int[] {0xFF000000, 0xFF000000, 0xFFB01010}));
    }

    @Test
    public void brightnessTakesTheBrightestChannel() {
        assertEquals(100f, BlackBars.brightness(new int[] {0xFFC80000, 0xFF000000}), 0.01f);
        assertEquals(0f, BlackBars.brightness(new int[0]), 0.01f);
    }
}
