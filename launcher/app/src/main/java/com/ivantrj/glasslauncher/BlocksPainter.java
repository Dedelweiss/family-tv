package com.ivantrj.glasslauncher;

import android.graphics.Canvas;
import android.graphics.Paint;

import java.text.NumberFormat;
import java.util.Locale;

/** Draws a game of Blocs: the well, the next piece, the score and the family's records. */
final class BlocksPainter {

    private static final int[] COLORS = {0xFFFFF4E0, 0xFFFFC765, 0xFF7A5FE0, 0xFF86BD68, 0xFFEF4A26, 0xFF2E86D1, 0xFFF08A2C, 0xFF6F8A80};
    private static final int CELL = 46, X = 730, Y = 76, WIDTH = BlocksGame.W * CELL, HEIGHT = BlocksGame.H * CELL;
    private static final int SLAB = 0xFF12392F;

    private final Look look;
    private final Records records;
    private final BlocksEffects effects;
    private float slideX, slideY, bump; // what is left of a movement, eased to zero

    BlocksPainter(Look look, Records records) {
        this.look = look;
        this.records = records;
        effects = new BlocksEffects(look);
    }

    void newPiece() { slideX = slideY = 0; }

    void slid(int dx) { slideX -= dx * CELL; }

    void fell() { slideY = Math.max(-CELL, slideY - CELL); }

    /** The well gives a little under the piece. */
    void landed(float weight) { bump = weight; }

    /** The full rows burst: harder with each row, and with the combo. */
    void cleared(BlocksGame g) {
        float strength = Math.min(1.7f, .75f + .14f * g.full.size() + .1f * g.combo);
        for (int r : g.full) {
            for (int k = 0; k < BlocksGame.W; k++) {
                effects.burst(X + (k + .5f) * CELL, Y + (r + .5f) * CELL, COLORS[g.cells[r][k] - 1], g.full.size() < 3 ? 3 : 2, strength);
            }
        }
        effects.cleared(g, Y + g.full.get(0) * CELL);
        bump = 6 + 5 * g.full.size() + 2 * Math.min(6, g.combo);
    }

    void comboOver() { effects.comboOver(); }

    static String points(int n) { return NumberFormat.getIntegerInstance(Locale.FRANCE).format(n); }

    /** {@code clearing}: how far the full rows are gone, from 0 to 1. */
    void draw(Canvas c, BlocksGame g, float dt, float clearing) {
        slideX = GameScreen.ease(slideX, 0, dt, 28);
        slideY = GameScreen.ease(slideY, 0, dt, 28);
        bump = GameScreen.ease(bump, 0, dt, 70);
        c.save();
        c.translate(0, bump);
        drawWell(c, g, clearing);
        c.restore();
        drawScore(c, g);
        drawRecords(c, g);
        effects.step(dt);
        effects.draw(c, X, Y, WIDTH, HEIGHT);
    }

    private void drawWell(Canvas c, BlocksGame g, float clearing) {
        look.shadow(c, X, Y + HEIGHT, WIDTH, 120);
        look.block(c, X - 14, Y, WIDTH + 28, HEIGHT + 14, 30, SLAB);
        look.rect(c, X, Y, WIDTH, HEIGHT, 0xFF071713);
        for (int i = 1; i < BlocksGame.W; i++) look.rect(c, X + i * CELL, Y, 1, HEIGHT, 0x14FFE9C4);
        for (int r = 0; r < BlocksGame.H; r++) {
            boolean going = g.full.contains(r);
            for (int k = 0; k < BlocksGame.W; k++) {
                if (g.cells[r][k] == 0) continue;
                // A full row turns to light and shrinks away from the middle outwards
                float wait = Math.abs(k - 4.5f) / 9f, gone = going ? Math.max(0, Math.min(1, (clearing - wait) * 2)) : 0;
                cell(c, X + k * CELL, Y + r * CELL, CELL, going ? Look.CREAM : COLORS[g.cells[r][k] - 1], 1 - gone);
            }
        }
        if (g.full.isEmpty() && !g.over) drawPiece(c, g);
    }

