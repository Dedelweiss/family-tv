package com.ivantrj.glasslauncher;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

import java.util.Random;

/** What crosses the air on a feast: hearts going up, petals, bats, fireworks. Drawn on 1920 by 1080, {@code t} in seconds. */
final class FeastSky {

    private static final int[] HEARTS = {0xFFEF4A26, 0xFFF48AA0, 0xFFFFD0D3}, PETALS = {0xFFFFD6DE, 0xFFF9A8B8, 0xFFFFF8EC, 0xFFFFDF8E};
    private static final int[] SPARKS = {0xFF5B8CFF, 0xFFFFF8EC, 0xFFFF5A44, 0xFFFFC765};
    private static final int BATS = 11, RAYS = 40;
    private static final float EVERY = 1.3f, LIVES = 2.6f; // seconds between two rockets, and of one

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path heart = FeastTrim.heart(1), bat = bat();
    private final float[] rays = new float[RAYS * 4];

    void draw(Canvas c, Feast f, float[][] flakes, float t, float show) {
        if (f == Feast.JULY) {
            for (int k = (int) (t / EVERY), i = 0; i <= LIVES / EVERY; i++) rocket(c, k - i, t - (k - i) * EVERY, show);
        } else if (f == Feast.HALLOWEEN) {
            for (int i = 0; i < BATS; i++) fly(c, flakes[i], i, t, show);
        } else {
            for (float[] one : flakes) drift(c, f, one, t, show);
        }
    }

    /** A heart on its way up, a petal on its way down. */
    private void drift(Canvas c, Feast f, float[] one, float t, float show) {
        boolean up = f == Feast.VALENTINE;
        float y = (one[1] + t * one[3] * .8f) % 1140 - 30, x = one[0] + 34 * (float) Math.sin(t * .6f + one[4]), r = 4 + one[2] * (up ? 1.7f : 1.2f);
        int[] colors = up ? HEARTS : PETALS;
        paint.setColor(colors[(int) (one[4] * 10) % colors.length]);
        paint.setAlpha(Math.round(225 * show));
        c.save();
        c.translate(x, up ? 1080 - y : y);
        if (up) {
            c.rotate(14 * (float) Math.sin(t + one[4]));
            c.scale(r, r);
            c.drawPath(heart, paint);
        } else {
            c.rotate((t * 40 + one[4] * 57) % 360);
            c.scale(1, .35f + .65f * Math.abs((float) Math.cos(t * 1.3f + one[4])));
            c.drawOval(-r, -r * .6f, r, r * .6f, paint);
        }
        c.restore();
    }

    /** From one side to the other, the near ones larger and quicker. */
    private void fly(Canvas c, float[] one, int i, float t, float show) {
        float size = 16 + i % 4 * 11, pace = 90 + size * 2.2f, x = (one[0] + t * pace) % 2200 - 140, y = 90 + one[1] * .42f + 40 * (float) Math.sin(t * 1.1f + one[4]);
        float beat = (float) Math.sin(t * (13 - size * .1f) + one[4]);
        paint.setColor(i % 3 == 0 ? 0xFF6B52D6 : 0xFF2B2247);
        paint.setAlpha(Math.round(240 * show));
        c.save();
        c.translate(i % 2 == 0 ? x : 1920 - x, y - beat * size * .15f);
        c.rotate((i % 2 == 0 ? 6 : -6) + 6 * (float) Math.cos(t * 1.1f + one[4]));
        c.scale(size * (.8f + .2f * Math.abs(beat)), size * (.64f + .36f * beat));
        c.drawPath(bat, paint);
        c.restore();
    }

    /** Wings of one unit on each side. */
    private static Path bat() {
        Path p = new Path();
        p.moveTo(0, -.18f);
        for (int side = 1; side >= -1; side -= 2) {
            float[][] half = {{.07f, -.42f}, {.15f, -.22f}, {.45f, -.55f}, {1.25f, -.42f}, {1.02f, -.1f}, {1, .22f}, {.72f, .04f}, {.55f, .3f}, {.34f, .1f}, {.16f, .42f}};
            for (int i = 0; i < half.length; i++) {
                float[] at = half[side > 0 ? i : half.length - 1 - i];
                p.lineTo(side * at[0], at[1]);
            }
            p.lineTo(0, side > 0 ? .5f : -.18f);
        }
        p.close();
        return p;
    }

    /** It climbs, opens, then falls and fades; the same number always gives the same one. */
    private void rocket(Canvas c, int number, float age, float show) {
        if (number < 0 || age < 0 || age > LIVES) return;
        Random r = new Random(number * 7919L + 14);
        float x = 160 + r.nextFloat() * 1600, y = 110 + r.nextFloat() * 300, reach = 130 + r.nextFloat() * 120;
        int color = SPARKS[number % SPARKS.length];
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setColor(color);
        if (age < .5f) {
            float up = 1 - age / .5f, low = y + 420 * up * up;
            paint.setStrokeWidth(4);
            paint.setAlpha(Math.round(200 * show));
            c.drawLine(x, low, x, low + 46 * up, paint);
            return;
        }
        float a = (age - .5f) / (LIVES - .5f), open = 1 - (1 - a) * (1 - a) * (1 - a), tail = Math.max(0, open - .16f * (1 - a)), fall = 90 * a * a;
        for (int i = 0; i < RAYS; i++) {
            double way = 2 * Math.PI * i / RAYS;
            float far = reach * (i % 2 == 0 ? 1 : .62f), dx = (float) Math.cos(way) * far, dy = (float) Math.sin(way) * far;
            rays[i * 4] = x + dx * tail;
            rays[i * 4 + 1] = y + dy * tail + fall * .8f;
            rays[i * 4 + 2] = x + dx * open;
            rays[i * 4 + 3] = y + dy * open + fall;
        }
        paint.setStrokeWidth(5 - 2.5f * a);
        paint.setAlpha(Math.round(255 * show * Math.min(1, (1 - a) * 1.8f)));
        c.drawLines(rays, paint);
    }
}
