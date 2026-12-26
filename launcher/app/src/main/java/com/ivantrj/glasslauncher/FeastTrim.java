package com.ivantrj.glasslauncher;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

import java.util.Random;

/** What a feast lays on the figures of the clocks and on the blocks: snow, grass and flowers, cobwebs, a string of hearts or of flags. */
final class FeastTrim {

    private static final int[] HEARTS = {0xFFEF4A26, 0xFFF48AA0, 0xFFD8402A, 0xFFFFD0D3}, FLAGS = {0xFF2456B8, 0xFFFFF8EC, 0xFFE0382A};
    private static final int[] GRASS = {0xFF3F8F46, 0xFF6DBB55}, PETALS = {0xFFFFC765, 0xFFF48AA0, 0xFFFFF8EC, 0xFFEF4A26};

    private FeastTrim() {}

    /** Hung across the clock: it leaves its place to a birthday's name. */
    static boolean hung(Feast f) { return f == Feast.VALENTINE || f == Feast.JULY; }

    /** On painted figures {@code cap} high; {@code pad} is the air around them, {@code light} tells a light face. */
    static void figures(Canvas c, Feast f, Path figures, int w, int h, float cap, boolean light) {
        float k = cap / 436; // against the large clock
        RectF box = new RectF();
        figures.computeBounds(box, true);
        if (f == Feast.CHRISTMAS) SnowCap.on(c, figures, w, h, 10 + cap * .034f);
        else if (f == Feast.EASTER) for (float[][] l : SnowCap.shelves(figures, w, h)) meadow(c, l[0], l[1], 12 + 24 * k);
        else if (f == Feast.HALLOWEEN) webs(c, figures, box, cap, light);
        else garland(c, f, box.left - 6 * k, box.right + 6 * k, box.top + 4 * k, 40 * k + 6, 30 + 22 * k);
    }

    /** On the straight top of a block. */
    static void block(Canvas c, Feast f, float x, float y, float w) {
        if (f == Feast.CHRISTMAS) {
            SnowCap.on(c, x, y, w, 11);
        } else if (f == Feast.EASTER) {
            int n = Math.round(w / 6) + 1;
            float[] xs = new float[n], ys = new float[n];
            for (int i = 0; i < n; i++) {
                xs[i] = x + w * i / (n - 1);
                ys[i] = y;
            }
            meadow(c, xs, ys, 17);
        } else if (f == Feast.HALLOWEEN) {
            c.save();
            c.clipRect(x, y, x + w, y + 90);
            web(c, x + w, y, 58, 90, Look.alpha(Look.CREAM, .6f), 2);
            c.restore();
        } else {
            garland(c, f, x, x + w, y + 1, 4, f == Feast.JULY ? 16 : 19);
        }
    }

    // ---------------------------------------------------------------- Easter

    /** Blades along a ledge, and a flower from time to time. */
    private static void meadow(Canvas c, float[] xs, float[] ys, float tall) {
        Random r = new Random(Math.round(xs[0] * 7 + ys[0]));
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        int every = Math.max(1, Math.round(tall * .15f * (xs.length - 1) / (xs[xs.length - 1] - xs[0]))); // fewer and wider blades: no steps at their feet
        for (int color = 0; color < 2; color++) {
            Path blades = new Path();
            for (int i = 0; i < xs.length; i += every) {
                float x = xs[i] + r.nextFloat() * 4 - 2, high = tall * (.45f + .55f * r.nextFloat()), lean = (r.nextFloat() - .5f) * tall * .6f, wide = tall * .1f + 1;
                blades.moveTo(x - wide, ys[i] + 3);
                blades.quadTo(x - wide * .5f, ys[i] - high * .6f, x + lean, ys[i] - high);
                blades.quadTo(x + wide, ys[i] - high * .5f, x + wide, ys[i] + 3);
                blades.close();
            }
            paint.setColor(GRASS[color]);
            c.drawPath(blades, paint);
        }
        float wide = xs[xs.length - 1] - xs[0];
        for (float at = tall * (.5f + r.nextFloat()); at < wide - tall * .3f; at += tall * (1.6f + 2 * r.nextFloat())) {
            int i = Math.min(xs.length - 1, Math.round(at / wide * (xs.length - 1)));
            flower(c, xs[i], ys[i] - tall * (.55f + .35f * r.nextFloat()), tall * .17f, PETALS[r.nextInt(PETALS.length)], paint);
        }
    }

    private static void flower(Canvas c, float x, float y, float r, int color, Paint paint) {
        paint.setColor(color);
        for (int i = 0; i < 5; i++) c.drawCircle(x + r * (float) Math.sin(i * 1.2566), y - r * (float) Math.cos(i * 1.2566), r * .72f, paint);
        paint.setColor(color == PETALS[0] ? 0xFFB8652A : 0xFFFFC765);
        c.drawCircle(x, y, r * .6f, paint);
    }

    // ---------------------------------------------------------------- Halloween

