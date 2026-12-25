package com.ivantrj.glasslauncher;

import android.graphics.Canvas;
import android.graphics.Paint;

/** The time left for a place, in figures and as a bar. In a duel, the first who is sure leaves little to the others. */
final class GeoClock {

    static final float WIDE = 190, RUSH = 15_000;
    private static final float HURRY = 10_000;

    private final float time; // 0 without a limit
    private float left, since;
    private boolean rushed;

    GeoClock(float time) {
        this.time = time;
        restart();
    }

    void restart() {
        left = time;
        rushed = false;
    }

    /** Whether there is an end to wait for. */
    boolean runs() { return time > 0 || rushed; }

    boolean rushed() { return rushed; }

    /** Somebody has decided: 15 seconds for the others. */
    void rush() {
        if (rushed || time > 0 && left <= RUSH) return;
        rushed = true;
        since = 0;
        left = RUSH;
        Sounds.play("rush");
        Glow.show(Glow.FIRE);
    }

    /** Ms between two beats: one a second, then faster and faster once somebody has decided. */
    static float beat(float left, boolean rushed) {
        if (!rushed) return left > HURRY ? 0 : 1000;
        return left > 8000 ? 1000 : left > 4000 ? 500 : 250;
    }

    /** True when the time is over. */
    boolean step(float dt) {
        if (!runs() || left <= 0) return false;
        float before = left, beat = beat(left, rushed);
        left -= dt;
        since += dt;
        if (left <= 0) {
            Sounds.play("timeup");
            return true;
        }
        if (beat > 0 && (int) (before / beat) != (int) (left / beat) && (!rushed || since > 900)) { // after the alarm
            if (rushed) Sounds.play("tock", 1, 1 + .5f * (1 - left / RUSH));
            else Sounds.play("tick");
        }
        return false;
    }

    int seconds() { return Math.max(0, (int) Math.ceil(left / 1000)); }

    boolean hurry() { return runs() && (rushed || left < HURRY); }

    String text() { return text(left); }

    /** "1:42". */
    static String text(float ms) {
        int s = Math.max(0, (int) Math.ceil(ms / 1000));
        return s / 60 + ":" + (s % 60 < 10 ? "0" : "") + s % 60;
    }

    void draw(Canvas c, Look look) {
        if (!runs()) return;
        float jump = rushed ? Math.max(0, 1 - since / 700) : 0, x = Look.W - 96 - WIDE, up = 26 * jump * jump;
        look.block(c, x - up, 56 - up / 2, WIDE + 2 * up, 96 + up, 12, hurry() ? Look.PLAYERS[0] : Look.SLAB);
        look.title(c, text(), x + WIDE / 2, 127 + up / 3, 64 + up / 2, Look.CREAM, Paint.Align.CENTER);
        look.rect(c, 0, Look.H - 14, Look.W, 14, Look.alpha(Look.INK, .6f));
        look.rect(c, 0, Look.H - 14, Look.W * Math.max(0, left / (rushed ? RUSH : time)), 14, hurry() ? Look.PLAYERS[0] : Look.PLAYERS[1]);
    }
}
