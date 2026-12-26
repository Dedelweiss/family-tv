package com.ivantrj.glasslauncher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;

/**
 * Giant numerals standing on the ground, with sides that run to the vanishing point, and
 * the shape of the shadow they cast. Painted into bitmaps away from the main thread, once
 * a minute; the stage then only moves them.
 */
final class GiantClock {

    static final int DAY = 0, NIGHT = 1, PHOTO = 2;
    static final int VANISH_X = 960;
    static final float GROUND = 200, FOCAL = 1400;
    static final int PAD = 60;
    /** The shadow is soft anyway: half the pixels are enough. */
    static final float SHADE_SCALE = .5f;
    /** Front of the figures, near edge of their sides, far edge. */
    private static final int[][] DRESS = {{0xFF0A211B, 0xFFEF4A26, 0xFFA52A24}, {0xFFFBC987, 0xFFC4532A, 0xFF3D2A1E}, {0xFFFFE9C4, 0xFF1A4A3C, 0xFF0A211B}};
    private static final int STEPS = 30;

    /** One time, painted. */
    static final class Print {
        final String text;
        final int dress;
        Bitmap face, shadow, glow;

        Print(String text, int dress) {
            this.text = text;
            this.dress = dress;
        }
    }

    /** Centre on the ground, distance (1 is the front), height of the figures, room in width. */
    final float x, distance, cap, room, depth, reach;
    final int w, h, base;
    private final boolean alignRight;
    private final Typeface face;

    GiantClock(Context c, float x, float distance, float cap, float room, float depth, float reach, boolean alignRight) {
        this.x = x;
        this.distance = distance;
        this.cap = cap;
        this.room = room;
        this.depth = depth;
        this.reach = reach;
        this.alignRight = alignRight;
        w = Math.round(room) + PAD * 2;
        h = Math.round(cap) + PAD * 2;
        base = Math.round(cap) + PAD;
        face = new Typeface.Builder(c.getAssets(), "fonts/Anybody.ttf").setFontVariationSettings("'wght' 900, 'wdth' 62.5").build();
    }

    Print print(String text, int dress, Feast feast) {
        Print p = new Print(text, dress);
        Path figures = figures(text);
        p.face = solid(figures, DRESS[dress]);
        if (feast != null) FeastTrim.figures(new Canvas(p.face), feast, figures, w, h, cap, dress != DAY);
        p.shadow = shape(figures, .62f, .16f);
        p.glow = shape(figures, .62f, 0);
        return p;
    }

    /** The colon is drawn, not typed: two square studs with air around them, readable from the sofa. */
    private Path figures(String text) {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setTypeface(face);
        paint.setTextSize(cap / .7f);
        paint.setLetterSpacing(.0154f);
        Path all = new Path(), part = new Path();
        RectF box = new RectF();
        String[] halves = text.split(":");
        float dot = cap * .15f, gap = cap * .075f;
        paint.getTextPath(halves[0], 0, halves[0].length(), 0, 0, part);
        part.computeBounds(box, true);
        all.addPath(part, -box.left, 0);
        float at = box.width() + gap;
        all.addRect(at, -cap * .34f, at + dot, -cap * .17f, Path.Direction.CW);
        all.addRect(at, -cap * .76f, at + dot, -cap * .59f, Path.Direction.CW);
        part.rewind();
        paint.getTextPath(halves[1], 0, halves[1].length(), 0, 0, part);
        part.computeBounds(box, true);
        all.addPath(part, at + dot + gap - box.left, 0);
        float wide = at + dot + gap + box.width(), fit = Math.min(1.12f, room / wide);
        Matrix m = new Matrix();
        m.setScale(fit, 1);
        m.postTranslate(PAD + (alignRight ? room - wide * fit : 0), base);
        all.transform(m);
        return all;
    }

    private Bitmap solid(Path figures, int[] dress) {
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        float vx = VANISH_X - (x - w / 2f), vy = base - GROUND / distance;
        for (int i = STEPS; i > 0; i--) {
            float q = 1 - depth * i / STEPS;
            paint.setColor(Look.mix(dress[1], dress[2], (float) i / STEPS));
            c.save();
            c.scale(q, q, vx, vy);
            c.drawPath(figures, paint);
            c.restore();
        }
        paint.setColor(dress[0]);
        c.drawPath(figures, paint);
        return bmp;
    }

    private Bitmap shape(Path figures, float near, float far) {
        Bitmap bmp = Bitmap.createBitmap(Math.round(w * SHADE_SCALE), Math.round(h * SHADE_SCALE), Bitmap.Config.ALPHA_8);
        Canvas c = new Canvas(bmp);
        c.scale(SHADE_SCALE, SHADE_SCALE);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setShader(new LinearGradient(0, base, 0, 0, Look.alpha(0xFF000000, near), Look.alpha(0xFF000000, far), Shader.TileMode.CLAMP));
        c.drawPath(figures, paint);
        return bmp;
    }
}
