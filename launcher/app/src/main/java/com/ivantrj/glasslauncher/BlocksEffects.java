package com.ivantrj.glasslauncher;

import android.graphics.Canvas;
import android.graphics.Paint;

import java.util.Random;

/**
 * What a full row sets off: its squares burst, the points fly up, and a combo builds a tower
 * beside the well, one storey for each piece in a row that clears something.
 */
final class BlocksEffects {

    private static final int BITS = 96, STOREYS = 7;
    private static final float GRAVITY = .0021f; // px per ms²
    private static final String[] ROWS = {"", "", "Double", "Triple", "Quadruple"};
    private static final int[] HEAT = {0xFF3AA893, 0xFFFFC765, 0xFFF08A2C, 0xFFEF4A26, 0xFF7A5FE0};

    private final Look look;
    private final Random random = new Random();
    private final float[] x = new float[BITS], y = new float[BITS], vx = new float[BITS], vy = new float[BITS], life = new float[BITS], size = new float[BITS];
    private final int[] color = new int[BITS];
    private int nextBit;
    private String title = "", gained = "";
    private float titleLife, titleY, flash;
    private int combo;
    private float comboLife, pop; // the tower stays while the combo can go on
    private boolean ending;

    BlocksEffects(Look look) { this.look = look; }

    /** One square goes: two or three bits thrown up and away from the middle. */
    void burst(float cx, float cy, int tint, int bits, float strength) {
        for (int i = 0; i < bits; i++) {
            int b = nextBit++ % BITS;
            x[b] = cx;
            y[b] = cy;
            vx[b] = (random.nextFloat() - .5f) * 1.1f * strength;
            vy[b] = -(.25f + random.nextFloat() * .6f) * strength;
            size[b] = 10 + random.nextFloat() * 14;
            color[b] = tint;
            life[b] = 1;
        }
    }

    void cleared(BlocksGame g, float middle) {
        title = g.clean ? "Tableau vide !" : g.twice ? "Encore quatre !" : ROWS[g.full.size()];
        gained = "+" + BlocksPainter.points(g.gained);
        titleLife = 1;
        titleY = middle;
        flash = g.full.size() == 4 || g.clean ? 1 : 0;
        combo = g.combo;
        if (combo > 1) pop = 1;
        comboLife = 1;
        ending = false;
    }

    void comboOver() { ending = true; }

    void step(float dt) {
        for (int b = 0; b < BITS; b++) {
            if (life[b] <= 0) continue;
            life[b] -= dt / 900;
            vy[b] += GRAVITY * dt;
            x[b] += vx[b] * dt;
            y[b] += vy[b] * dt;
        }
        titleLife = Math.max(0, titleLife - dt / 1300);
        flash = GameScreen.ease(flash, 0, dt, 110);
        pop = GameScreen.ease(pop, 0, dt, 130);
        if (ending) comboLife = Math.max(0, comboLife - dt / 450);
    }

    void draw(Canvas c, float wellX, float wellY, float wellW, float wellH) {
        if (flash > 0) look.rect(c, wellX, wellY, wellW, wellH, Look.alpha(Look.CREAM, .55f * flash));
        for (int b = 0; b < BITS; b++) {
            if (life[b] <= 0) continue;
            float s = size[b] * Math.min(1, life[b] * 2);
            look.block(c, x[b] - s / 2, y[b] - s / 2, s, s, s * .3f, color[b]);
        }
        if (titleLife > 0) {
            float in = Math.min(1, (1 - titleLife) * 9), rise = (1 - titleLife) * 120, alpha = Math.min(1, titleLife * 3);
            float middle = wellX + wellW / 2, at = Math.max(wellY + 190, titleY) - rise;
            c.save();
            c.scale(1.5f - .5f * in, 1.5f - .5f * in, middle, at);
            outlined(c, title, middle, at, 84, alpha);
            outlined(c, gained, middle, at + (title.isEmpty() ? 0 : 74), 64, alpha);
            c.restore();
        }
        if (combo > 1 && comboLife > 0) tower(c);
    }

    private void outlined(Canvas c, String s, float x, float y, float size, float alpha) {
        look.title(c, s, x + 5, y + 5, size, Look.alpha(Look.INK, alpha), Paint.Align.CENTER);
        look.title(c, s, x, y, size, Look.alpha(Look.CREAM, alpha), Paint.Align.CENTER);
    }

    /** Between the sky and the records: "×4" on top of its storeys, hotter as it grows. */
    private void tower(Canvas c) {
        int hot = HEAT[Math.min(HEAT.length - 1, combo - 2)], storeys = Math.min(STOREYS, combo);
        float floor = 392, sink = (1 - comboLife) * 60, w = 62;
        for (int i = 0; i < storeys; i++) {
            float h = 26 + i * 16 + (i == storeys - 1 ? 40 * pop : 0);
            look.block(c, 1326 + i * (w + 6), floor - h * comboLife, w, h * comboLife, 12, HEAT[Math.min(HEAT.length - 1, Math.max(0, i - 1))]);
        }
        c.save();
        c.scale(1 + .5f * pop, 1 + .5f * pop, 1420, 220);
        look.solidTitle(c, "×" + combo, 1326, 232 + sink, 170, Look.alpha(Look.CREAM, comboLife), Look.alpha(hot, comboLife));
        c.restore();
        look.title(c, "Combo", combo < 10 ? 1494 : 1590, 232 + sink, 60, Look.alpha(Look.CREAM, comboLife), Paint.Align.LEFT);
    }
}
