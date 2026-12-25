package com.ivantrj.glasslauncher;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/**
 * A surprise comes out: it leaps from where it was hidden to the middle of the screen, says what it does,
 * then falls on its target. The game does its part at that very moment.
 */
final class PowerShow {

    private static final float RISE = 380, HOLD = 1500, FALL = 300, AFTER = 520, X = 960, FLOOR = 640, SIZE = 400;

    private final Look look;
    private final Path path = new Path();
    private Power power;
    private String line = "";
    private float time, fromX, fromY, toX, toY;
    private Runnable then;
    private boolean fallen;

    PowerShow(Look look) { this.look = look; }

    boolean on() { return power != null; }

    void clear() { power = null; }

    /** {@code then}: what it does, once it has fallen on its target. */
    void start(Power power, String line, float fromX, float fromY, float toX, float toY, Runnable then) {
        this.power = power;
        this.line = line;
        this.fromX = fromX;
        this.fromY = fromY;
        this.toX = toX;
        this.toY = toY;
        this.then = then;
        time = 0;
        fallen = false;
        Sounds.play("bonus");
    }

    void step(float dt) {
        if (power == null) return;
        float was = time;
        time += dt;
        if (was < RISE && time >= RISE && power != Power.BOMB) Sounds.play(power.sound);
        if (!fallen && time >= RISE + HOLD + FALL) {
            fallen = true;
            Glow.show(power.color);
            if (power == Power.BOMB) Sounds.play(power.sound);
            else Sounds.play("land");
            then.run();
        }
        if (time >= RISE + HOLD + FALL + AFTER) power = null;
    }

    /** How far the table trembles, in pixels, sideways: under the lightning and when something falls. */
    float shake() {
        if (power == null) return 0;
        float left = fallen ? 1 - (time - RISE - HOLD - FALL) / AFTER : power == Power.BOLT && time > RISE ? 1 - (time - RISE) / 500 : 0;
        return left <= 0 ? 0 : left * (power == Power.BOMB ? 22 : 10) * (float) Math.sin(time * .09);
    }

    void draw(Canvas c) {
        if (power == null) return;
        float in = Math.min(1, time / RISE), out = Math.max(0, Math.min(1, (time - RISE - HOLD) / FALL)), after = Math.max(0, (time - RISE - HOLD - FALL) / AFTER);
        if (after > 0) {
            burst(c, after);
            return;
        }
        look.rect(c, 0, 0, Look.W, Look.H, Look.alpha(Look.INK, .62f * in * (1 - out)));
        if (out == 0) rays(c, in);
        float up = back(in), x = fromX + (X - fromX) * up, y = fromY + (FLOOR - fromY) * up, size = 60 + (SIZE - 60) * up;
        if (out > 0) {
            float t = out * out;
            x = X + (toX - X) * t;
            y = FLOOR + (toY + 50 - FLOOR) * t;
            size = SIZE + (110 - SIZE) * t;
        }
        figure(c, x, y, size, time - RISE);
        if (in < 1 || out > 0) return;
        float w = look.titleWidth(power.title, 170);
        look.solidTitle(c, power.title, X - w / 2, 830, 170, power.color, Look.INK);
        look.titleFit(c, line, X, 920, 58, 1500, Look.CREAM, Paint.Align.CENTER);
    }

    /** Goes a little too far, then comes back. */
    private static float back(float t) {
        float u = t - 1;
        return 1 + 2.7f * u * u * u + 1.7f * u * u;
    }

    /** Each one moves in its own way. */
    private void figure(Canvas c, float x, float floor, float size, float t) {
        c.save();
        float middle = floor - size / 2;
        if (t > 0) {
            float s = t / 1000;
            switch (power) {
                case SHEEP: case CARROT: c.translate(0, -size * .14f * Math.abs((float) Math.sin(s * 7))); break;
                case TWISTER: c.scale(1 + .1f * (float) Math.sin(s * 19), 1, x, middle); c.translate(size * .07f * (float) Math.sin(s * 9), 0); break;
                case BOMB: c.rotate(2 + 5 * Math.min(1, s) * (float) Math.sin(s * 40), x, floor); break;
                case SPRING: c.scale(1 + .06f * (float) Math.sin(s * 14), 1 - .16f * (float) Math.sin(s * 14), x, floor); break;
                case POTION: case CLOVER: c.rotate(9 * (float) Math.sin(s * 6), x, middle); break;
                case BOLT: if (t < 520) lightning(c, x, middle, t); break;
                default: float k = 1 + .05f * (float) Math.sin(s * 8); c.scale(k, k, x, middle);
            }
        }
        look.piece(c, power.piece(), x, floor, size);
        c.restore();
    }

    private void rays(Canvas c, float in) {
        float turn = time * .012f, far = 520 * in;
        c.save();
        c.rotate(turn, X, FLOOR - SIZE / 2);
        for (int i = 0; i < 12; i++) {
            double a = i * Math.PI / 6;
            path.rewind();
            path.moveTo(X, FLOOR - SIZE / 2);
            path.lineTo(X + far * (float) Math.cos(a - .11), FLOOR - SIZE / 2 + far * (float) Math.sin(a - .11));
            path.lineTo(X + far * (float) Math.cos(a + .11), FLOOR - SIZE / 2 + far * (float) Math.sin(a + .11));
            path.close();
            look.shape(c, path, Look.alpha(power.color, .3f));
        }
        c.restore();
    }

    /** From the sky to the middle, broken in the same places for the time of one flash. */
    private void lightning(Canvas c, float x, float y, float t) {
        int flash = (int) (t / 130);
        look.rect(c, 0, 0, Look.W, Look.H, Look.alpha(0xFFFFFFFF, .5f * Math.max(0, 1 - t % 130 / 130) * (1 - t / 520)));
        for (int side = 0; side < 2; side++) {
            float at = x + (side == 0 ? -330 : 330), up = -20;
            for (int i = 1; i <= 7; i++) {
                float nx = at + (((i * 37 + flash * 53 + side * 19) % 100) - 50) * 1.6f, ny = i * y / 6;
                path.rewind();
                path.moveTo(at - 11, up);
                path.lineTo(at + 11, up);
                path.lineTo(nx + 9, ny);
                path.lineTo(nx - 9, ny);
                path.close();
                look.shape(c, path, i % 2 == 0 ? power.color : 0xFFFFF4E0);
                at = nx;
                up = ny;
            }
        }
    }

    private void burst(Canvas c, float t) {
        float out = 1 - (1 - t) * (1 - t), big = power == Power.BOMB ? 1.7f : 1;
        look.dot(c, toX, toY, 190 * big * out, Look.alpha(power.color, .5f * (1 - t)));
        look.dot(c, toX, toY, 110 * big * out, Look.alpha(Look.CREAM, .6f * (1 - t)));
        for (int i = 0; i < 16; i++) {
            double a = i * Math.PI / 8 + .3;
            float far = 270 * big * (.55f + i % 3 * .22f) * out;
            look.dot(c, toX + far * (float) Math.cos(a), toY + far * .8f * (float) Math.sin(a) + 150 * t * t, 15 * (1 - t), i % 2 == 0 ? power.color : Look.CREAM);
        }
    }
}
