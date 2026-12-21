package com.gathin.tvhome;

import static org.junit.Assert.assertEquals;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import org.junit.Test;

public class MusicButtonTest {
    private static final Map<String, String> LABELS = new HashMap<>();

    static {
        LABELS.put("org.videolan.vlc", "VLC");
        LABELS.put("org.xbmc.kodi", "Kodi");
        LABELS.put("com.spotify.tv.android", "Spotify");
    }

    @Test
    public void lastUsedFirstThenByName() {
        assertEquals(Arrays.asList("com.spotify.tv.android", "org.xbmc.kodi", "org.videolan.vlc"),
                MusicButton.order("com.spotify.tv.android",
                        Arrays.asList("org.videolan.vlc", "com.spotify.tv.android", "org.xbmc.kodi"), LABELS));
    }

    @Test
    public void noLastOrAGoneOneIsJustByName() {
        assertEquals(Arrays.asList("org.xbmc.kodi", "com.spotify.tv.android", "org.videolan.vlc"),
                MusicButton.order(null, Arrays.asList("org.videolan.vlc", "com.spotify.tv.android", "org.xbmc.kodi"), LABELS));
        assertEquals(Arrays.asList("org.xbmc.kodi", "org.videolan.vlc"),
                MusicButton.order("com.gone", Arrays.asList("org.videolan.vlc", "org.xbmc.kodi"), LABELS));
    }
}
