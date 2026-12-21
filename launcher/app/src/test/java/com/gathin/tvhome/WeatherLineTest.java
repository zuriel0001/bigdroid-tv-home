package com.gathin.tvhome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.util.Locale;
import org.junit.Before;
import org.junit.Test;

public class WeatherLineTest {
    private static final long NOW = 1_800_000_000_000L;

    @Before
    public void english() {
        Locale.setDefault(Locale.US);
    }

    @Test
    public void fullLine() {
        assertEquals("31°C  Partly cloudy · Accra",
                WeatherLine.format(new WeatherLine.Reading(31, "C", "Partly cloudy", "Accra", NOW - 60_000), NOW));
    }

    @Test
    public void missingWordsAreLeftOut() {
        assertEquals("-2°F", WeatherLine.format(new WeatherLine.Reading(-2, " F ", null, "", NOW), NOW));
    }

    @Test
    public void noReadingOrAnOldOneHides() {
        assertNull(WeatherLine.format(null, NOW));
        assertNull(WeatherLine.format(new WeatherLine.Reading(20, "C", "Sunny", "Accra", 0), NOW));
        assertNull(WeatherLine.format(new WeatherLine.Reading(20, "C", "Sunny", "Accra",
                NOW - WeatherLine.STALE_MS - 1), NOW));
    }
}
