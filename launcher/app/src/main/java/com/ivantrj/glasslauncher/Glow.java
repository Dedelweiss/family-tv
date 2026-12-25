package com.ivantrj.glasslauncher;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.os.SystemClock;

/**
 * The great moments of a game colour the whole screen, mostly its edges: a light strip behind the TV follows them.
 * One slow wave, never a flash, and never two in a row: it must not tire anyone. Silent until opened by GamesActivity.
 */
final class Glow {

    static final int GOLD = 0xFFFFB52E, FIRE = 0xFFFF6A1E, ICE = 0xFF4FC3E8, NIGHT = 0xFFA01428;
    static final long APART = 3000;
    private static final float RISE = 260, HOLD = 160, FALL = 1100, EDGE = 300;
    private static final String KEY = "glow";

    private static final Paint side = new Paint();
    private static boolean on;
    private static int color;
    private static long since = -APART;

    private Glow() {}

    static void open(Context context) { on = prefs(context).getBoolean(KEY, true); }

    static void show(int c) {
        long now = SystemClock.uptimeMillis();
        if (!on || now - since < APART) return;
        color = c;
        since = now;
    }

    static boolean moving() { return on && SystemClock.uptimeMillis() - since < RISE + HOLD + FALL; }

    static boolean on() { return on; }

    static void toggle(Context context) {
        on = !on;
        prefs(context).edit().putBoolean(KEY, on).apply();
        since = -APART;
        show(GOLD); // what it looks like
    }

    /** From 0 to 1 and back, {@code t} ms after the beginning, without a corner. */
    static float strength(float t) {
        if (t < 0 || t >= RISE + HOLD + FALL) return 0;
        float s = t < RISE ? t / RISE : t < RISE + HOLD ? 1 : 1 - (t - RISE - HOLD) / FALL;
        return s * s * (3 - 2 * s);
    }

    static void draw(Canvas c) {
        if (!moving()) return;
        float s = strength(SystemClock.uptimeMillis() - since);
        c.drawColor(Look.alpha(color, .13f * s));
        int strong = Look.alpha(color, .8f * s), none = Look.alpha(color, 0);
        edge(c, 0, 0, EDGE, Look.H, 0, 0, EDGE, 0, strong, none);
        edge(c, Look.W - EDGE, 0, Look.W, Look.H, Look.W, 0, Look.W - EDGE, 0, strong, none);
        edge(c, 0, 0, Look.W, EDGE * .7f, 0, 0, 0, EDGE * .7f, strong, none);
        edge(c, 0, Look.H - EDGE * .7f, Look.W, Look.H, 0, Look.H, 0, Look.H - EDGE * .7f, strong, none);
    }

    private static void edge(Canvas c, float l, float t, float r, float b, float x0, float y0, float x1, float y1, int from, int to) {
        side.setShader(new LinearGradient(x0, y0, x1, y1, from, to, Shader.TileMode.CLAMP));
        c.drawRect(l, t, r, b, side);
    }

    private static SharedPreferences prefs(Context context) { return context.getSharedPreferences("games", Context.MODE_PRIVATE); }
}
