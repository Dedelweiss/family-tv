package com.ivantrj.glasslauncher;

import android.graphics.Canvas;
import android.graphics.Paint;

/** The two seas, their ships and what falls on them. */
final class SeaPainter {

    static final float LEFT = 112, RIGHT = 788, TOP = 250, S = 58; // S: one square
    private static final int N = SeaGame.SIZE, WATER = 0xFF2A86AC, WATER_2 = 0xFF2F8FB5, EDGE = 0xFF14506B, FOAM = 0xFFE9F6F2;

    private final Look look;

    SeaPainter(Look look) { this.look = look; }

    /** state: a word instead of the ships still afloat; aimed: the shells fall here now. */
    void sea(Canvas c, float x, String name, String pawn, SeaGame.Fleet f, boolean open, String state, boolean aimed) {
        float room = pawn == null ? 0 : 92;
        if (pawn != null) look.piece(c, pawn, x + 40, 178, 104);
        look.titleFit(c, name, x + room, 140, 56, 560 - room, Look.INK, Paint.Align.LEFT);
        int left = f.afloat();
        look.say(c, state != null ? state : left == 0 ? "Plus rien à flot" : left == 1 ? "Un bateau à flot" : left + " bateaux à flot", x + room, 182, 30, Look.INK, Paint.Align.LEFT);
        look.shadow(c, x - 12, TOP + N * S + 12, N * S + 24, 50);
        look.block(c, x - 12, TOP - 12, N * S + 24, N * S + 24, 20, aimed ? Look.PLAYERS[0] : EDGE);
        for (int i = 0; i < SeaGame.CELLS; i++) look.rect(c, x + i % N * S, TOP + i / N * S, S, S, (i % N + i / N) % 2 == 0 ? WATER : WATER_2);
        for (int i = 0; i < N; i++) {
            look.say(c, String.valueOf((char) ('A' + i)), x + (i + .5f) * S, TOP + N * S + 46, 24, Look.CREAM, Paint.Align.CENTER);
            look.say(c, String.valueOf(i + 1), x - 22, TOP + (i + .5f) * S + 9, 26, Look.INK, Paint.Align.RIGHT);
        }
        for (int k = 0; k < SeaGame.SHIPS; k++) if (f.at[k] >= 0 && state == null | open && (open || f.sunk(k))) ship(c, x, k, f.at[k], f.down[k]);
        for (int i = 0; i < SeaGame.CELLS; i++) mark(c, x + (i % N + .5f) * S, TOP + (i / N + .5f) * S, f.seen(i));
        if (state == null) afloat(c, x, f);
    }

    private void mark(Canvas c, float x, float y, char seen) {
        if (seen == 'o') {
            look.dot(c, x, y, 13, Look.alpha(FOAM, .45f));
            look.dot(c, x, y, 7, FOAM);
        } else if (seen == '!') {
            look.frame(c, x - S / 2 + 4, y - S / 2 + 4, S - 8, S - 8, 5, Power.RADAR.color);
            look.dot(c, x, y, 9, Power.RADAR.color);
        } else if (seen != '.') look.piece(c, "fire", x, y + S * .42f, seen == '#' ? S * .72f : S * .95f);
    }

    /** Under the sea, the fleet in small: those that are sunk fade. */
    private void afloat(Canvas c, float x, SeaGame.Fleet f) {
        float at = x;
        for (int k = 0; k < SeaGame.SHIPS; k++) {
            float w = SeaGame.LENGTHS[k] * 30;
            look.piece(c, "ship" + k, at + w / 2, 938 + w / 2, w);
            if (f.sunk(k)) look.rect(c, at, 934, w, 6, Look.PLAYERS[0]);
            at += w + 18;
        }
    }

    private void ship(Canvas c, float x, int k, int at, boolean down) {
        float side = SeaGame.LENGTHS[k] * S, cx = x + at % N * S + (down ? S : side) / 2, cy = TOP + at / N * S + (down ? side : S) / 2;
        look.piece(c, (down ? "shipdown" : "ship") + k, cx, cy + side * .47f, side);
    }

