package com.ivantrj.glasslauncher;

import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.LightingColorFilter;
import android.graphics.Paint;
import android.graphics.RectF;

import java.io.IOException;
import java.io.InputStream;

/** The square of the village, by day and by night: two pictures without a sky, and smoke above the roofs. */
final class WolfVillage {

    private static final float[][] CHIMNEYS = {{131, 338}, {364, 374}, {1321, 352}, {1580, 336}};
    private static final int WHITE = 0xFFFFFFFF;

    private final Look look;
    private final Bitmap day, night;
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final RectF all = new RectF(0, 0, Look.W, Look.H);
    private int light = WHITE;

    WolfVillage(Look look, AssetManager assets) {
        this.look = look;
        day = load(assets, "day");
        night = load(assets, "night");
    }

    private static Bitmap load(AssetManager assets, String when) {
        try (InputStream in = assets.open("pieces/village" + when + ".webp")) {
            return BitmapFactory.decodeStream(in);
        } catch (IOException e) {
            return null; // the game only loses its scenery
        }
    }

    /** {@code dark}: 0 by day, 1 by night; {@code sun}: the colour of the daylight. */
    void draw(Canvas c, float dark, int sun, long now, float dt) {
        light = Look.mix(light, sun, Math.min(1, dt / 600));
        for (int i = 0; i < CHIMNEYS.length; i++) smoke(c, CHIMNEYS[i], now + i * 1700L, dark);
        if (dark < 1) picture(c, day, 1, light);
        if (dark > 0) picture(c, night, dark, WHITE);
    }

    private void picture(Canvas c, Bitmap bmp, float opacity, int color) {
        if (bmp == null) return;
        paint.setAlpha(Math.round(255 * opacity));
        paint.setColorFilter(color == WHITE ? null : new LightingColorFilter(color, 0));
        c.drawBitmap(bmp, null, all, paint);
    }

    private void smoke(Canvas c, float[] at, long now, float dark) {
        int color = Look.mix(0xFFFFF8EA, 0xFF6E8390, dark);
        for (int k = 0; k < 4; k++) {
            float t = (now % 5200 / 5200f + k / 4f) % 1;
            look.dot(c, at[0] + 34 * t * t + 7 * (float) Math.sin(t * 7), at[1] - 120 * t, 8 + 20 * t, Look.alpha(color, .34f * (1 - t) * Math.min(1, t * 6)));
        }
    }
}
