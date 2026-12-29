package com.gathin.tvhome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class HotspotKeeperTest {
    @Test public void theFirstTryIsQuickAndARefusingBoxIsNotPestered() {
        assertEquals(1_000, HotspotKeeper.delay(0));
        assertEquals(10_000, HotspotKeeper.delay(1));
        assertEquals(10_000, HotspotKeeper.delay(6));
        assertTrue(HotspotKeeper.delay(7) >= 60_000);
        assertEquals(HotspotKeeper.delay(7), HotspotKeeper.delay(1000));
    }
}
