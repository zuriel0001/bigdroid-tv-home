package com.gathin.tvhome;

import android.graphics.Bitmap;

/**
 * Cuts the black bars some posters carry in the picture itself (a wide film still saved with a band above or below).
 * Only a band that is black all along and ends in a hard edge goes: a picture that fades to black stays as it is.
 */
final class BlackBars {
    /** At most this much of each side. */
    private static final float MOST = 0.2f;
    /** Thinner than this is left: nobody sees it, and cutting it would only cost a copy. */
    private static final int LEAST = 4;
    private static final int BLACK = 20;
    /** This many lines past the band's edge the picture has to be there: JPEG smears the edge itself. */
    private static final int PAST = 5;
    private static final float PICTURE = 24f;

    private BlackBars() {
    }

    static Bitmap trim(Bitmap b) {
        if (b == null) return null;
        int top = bar(b, true, false);
        int bottom = bar(b, true, true);
        int left = bar(b, false, false);
        int right = bar(b, false, true);
        if (top + bottom + left + right == 0) return b;
        try {
            return Bitmap.createBitmap(b, left, top, b.getWidth() - left - right, b.getHeight() - top - bottom);
        } catch (OutOfMemoryError e) {
            return b;
        }
    }

    private static int bar(Bitmap b, boolean rows, boolean fromEnd) {
        int lines = rows ? b.getHeight() : b.getWidth();
        int length = rows ? b.getWidth() : b.getHeight();
        int[] line = new int[length];
        int most = (int) (lines * MOST);
        for (int i = 0; i <= most && i + PAST < lines; i++) {
            read(b, rows, fromEnd ? lines - 1 - i : i, line);
            if (isBlack(line)) continue;
            if (i < LEAST) return 0;
            int in = i + PAST;
            read(b, rows, fromEnd ? lines - 1 - in : in, line);
            // One line more than the band: the smeared edge.
            return brightness(line) > PICTURE ? i + 1 : 0;
        }
        return 0;
    }

    private static void read(Bitmap b, boolean row, int at, int[] line) {
        if (row) b.getPixels(line, 0, line.length, 0, at, line.length, 1);
        else b.getPixels(line, 0, 1, at, 0, 1, line.length);
    }

    static boolean isBlack(int[] line) {
        for (int p : line) if (peak(p) > BLACK) return false;
        return true;
    }

    /** The mean of each pixel's brightest channel. */
    static float brightness(int[] line) {
        long sum = 0;
        for (int p : line) sum += peak(p);
        return line.length == 0 ? 0 : (float) sum / line.length;
    }

    private static int peak(int p) {
        return Math.max((p >> 16) & 0xFF, Math.max((p >> 8) & 0xFF, p & 0xFF));
    }
}
