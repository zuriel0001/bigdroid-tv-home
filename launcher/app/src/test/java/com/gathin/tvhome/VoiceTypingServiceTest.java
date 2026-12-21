package com.gathin.tvhome;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.view.KeyEvent;
import org.junit.Test;

public class VoiceTypingServiceTest {
    @Test
    public void theRemoteVoiceKeysCount() {
        assertTrue(VoiceTypingService.isVoiceKey(KeyEvent.KEYCODE_SEARCH));
        assertTrue(VoiceTypingService.isVoiceKey(KeyEvent.KEYCODE_VOICE_ASSIST));
        assertTrue(VoiceTypingService.isVoiceKey(KeyEvent.KEYCODE_ASSIST));
        assertFalse(VoiceTypingService.isVoiceKey(KeyEvent.KEYCODE_DPAD_CENTER));
    }

    @Test
    public void aMicIsFoundByLabelOrId() {
        assertTrue(VoiceTypingService.looksLikeMic("Use voice typing", null));
        assertTrue(VoiceTypingService.looksLikeMic(null, "com.google.android.inputmethod.latin:id/key_pos_header_voice"));
        assertTrue(VoiceTypingService.looksLikeMic("Microphone", ""));
        assertFalse(VoiceTypingService.looksLikeMic("Delete", "com.google.android.inputmethod.latin:id/key_pos_del"));
        assertFalse(VoiceTypingService.looksLikeMic(null, null));
    }
}
