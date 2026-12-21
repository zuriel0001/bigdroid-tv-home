package com.gathin.tvhome;

import android.accessibilityservice.AccessibilityService;
import android.util.Log;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import java.util.List;
import java.util.regex.Pattern;

/**
 * voice_typing_key: while the on-screen keyboard shows, the remote's voice button presses the keyboard's own mic
 * instead of opening the assistant, so speech types into the field. For boxes whose remote voice reaches apps only
 * through the firmware's HID audio path, as when the Android TV Remote Service is switched off because its audio
 * bridge drops the HDMI output (docs/voice-typing.md). Holding the button makes the remote stream to that path while
 * the keyboard listens. Without a keyboard on screen every key passes on untouched.
 * Off by default: the service is disabled in the manifest unless voice_typing_key is true, and then it still has to
 * be switched on in Settings > Accessibility. It reads only the keyboard's window, and only when a voice key arrives.
 */
public class VoiceTypingService extends AccessibilityService {
    static final String TAG = "TvHomeVoiceTyping";
    /** A keyboard's mic button, by its accessibility label or view id, in the languages Gboard ships most. */
    private static final Pattern MIC = Pattern.compile(
            "(?i)voice|mic|speak|dictat|spraak|sprach|parler|vocal|voz|hablar");
    private static final int MAX_DEPTH = 30;

    /** The voice key's press was taken for the keyboard: its repeats and release are taken too. */
    private boolean swallowing;

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        if (!getResources().getBoolean(R.bool.voice_typing_key)) disableSelf();
    }

    static boolean isVoiceKey(int keyCode) {
        return keyCode == KeyEvent.KEYCODE_SEARCH || keyCode == KeyEvent.KEYCODE_VOICE_ASSIST
                || keyCode == KeyEvent.KEYCODE_ASSIST;
    }

    /** True when a node's label or id names a mic; text is not read, so nothing typed is ever looked at. */
    static boolean looksLikeMic(CharSequence description, String viewId) {
        return (description != null && MIC.matcher(description).find())
                || (viewId != null && MIC.matcher(viewId).find());
    }

    @Override
    protected boolean onKeyEvent(KeyEvent event) {
        if (!isVoiceKey(event.getKeyCode())) return false;
        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            if (event.getRepeatCount() > 0) return swallowing;
            AccessibilityNodeInfo mic = keyboardMic();
            swallowing = mic != null;
            if (mic != null) {
                boolean clicked = mic.performAction(AccessibilityNodeInfo.ACTION_CLICK);
                Log.i(TAG, "voice key: keyboard mic " + (clicked ? "pressed" : "would not press"));
            }
            return swallowing;
        }
        boolean taken = swallowing;
        if (event.getAction() == KeyEvent.ACTION_UP) swallowing = false;
        return taken;
    }

    /** The mic button of the keyboard on screen, or null when no keyboard shows or it has none. */
    private AccessibilityNodeInfo keyboardMic() {
        List<AccessibilityWindowInfo> windows;
        try {
            windows = getWindows();
        } catch (RuntimeException e) {
            return null;
        }
        for (AccessibilityWindowInfo window : windows) {
            if (window.getType() != AccessibilityWindowInfo.TYPE_INPUT_METHOD) continue;
            AccessibilityNodeInfo root = window.getRoot();
            if (root == null) continue;
            AccessibilityNodeInfo mic = find(root, 0);
            if (mic != null) return mic;
            Log.i(TAG, "keyboard on screen, but no mic button found in it: the voice key passes on");
        }
        return null;
    }

    private static AccessibilityNodeInfo find(AccessibilityNodeInfo node, int depth) {
        if (node == null || depth > MAX_DEPTH) return null;
        if (looksLikeMic(node.getContentDescription(), node.getViewIdResourceName())) {
            AccessibilityNodeInfo clickable = node;
            while (clickable != null && !clickable.isClickable()) clickable = clickable.getParent();
            if (clickable != null) return clickable;
        }
        for (int i = 0; i < node.getChildCount(); i++) {
            AccessibilityNodeInfo found = find(node.getChild(i), depth + 1);
            if (found != null) return found;
        }
        return null;
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
    }

    @Override
    public void onInterrupt() {
    }
}
