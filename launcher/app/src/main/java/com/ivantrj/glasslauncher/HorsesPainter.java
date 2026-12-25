package com.ivantrj.glasslauncher;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;

import java.util.ArrayList;
import java.util.List;

/** Draws the petits chevaux: four stables, the round, the ladders to the cup, and the horses. */
final class HorsesPainter {

    private static final float CELL = 64, X = 480, Y = 58;
    private static final int LAWN = 0xFF2F7A52;

    /** A horse thrown to where it now stands: back in the stable, or elsewhere after a surprise. */
    private static final class Flight {
        int player, horse;
        float x, y, t;
    }

    private final Look look;
    private final Party party;
    private final Bitmap board = Bitmap.createBitmap(1040, 1040, Bitmap.Config.ARGB_8888); // it never changes
    private final List<Flight> flights = new ArrayList<>();
    private float beat;
    private boolean held;

    HorsesPainter(Look look, Party party, HorsesGame g) {
        this.look = look;
        this.party = party;
        lay(g);
    }

    /** The board of a new game: its surprises are elsewhere. */
    void lay(HorsesGame g) {
        Canvas c = new Canvas(board);
        c.translate(40 - X, 40 - Y);
        lay(c, g);
        for (java.util.Map.Entry<Integer, Power> s : g.special.entrySet()) {
            float[] at = round(s.getKey());
            look.dot(c, at[0], at[1], 27, Look.mix(s.getValue().color, Look.CREAM, .35f));
            look.piece(c, s.getValue().piece(), at[0], at[1] + 24, 50);
        }
    }

    // ---------------------------------------------------------------- where things are

    /** A cell of the 15 x 15 board turned to a corner: its centre on the screen. */
    private static float[] turned(int corner, float row, float column) {
        for (int i = 0; i < corner; i++) {
            float r = row;
            row = column;
            column = 14 - r;
        }
        return new float[] {X + (column + .5f) * CELL, Y + (row + .5f) * CELL};
    }

    private static float[] round(int square) {
        int n = square % HorsesGame.QUARTER, corner = square / HorsesGame.QUARTER;
        return n < 7 ? turned(corner, 6, n) : n < 13 ? turned(corner, 12 - n, 6) : turned(corner, 0, 7);
    }

    static float[] place(HorsesGame g, int player, int horse, int at) {
        int corner = g.corner[player];
        if (at == HorsesGame.STABLE) {
            float[] middle = turned(corner, 2.5f, 2.5f);
            return new float[] {middle[0] + (g.rules.horses == 1 ? 0 : horse % 2 * 2 - 1) * 82, middle[1] + (g.rules.horses <= 2 ? 84 : horse < 2 ? 30 : 126)};
        }
        if (at == HorsesGame.CUP) return new float[] {X + 7.5f * CELL + (horse - 1.5f) * 30, Y + 7.5f * CELL + 22 + player * 6};
        return at > HorsesGame.FOOT ? turned(corner, 7, at - HorsesGame.FOOT) : round(g.square(player, at));
    }

    // ---------------------------------------------------------------- the board, once

    private void lay(Canvas c, HorsesGame g) {
        look.block(c, X - 18, Y - 18, 15 * CELL + 36, 15 * CELL + 36, 20, 0xFF6E3A24);
        look.rect(c, X - 4, Y - 4, 15 * CELL + 8, 15 * CELL + 8, LAWN);
        for (int i = 0; i < 4; i++) stable(c, g, i);
        for (int s = 0; s < HorsesGame.ROUND; s++) {
            int owner = s % HorsesGame.QUARTER == 0 ? player(g, s / HorsesGame.QUARTER) : -1;
            disc(c, round(s), owner >= 0 ? Look.player(owner) : 0xFFFFF1D2, null);
        }
        for (int p = 0; p < g.pos.length; p++) for (int n = 1; n <= 6; n++) disc(c, turned(g.corner[p], 7, n), Look.player(p), String.valueOf(n));
        look.dot(c, X + 7.5f * CELL, Y + 7.5f * CELL, 34, 0xFF1D5A3C);
        look.piece(c, "trophy", X + 7.5f * CELL, Y + 7.5f * CELL + 30, 84);
    }

    private static int player(HorsesGame g, int corner) {
        for (int p = 0; p < g.corner.length && p < g.pos.length; p++) if (g.corner[p] == corner) return p;
        return -1;
    }

    private void disc(Canvas c, float[] at, int color, String text) {
        look.dot(c, at[0] + 2, at[1] + 6, 27, Look.alpha(Look.INK, .4f));
        look.dot(c, at[0], at[1] + 3, 27, Look.mix(color, Look.INK, .4f));
        look.dot(c, at[0], at[1], 27, color);
        if (text != null) look.title(c, text, at[0], at[1] + 14, 38, Look.readableOn(color), Paint.Align.CENTER);
    }

