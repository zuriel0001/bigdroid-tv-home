package com.gathin.tvhome;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;

/**
 * A poster taller than wide, laid out as a wide picture for behind Home (continue_backdrop): whole and sharp between the
 * clock and the buttons, above the dock, over a soft, dimmed copy of itself. Cropped to the screen it would be a blurry
 * strip of its middle. Off the main thread.
 */
final class TallPoster {
    private static final int W = 1920;
    private static final int H = 1080;
    /** Where the poster may stand: right of the date, left of the top buttons, above the Continue watching button. */
    private static final RectF ROOM = new RectF(860, 44, 1480, 656);
    private static final int DIM = Color.argb(120, 0, 0, 0);

    private TallPoster() {
    }

    /** The picture as it is when it is wide. */
    static Bitmap asWide(Bitmap b) {
        if (b == null || !PosterDream.isPortrait(b.getWidth(), b.getHeight())) return b;
        try {
            Bitmap out = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(out);
            Paint smooth = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
            canvas.drawBitmap(soft(b), null, new RectF(0, 0, W, H), smooth);
            canvas.drawColor(DIM);

            RectF at = fit(b.getWidth(), b.getHeight());
            Paint shadow = new Paint(Paint.ANTI_ALIAS_FLAG);
            shadow.setColor(Color.BLACK);
            shadow.setShadowLayer(36, 0, 10, 0xB3000000);
            canvas.drawRoundRect(at, 18, 18, shadow);
            BitmapShader picture = new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            Matrix m = new Matrix();
            m.setRectToRect(new RectF(0, 0, b.getWidth(), b.getHeight()), at, Matrix.ScaleToFit.FILL);
            picture.setLocalMatrix(m);
            smooth.setShader(picture);
            canvas.drawRoundRect(at, 18, 18, smooth);
            return out;
        } catch (OutOfMemoryError e) {
            return b;
        }
    }

    /** The whole poster, as large as ROOM allows, in its middle. */
    static RectF fit(int width, int height) {
        float scale = scale(width, height);
        float w = width * scale;
        float h = height * scale;
        float left = ROOM.centerX() - w / 2;
        float top = ROOM.centerY() - h / 2;
        return new RectF(left, top, left + w, top + h);
    }

    private static float scale(int width, int height) {
        return Math.min(ROOM.width() / width, ROOM.height() / height);
    }

    /** The middle of the poster shrunk to a few pixels and doubled back up: a wide blur without a blur effect. */
    private static Bitmap soft(Bitmap b) {
        int h = Math.max(1, Math.min(b.getHeight(), b.getWidth() * H / W));
        Bitmap s = Bitmap.createBitmap(b, 0, (b.getHeight() - h) / 2, b.getWidth(), h);
        for (int w = b.getWidth() / 2; w > 16; w /= 2) s = Bitmap.createScaledBitmap(s, w, Math.max(1, w * 9 / 16), true);
        s = Bitmap.createScaledBitmap(s, 16, 9, true);
        for (int w = 32; w <= 512; w *= 2) s = Bitmap.createScaledBitmap(s, w, w * 9 / 16, true);
        return s;
    }
}