    /** Two webs spun on the faces of the figures, and a spider letting itself down before them. */
    private static void webs(Canvas c, Path figures, RectF box, float cap, boolean light) {
        int color = Look.alpha(light ? Look.INK : Look.CREAM, light ? .62f : .7f);
        float thick = 1.4f + cap / 300;
        c.save();
        c.clipPath(figures);
        web(c, box.left, box.top, cap * .62f, 0, color, thick);
        web(c, box.right, box.top, cap * .7f, 90, color, thick);
        web(c, box.right, box.bottom, cap * .45f, 180, color, thick);
        web(c, box.left + box.width() * .3f, box.bottom, cap * .4f, 235, color, thick);
        c.restore();
        spider(c, box.left + box.width() * .37f, box.top, cap * .5f, cap * .05f + 3);
    }

    /** A quarter of a web around a corner; {@code turn}: 0 opens to the lower right, then clockwise. */
    private static void web(Canvas c, float x, float y, float reach, float turn, int color, float thick) {
        Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(thick);
        line.setColor(color);
        int spokes = 6, rings = 5;
        Path web = new Path();
        float[][] way = new float[spokes][];
        for (int i = 0; i < spokes; i++) {
            double a = Math.toRadians(turn + 90.0 * i / (spokes - 1));
            float far = reach * (i % 2 == 0 ? 1 : .86f);
            way[i] = new float[] {(float) Math.cos(a) * far, (float) Math.sin(a) * far};
            web.moveTo(x, y);
            web.lineTo(x + way[i][0], y + way[i][1]);
        }
        for (int k = 1; k <= rings; k++) {
            float q = .94f * (float) Math.pow(k / (float) rings, 1.25), in = q * .8f; // each thread sags towards the corner
            web.moveTo(x + way[0][0] * q, y + way[0][1] * q);
            for (int i = 1; i < spokes; i++) web.quadTo(x + (way[i - 1][0] + way[i][0]) / 2 * in, y + (way[i - 1][1] + way[i][1]) / 2 * in, x + way[i][0] * q, y + way[i][1] * q);
        }
        c.drawPath(web, line);
    }

    private static void spider(Canvas c, float x, float top, float drop, float r) {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeWidth(r * .14f);
        paint.setColor(0xFF4A3A9E);
        float y = top + drop;
        c.drawLine(x, top, x, y, paint);
        paint.setStrokeWidth(r * .2f);
        Path legs = new Path();
        for (int side = -1; side <= 1; side += 2) {
            for (int i = 0; i < 4; i++) {
                float up = (i - 1.5f) * r * .62f;
                legs.moveTo(x, y);
                legs.quadTo(x + side * r * 1.5f, y + up - r * .75f, x + side * r * (2 - .12f * i), y + up + r * .5f);
            }
        }
        c.drawPath(legs, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFF6B52D6);
        c.drawOval(x - r, y - r * 1.05f, x + r, y + r * 1.05f, paint);
        for (int side = -1; side <= 1; side += 2) {
            paint.setColor(0xFFFFF8EC);
            c.drawCircle(x + side * r * .38f, y + r * .2f, r * .32f, paint);
            paint.setColor(Look.INK);
            c.drawCircle(x + side * r * .34f, y + r * .28f, r * .16f, paint);
        }
    }

    // ---------------------------------------------------------------- strings of hearts, of flags

    private static void garland(Canvas c, Feast f, float left, float right, float top, float sag, float size) {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.5f + size / 20);
        paint.setColor(0xFFFFF4E0);
        Path path = new Path();
        path.moveTo(left, top);
        path.quadTo((left + right) / 2, top + 2 * sag, right, top);
        c.drawPath(path, paint);
        paint.setStyle(Paint.Style.FILL);
        boolean hearts = f == Feast.VALENTINE;
        int n = Math.round((right - left) / (size * (hearts ? 1.5f : 1.12f)));
        if (!hearts) n = Math.max(3, Math.round(n / 3f) * 3); // whole tricolours
        int[] colors = hearts ? HEARTS : FLAGS;
        for (int i = 0; i < n; i++) {
            float t = (i + .5f) / n;
            c.save();
            c.translate(left + (right - left) * t, top + 4 * sag * t * (1 - t));
            c.rotate((float) Math.toDegrees(Math.atan(4 * sag * (1 - 2 * t) / (right - left))));
            Path one = hearts ? heart(size * .5f) : pennant(size);
            paint.setColor(0x550A211B);
            c.translate(size * .07f, size * .09f);
            c.drawPath(one, paint);
            c.translate(-size * .07f, -size * .09f);
            paint.setColor(colors[i % colors.length]);
            c.drawPath(one, paint);
            c.restore();
        }
    }

    private static Path pennant(float w) {
        Path p = new Path();
        p.moveTo(-w / 2, 0);
        p.lineTo(w / 2, 0);
        p.lineTo(0, w * 1.15f);
        p.close();
        return p;
    }

    /** Hung by its dip; {@code r}: half its width. */
    static Path heart(float r) {
        Path p = new Path();
        p.moveTo(0, 0);
        p.cubicTo(r * .25f, -r * .62f, r * 1.05f, -r * .5f, r, r * .2f);
        p.cubicTo(r * .95f, r * .75f, r * .35f, r * 1.05f, 0, r * 1.5f);
        p.cubicTo(-r * .35f, r * 1.05f, -r * .95f, r * .75f, -r, r * .2f);
        p.cubicTo(-r * 1.05f, -r * .5f, -r * .25f, -r * .62f, 0, 0);
        p.close();
        return p;
    }
}