    /** A coloured yard with its fence, and straw on the ground. */
    private void stable(Canvas c, HorsesGame g, int corner) {
        int p = player(g, corner), color = p < 0 ? 0xFF276747 : Look.player(p);
        float[] m = turned(corner, 2.5f, 2.5f);
        float s = 5.4f * CELL, x = m[0] - s / 2, y = m[1] - s / 2;
        look.block(c, x, y, s, s, 10, color);
        look.rect(c, x + 16, y + 78, s - 32, s - 94, p < 0 ? 0xFF225C40 : 0xFFE8C77E);
        if (p < 0) return;
        for (int i = 0; i < 46; i++) { // straw
            float sx = x + 26 + i * 71 % (s - 70), sy = y + 92 + i * 47 % (s - 124);
            look.rect(c, sx, sy, 14 + i % 3 * 6, 3, i % 2 == 0 ? 0xFFF6DD9E : 0xFFCDA557);
        }
        for (int i = 0; i < 8; i++) look.block(c, x + 14 + i * (s - 40) / 7, y + 64, 12, 40, 3, Look.CREAM); // the fence
        look.rect(c, x + 14, y + 72, s - 28, 8, Look.CREAM);
        look.rect(c, x + 14, y + 88, s - 28, 7, Look.CREAM);
        look.piece(c, party.pawn(p), x + s - 46, y + 62, 84);
        look.titleFit(c, party.names[p], x + 20, y + 48, 42, s - 116, Look.readableOn(color), Paint.Align.LEFT);
    }

    // ---------------------------------------------------------------- each frame

    /** While a surprise is shown, nothing else moves. */
    void hold() { held = true; }

    boolean moving() { return !flights.isEmpty(); }

    void send(HorsesGame g, int player, int horse, int from) {
        float[] at = place(g, player, horse, from);
        Flight f = new Flight();
        f.player = player;
        f.horse = horse;
        f.x = at[0];
        f.y = at[1];
        flights.add(f);
    }

    /** {@code can}: the horses that may move, {@code chosen} one of them; {@code to}: where it would stop, or -1. */
    void draw(Canvas c, HorsesGame g, Walker walker, int walking, List<Integer> can, int chosen, int to, float dt) {
        beat += dt;
        look.sheet(c, board, X - 40, Y - 40, 1040, 1040);
        if (to >= 0) {
            float[] t = to == HorsesGame.CUP ? new float[] {X + 7.5f * CELL, Y + 7.5f * CELL} : place(g, g.turn, chosen, to);
            look.dot(c, t[0], t[1], 34, Look.alpha(Look.CREAM, .9f));
            look.dot(c, t[0], t[1], 25, Look.player(g.turn));
        }
        List<float[]> all = new ArrayList<>(); // x, floor, lift, player, size, turned to the right
        for (int p = 0; p < g.pos.length; p++) for (int h = 0; h < g.rules.horses; h++) {
            if (flying(p, h)) continue;
            boolean goes = p == g.turn && h == walking && walker.walking();
            float[] at = goes ? between(g, p, h, walker) : place(g, p, h, g.pos[p][h]);
            float lift = goes ? 34 * (float) Math.sin(walker.part() * Math.PI) : p == g.turn && h == chosen && can != null ? 16 : 0;
            all.add(new float[] {at[0], at[1] + 18, lift, p, g.pos[p][h] == HorsesGame.CUP && !goes ? 58 : g.pos[p][h] == HorsesGame.STABLE && !goes ? 112 : 92, right(g, p, h, goes ? walker.last() : g.pos[p][h], goes ? walker.next() : -1) ? 1 : 0});
        }
        for (int i = flights.size() - 1; i >= 0; i--) fly(g, flights.get(i), held ? 0 : dt, all);
        held = false;
        all.sort((a, b) -> Float.compare(a[1], b[1])); // the nearer ones in front
        for (float[] h : all) {
            look.footing(c, h[0], h[1], h[4] * (1 - h[2] / 400));
            c.save();
            if (h[5] > 0) c.scale(-1, 1, h[0], 0); // drawn facing left
            look.piece(c, "horse" + (int) h[3], h[0], h[1] - h[2], h[4]);
            c.restore();
        }
    }

    /** A horse looks where it goes; in the stable, towards the cup. */
    private static boolean right(HorsesGame g, int p, int h, int at, int to) {
        if (at == HorsesGame.STABLE || at == HorsesGame.CUP) return place(g, p, h, HorsesGame.STABLE)[0] < 960;
        float x = place(g, p, h, at)[0], next = place(g, p, h, to >= 0 ? to : at + 1)[0];
        return next == x ? x < 960 : next > x;
    }

    private boolean flying(int player, int horse) {
        for (Flight f : flights) if (f.player == player && f.horse == horse) return true;
        return false;
    }

    private void fly(HorsesGame g, Flight f, float dt, List<float[]> all) {
        f.t = Math.min(1, f.t + dt / 800);
        float[] home = place(g, f.player, f.horse, g.pos[f.player][f.horse]);
        float t = f.t * f.t * (3 - 2 * f.t);
        all.add(new float[] {f.x + (home[0] - f.x) * t, f.y + (home[1] - f.y) * t + 18, 190 * (float) Math.sin(f.t * Math.PI), f.player, 92, home[0] > f.x ? 1 : 0});
        if (f.t >= 1) flights.remove(f);
    }

    private static float[] between(HorsesGame g, int p, int h, Walker w) {
        float[] a = place(g, p, h, w.last()), b = place(g, p, h, w.next());
        return new float[] {a[0] + (b[0] - a[0]) * w.part(), a[1] + (b[1] - a[1]) * w.part()};
    }
}
