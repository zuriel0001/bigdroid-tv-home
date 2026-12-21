package com.gathin.tvhome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import org.junit.Test;

public class HomeChoresTest {
    @Test
    public void blanksDuplicatesAndHomeItselfAreLeftOut() {
        assertEquals(Arrays.asList("com.sportzx.live", "com.example.tv"), HomeChores.packagesToStop(
                new String[] {" com.sportzx.live ", "", null, "com.gathin.tvhome", "com.example.tv", "com.sportzx.live"},
                "com.gathin.tvhome"));
    }

    @Test
    public void noListStopsNothing() {
        assertTrue(HomeChores.packagesToStop(null, "com.gathin.tvhome").isEmpty());
        assertTrue(HomeChores.packagesToStop(new String[0], "com.gathin.tvhome").isEmpty());
    }
}