    /** Placing with the remote: the square chosen, or the ship in hand. */
    void hand(Canvas c, float x, int held, int at, boolean down, boolean fits, int cursor) {
        if (held >= 0) {
            for (int i = 0; i < SeaGame.LENGTHS[held]; i++) {
                int cell = SeaGame.Fleet.cell(held, at, down, i);
                look.rect(c, x + cell % N * S, TOP + cell / N * S, S, S, Look.alpha(fits ? Look.PLAYERS[1] : Look.PLAYERS[0], .75f));
            }
            ship(c, x, held, at, down);
        } else if (cursor >= 0) look.frame(c, x + cursor % N * S + 3, TOP + cursor / N * S + 3, S - 6, S - 6, 6, Look.PLAYERS[1]);
    }

    void buttons(Canvas c, int focus) {
        look.solidTitle(c, "À vos", LEFT, 330, 130, Look.INK, Look.PLAYERS[0]);
        look.solidTitle(c, "postes", LEFT, 450, 130, Look.INK, Look.PLAYERS[0]);
        String[] labels = {"Commencer", "Mélanger la flotte"};
        for (int i = 0; i < 2; i++) {
            boolean on = focus == i;
            float y = 540 + i * 150;
            look.block(c, LEFT, y - (on ? 8 : 0), 540, 110, on ? 26 : 18, on ? i == 0 ? Look.PLAYERS[0] : Look.PLAYERS[1] : Look.SLAB);
            look.titleFit(c, labels[i], LEFT + 34, y + 74 - (on ? 8 : 0), 58, 480, on && i == 1 ? Look.INK : Look.CREAM, Paint.Align.LEFT);
        }
    }

    void target(Canvas c, float x, int cell, boolean done) {
        float cx = x + (cell % N + .5f) * S, cy = TOP + (cell / N + .5f) * S;
        int color = done ? Look.SLAB : Look.PLAYERS[1];
        look.rect(c, x, cy - 2, N * S, 4, Look.alpha(color, .5f));
        look.rect(c, cx - 2, TOP, 4, N * S, Look.alpha(color, .5f));
        look.frame(c, cx - S / 2 + 2, cy - S / 2 + 2, S - 4, S - 4, 7, color);
    }

    /** t from 0 to 1: in the air; from 1 to 2: the splash or the blast. */
    void shell(Canvas c, float from, float to, int cell, float t, int result) {
        float x = to + (cell % N + .5f) * S, y = TOP + (cell / N + .5f) * S, x0 = from + N * S / 2, y0 = TOP + N * S / 2;
        if (t < 1) {
            float px = x0 + (x - x0) * t, py = y0 + (y - y0) * t, up = 260 * 4 * t * (1 - t);
            look.dot(c, px, py, 9 + 6 * (1 - Math.abs(2 * t - 1)), Look.alpha(Look.INK, .35f));
            look.dot(c, px, py - up, 11 + 13 * 4 * t * (1 - t), Look.INK);
            look.dot(c, px - 4, py - up - 5, 3 + 4 * 4 * t * (1 - t), 0xFF55776C);
            return;
        }
        float b = Math.min(1, t - 1), out = 1 - (1 - b) * (1 - b);
        boolean miss = result == SeaGame.MISS;
        float size = miss ? 1 : result == SeaGame.SUNK ? 2.4f : 1.5f;
        look.dot(c, x, y, S * size * (.3f + out), Look.alpha(miss ? FOAM : Look.PLAYERS[0], .55f * (1 - b)));
        look.dot(c, x, y, S * size * (.2f + .6f * out), Look.alpha(miss ? 0xFFFFFFFF : Look.PLAYERS[1], .8f * (1 - b)));
        for (int i = 0; i < 10; i++) {
            double a = i * Math.PI / 5 + cell;
            float far = S * size * (.4f + (i % 3) * .22f) * out;
            look.dot(c, x + far * (float) Math.cos(a), y + far * .7f * (float) Math.sin(a) - S * size * 2.4f * b * (1 - b), (miss ? 7 : 9) * (1 - b * .8f), miss ? FOAM : i % 2 == 0 ? Look.PLAYERS[1] : Look.PLAYERS[0]);
        }
    }
}
