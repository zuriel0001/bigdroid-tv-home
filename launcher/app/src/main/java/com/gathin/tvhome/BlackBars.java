package com.gathin.tvhome;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;

/**
 * Some posters carry black bars in the picture itself (a wide film still saved with a band above or below). The picture
 * fades into such a band here instead of ending in a hard line. It is not cut off: that would enlarge the rest, and lose
 * whoever stands at the side. Only a band that is black all along and ends in a hard edge counts.
 */
final class BlackBars {
    /** At most this much of each side. */
    private static final float MOST = 0.2f;
    /** The fade, as a part of the side it runs along. */
    private static final float FADE = 0.22f;
    /** Thinner than this is left: nobody sees it. */
    private static final int LEAST = 4;
    private static final int BLACK = 20;
    /** This many lines past the band's edge the picture has to be there: JPEG smears the edge itself. */
    private static final int PAST = 5;
    private static final float PICTURE = 24f;

    private BlackBars() {
    }

    static Bitmap soften(Bitmap b) {
        if (b == null) return null;
        int top = bar(b, true, false);
        int bottom = bar(b, true, true);
        int left = bar(b, false, false);
        int right = bar(b, false, true);
        if (top + bottom + left + right == 0) return b;
        try {
            Bitmap out = b.copy(b.getConfig() == null ? Bitmap.Config.ARGB_8888 : b.getConfig(), true);
            if (out == null) return b;
            int w = out.getWidth();
            int h = out.getHeight();
            Canvas canvas = new Canvas(out);
            if (top > 0) fade(canvas, 0, top, 0, top + h * FADE);
            if (bottom > 0) fade(canvas, 0, h - bottom, 0, h - bottom - h * FADE);
            if (left > 0) fade(canvas, left, 0, left + w * FADE, 0);
            if (right > 0) fade(canvas, w - right, 0, w - right - w * FADE, 0);
            return out;
        } catch (OutOfMemoryError e) {
            return b;
        }
    }

    /** Black up to the band's edge, then less and less of it into the picture. */
    private static void fade(Canvas canvas, float x, float y, float toX, float toY) {
        Paint p = new Paint(Paint.DITHER_FLAG);
        p.setShader(new LinearGradient(x, y, toX, toY, new int[] {Color.BLACK, 0x8C000000, 0x33000000, 0},
                new float[] {0f, 0.35f, 0.7f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawPaint(p);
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