    private void drawPiece(Canvas c, BlocksGame g) {
        int land = g.landing();
        c.save();
        c.clipRect(X, Y, X + WIDTH, Y + HEIGHT);
        for (int[] s : BlocksGame.squares(g.kind, g.turn)) {
            look.frame(c, X + (g.x + s[0]) * CELL + 5, Y + (land + s[1]) * CELL + 5, CELL - 10, CELL - 10, 3, Look.alpha(COLORS[g.kind], .55f));
        }
        for (int[] s : BlocksGame.squares(g.kind, g.turn)) {
            cell(c, X + (g.x + s[0]) * CELL + slideX, Y + (g.y + s[1]) * CELL + slideY, CELL, COLORS[g.kind], 1);
        }
        c.restore();
    }

    private void cell(Canvas c, float x, float y, float size, int color, float scale) {
        if (scale <= 0) return;
        float s = (size - 2) * scale, depth = 7 * scale, off = (size - s) / 2;
        look.block(c, x + off, y + off + depth, s - depth, s - depth, depth, color);
    }

    private void drawScore(Canvas c, BlocksGame g) {
        look.shadow(c, 120, 1010, 480, 60);
        look.block(c, 120, 120, 480, 890, 26, SLAB);
        look.title(c, points(g.score), 160, 236, 104, Look.CREAM, Paint.Align.LEFT);
        look.say(c, "points", 160, 288, 34, Look.CREAM, Paint.Align.LEFT);
        look.title(c, g.calm ? "Détente" : "Niveau " + g.level(), 160, 392, 56, Look.PLAYERS[1], Paint.Align.LEFT);
        look.say(c, points(g.rows) + (g.rows > 1 ? " lignes" : " ligne"), 160, 442, 34, Look.CREAM, Paint.Align.LEFT);
        look.say(c, "Pièce suivante", 160, 556, 34, Look.CREAM, Paint.Align.LEFT);
        for (int[] s : BlocksGame.squares(g.next, 0)) cell(c, 160 + s[0] * 72, 590 + s[1] * 72, 72, COLORS[g.next], 1);
        look.say(c, "OK pour tourner", 160, 836, 32, Look.CREAM, Paint.Align.LEFT);
        look.say(c, "Bas pour accélérer", 160, 884, 32, Look.CREAM, Paint.Align.LEFT);
        look.say(c, "Avance rapide pour poser", 160, 932, 32, Look.CREAM, Paint.Align.LEFT);
    }

    /** The family's scores; the one being beaten lights up. */
    private void drawRecords(Canvas c, BlocksGame g) {
        look.shadow(c, 1320, 1010, 480, 60);
        look.block(c, 1320, 420, 480, 590, 26, SLAB);
        look.title(c, "Records", 1360, 512, 56, Look.CREAM, Paint.Align.LEFT);
        if (records.entries.isEmpty()) {
            look.say(c, "Le premier score", 1360, 590, 34, Look.CREAM, Paint.Align.LEFT);
            look.say(c, "sera le vôtre.", 1360, 634, 34, Look.CREAM, Paint.Align.LEFT);
            return;
        }
        int next = -1;
        for (int i = 0; i < records.entries.size(); i++) if (records.entries.get(i).score >= g.score) next = i;
        for (int i = 0; i < records.entries.size(); i++) {
            Records.Entry e = records.entries.get(i);
            int color = i == next ? Look.PLAYERS[1] : i > next ? Look.alpha(Look.CREAM, .6f) : Look.CREAM;
            float y = 606 + i * 84;
            look.titleFit(c, e.name, 1360, y, 52, 230, color, Paint.Align.LEFT);
            look.title(c, points(e.score), 1760, y, 52, color, Paint.Align.RIGHT);
        }
    }
}
