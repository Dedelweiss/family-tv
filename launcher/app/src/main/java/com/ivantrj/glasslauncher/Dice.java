package com.ivantrj.glasslauncher;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;

import java.util.Random;

/**
 * One or two dice really thrown: they fly in from the corner, tumble on their edges over the game,
 * fall on what was drawn, say it large, then go back to their place. A few dozen flat shapes a frame.
 */
final class Dice {

    private static final int THROW_MS = 1150, SAY_MS = 620, HOME_MS = 320, INK = 0xFF17171B;
    private static final float BIG = 128, QUARTER = (float) (Math.PI / 2);
    /** The camera looks down at 52 degrees: the top of a die is what one reads. */
    private static final float SIN = .788f, COS = .616f;
    private static final float[] LIGHT = {-.42f, -.38f, .82f};
    private static final float[][][] PIPS = {{{0, 0}}, {{-1, 1}, {1, -1}}, {{-1, 1}, {0, 0}, {1, -1}}, {{-1, 1}, {1, 1}, {-1, -1}, {1, -1}},
            {{-1, 1}, {1, 1}, {0, 0}, {-1, -1}, {1, -1}}, {{-1, 1}, {-1, 0}, {-1, -1}, {1, 1}, {1, 0}, {1, -1}}};

    private final Random random = new Random();
    private final int[] values, turns, knocks;
    private final float[] yaw, heading;
    private float at = Float.MAX_VALUE; // ms since the throw
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix flat = new Matrix();
    private final float[] from = {-1, 1, 1, 1, -1, -1}, to = new float[6];

    Dice(int count) {
        values = new int[count];
        turns = new int[count];
        knocks = new int[count];
        yaw = new float[count];
        heading = new float[count];
        java.util.Arrays.fill(values, 1);
    }

    int value(int die) { return values[die]; }

    int sum() {
        int s = 0;
        for (int v : values) s += v;
        return s;
    }

    void roll() {
        for (int i = 0; i < values.length; i++) {
            values[i] = 1 + random.nextInt(6);
            turns[i] = 6 + random.nextInt(2);
            knocks[i] = turns[i];
            yaw[i] = (random.nextFloat() - .5f) * .9f;
            heading[i] = .25f + random.nextFloat() * .2f;
        }
        at = 0;
    }

    /** Until the result has been read: the game waits. */
    boolean rolling() { return at < THROW_MS + SAY_MS; }

    /** Also while they go back to their place. */
    boolean moving() { return at < THROW_MS + SAY_MS + HOME_MS; }

    /** True once, when the game may use the result. */
    boolean step(float dt) {
        if (!moving()) return false;
        boolean was = rolling();
        at += dt;
        for (int i = 0; i < values.length; i++) {
            int left = (int) Math.ceil(angle(i) / QUARTER - .5f); // a corner passes over, and the die knocks
            if (left < knocks[i] && at > late(i) + THROW_MS * .16f) Sounds.play("knock", .45f + .5f * Math.max(0, left) / turns[i], .9f + .08f * ((left + i) % 4));
            knocks[i] = Math.min(knocks[i], left);
        }
        return was && !rolling();
    }

    private static float late(int i) { return i * 70; }

    private float part(int i) { return Math.max(0, Math.min(1, (at - late(i)) / (THROW_MS - 70))); }

    /** What it still has to turn: fast, then over a last edge it hardly passes, and it falls flat. */
    private float angle(int i) {
        float t = part(i);
        if (t >= 1) return 0;
        if (t > .84f) {
            float f = (1 - t) / .16f;
            return QUARTER * .56f * (1 - (1 - f) * (1 - f));
        }
        float s = 1 - t / .84f;
        return QUARTER * (.56f + (turns[i] - .56f) * s * (.45f + .55f * s));
    }

    // ---------------------------------------------------------------- drawing

    /** {@code x, y, size}: their place when nobody throws. */
    void draw(Look look, Canvas c, float x, float y, float size) {
        float home = Math.max(0, Math.min(1, (at - THROW_MS - SAY_MS) / HOME_MS));
        home = home * home * (3 - 2 * home);
        float middle = 960 - (values.length - 1) * 105;
        for (int i = 0; i < values.length; i++) {
            float side = (BIG + (size * .74f - BIG) * home), turn = angle(i), away = turn * side / QUARTER; // it rolls without sliding
            float dx = (float) Math.cos(heading[i]), dy = (float) Math.sin(heading[i]);
            float px = middle + i * 210 - away * dx * 1.5f, py = 600 + i * 26 + away * dy * .8f, hop = hop(i) * 230;
            float hx = x + size / 2 + i * size * 1.12f, hy = y + size * .9f;
            one(look, c, i, px + (hx - px) * home, py + (hy - py) * home, side, turn, dx, dy, hop);
        }
        if (at > THROW_MS && home < 1) say(look, c, 1 - home);
    }

