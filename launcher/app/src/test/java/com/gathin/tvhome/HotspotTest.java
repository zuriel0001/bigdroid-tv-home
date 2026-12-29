package com.gathin.tvhome;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

public class HotspotTest {
    @Test public void aSharedWifiInterfaceIsTheHotspot() {
        assertTrue(Hotspot.sharesWifi(Collections.singletonList("wlan1")));
        assertTrue(Hotspot.sharesWifi(Arrays.asList("rndis0", "ap0")));
        assertTrue(Hotspot.sharesWifi(Collections.singletonList("swlan0")));
    }

    @Test public void itComesBackOncePerStartWhenLeftOn() {
        assertTrue(Hotspot.shouldReturn(true, 174, 175));
        assertFalse("same start: switched off by itself or by Android", Hotspot.shouldReturn(true, 175, 175));
        assertFalse("switched off by hand", Hotspot.shouldReturn(false, 174, 175));
        assertFalse("no boot count on this TV", Hotspot.shouldReturn(true, 174, -1));
    }

    @Test public void usbAndBluetoothSharingAreNot() {
        assertFalse(Hotspot.sharesWifi(Arrays.asList("rndis0", "bt-pan", null)));
        assertFalse(Hotspot.sharesWifi(Collections.emptyList()));
        assertFalse(Hotspot.sharesWifi(null));
    }
}