    /** From the hand, then lower and lower. */
    private float hop(int i) {
        float t = part(i);
        if (t < .2f) return 1 - t * t * 25;
        if (t < .46f) return .42f * arch((t - .2f) / .26f);
        return t < .62f ? .12f * arch((t - .46f) / .16f) : 0;
    }

    private static float arch(float t) { return 4 * t * (1 - t); }

    private void say(Look look, Canvas c, float shown) {
        float t = Math.min(1, (at - THROW_MS) / 170), grow = t < 1 ? 1.25f * t * (2 - t) - .25f * t * t : 1;
        String text = String.valueOf(sum());
        float size = 250 * grow * (.6f + .4f * shown), w = look.titleWidth(text, size);
        look.solidTitle(c, text, 960 - w / 2, 470, size, Look.alpha(Look.CREAM, shown), Look.alpha(0xFFB23A1E, shown));
    }

    /** A cube resting on its lowest point, at floor point x, y of the screen. */
    private void one(Look look, Canvas c, int die, float x, float y, float side, float turn, float dx, float dy, float hop) {
        float[][] axes = axes(die, turn, dx, dy);
        float r = side / 2, low = (Math.abs(axes[0][2]) + Math.abs(axes[1][2]) + Math.abs(axes[2][2])) * r;
        float up = y - (low + hop) * COS, lift = 1 / (1 + hop / 130);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Look.alpha(INK, .34f * lift));
        float wide = side * (.62f + .5f * (1 - lift));
        c.drawOval(x - wide + hop * .3f + side * .1f, y - wide * .62f, x + wide + hop * .3f + side * .16f, y + wide * .66f, paint);
        for (int k = 0; k < 3; k++) for (int s = -1; s <= 1; s += 2) {
            float[] n = axes[k];
            if (s * (n[1] * -COS + n[2] * SIN) <= .02f) continue; // turned away
            // opposite faces add up to seven; axis 2 carries the result
            int value = k == 2 ? values[die] : side(values[die], k);
            face(c, x, up, r, n, axes[(k + 1) % 3], axes[(k + 2) % 3], s, s > 0 ? value : 7 - value);
        }
    }

    private static int side(int top, int k) {
        int a = top == 1 || top == 6 ? 2 : 1, b = top == 3 || top == 4 ? 2 : 3;
        return k == 0 ? a : b;
    }

    /** The three directions of the cube: turned on itself, then rolled back by what is left. */
    private float[][] axes(int die, float turn, float dx, float dy) {
        float cy = (float) Math.cos(yaw[die]), sy = (float) Math.sin(yaw[die]);
        float[][] a = {{cy, sy, 0}, {-sy, cy, 0}, {0, 0, 1}};
        float ct = (float) Math.cos(-turn), st = (float) Math.sin(-turn), ax = -dy, ay = dx * -1; // rolls the way it goes
        float n = (float) Math.hypot(ax, ay);
        ax /= n;
        ay /= n;
        for (int i = 0; i < 3; i++) {
            float vx = a[i][0], vy = a[i][1], vz = a[i][2], dot = (ax * vx + ay * vy) * (1 - ct);
            a[i] = new float[] {vx * ct + ay * vz * st + ax * dot, vy * ct - ax * vz * st + ay * dot, vz * ct + (ax * vy - ay * vx) * st};
        }
        return a;
    }

    private void face(Canvas c, float x, float y, float r, float[] n, float[] u, float[] v, int s, int value) {
        float light = Math.max(0, s * (n[0] * LIGHT[0] + n[1] * LIGHT[1] + n[2] * LIGHT[2]));
        int color = Look.mix(0xFF9C8A6C, 0xFFFFF7E6, Math.min(1, .18f + .9f * light));
        for (int i = 0; i < 3; i++) {
            float px = s * n[0] + from[i * 2] * u[0] + from[i * 2 + 1] * v[0], py = s * n[1] + from[i * 2] * u[1] + from[i * 2 + 1] * v[1],
                    pz = s * n[2] + from[i * 2] * u[2] + from[i * 2 + 1] * v[2];
            to[i * 2] = x + px * r;
            to[i * 2 + 1] = y - (py * SIN + pz * COS) * r;
        }
        flat.setPolyToPoly(from, 0, to, 0, 3);
        c.save();
        c.concat(flat);
        paint.setColor(Look.mix(color, Color.BLACK, .16f)); // the worn edge
        c.drawRoundRect(-1.005f, -1.005f, 1.005f, 1.005f, .2f, .2f, paint);
        paint.setColor(color);
        c.drawRoundRect(-.93f, -.93f, .93f, .93f, .34f, .34f, paint);
        paint.setColor(value == 1 ? 0xFFD8402A : INK);
        for (float[] p : PIPS[value - 1]) c.drawCircle(p[0] * .5f, p[1] * .5f, value == 1 ? .27f : .185f, paint);
        c.restore();
    }
}
