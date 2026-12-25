package com.ivantrj.glasslauncher;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

/** The table seen from above, its balls, the cue and what it aims at. */
final class BilliardPainter {

    static final float X = 118, Y = 226, K = 5.8f;
    private static final float RAIL = 48;
    private static final int WOOD = 0xFF6E3A24, EDGE = 0xFF8A4B2E, CLOTH = 0xFF1C6F9E, NOSE = 0xFF175B83, HOLE = 0xFF0B1512;

    private final Look look;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final RectF box = new RectF();
    private final Path cloth = new Path(), stick = new Path(), grip = new Path(), tip = new Path();
    private final BilliardBall[] balls = new BilliardBall[BilliardTable.BALLS], still = new BilliardBall[BilliardTable.BALLS];
    private final float[] falling = new float[BilliardTable.BALLS]; // 1 to 0 while a ball drops

    BilliardPainter(Look look) {
        this.look = look;
        for (int i = 0; i < balls.length; i++) {
            balls[i] = new BilliardBall(i, look.display);
            still[i] = new BilliardBall(i, look.display);
        }
        quad(cloth, 9.2f, 0, 92.6f, 0, 94.6f, -6, 105.4f, -6, 107.4f, 0, 190.8f, 0, 196.8f, -6, 206, 3.2f, 200, 9.2f, 200, 90.8f, 206, 96.8f, 196.8f, 106, 190.8f, 100,
                107.4f, 100, 105.4f, 106, 94.6f, 106, 92.6f, 100, 9.2f, 100, 3.2f, 106, -6, 96.8f, 0, 90.8f, 0, 9.2f, -6, 3.2f, 3.2f, -6);
        quad(stick, 0, -3.4f, 620, -9, 620, 9, 0, 3.4f);
        quad(grip, 400, -7, 620, -9, 620, 9, 400, 7);
        quad(tip, 0, -3.4f, 16, -3.6f, 16, 3.6f, 0, 3.4f);
    }

    private static void quad(Path p, float... at) {
        p.moveTo(at[0], at[1]);
        for (int i = 2; i < at.length; i += 2) p.lineTo(at[i], at[i + 1]);
        p.close();
    }

    static float x(double cm) { return X + (float) cm * K; }

    static float y(double cm) { return Y + (float) cm * K; }

    void table(Canvas c) {
        float w = 200 * K, h = 100 * K;
        look.shadow(c, X - RAIL, Y + h + RAIL, w + 2 * RAIL, 50);
        look.block(c, X - RAIL, Y - RAIL, w + 2 * RAIL, h + 2 * RAIL, 26, WOOD);
        look.frame(c, X - RAIL + 5, Y - RAIL + 5, w + 2 * RAIL - 10, h + 2 * RAIL - 10, 4, EDGE);
        look.rect(c, X - 17, Y - 17, w + 34, h + 34, NOSE);
        for (double[] p : BilliardTable.POCKETS) look.dot(c, x(p[0]), y(p[1]), 5.9f * K, HOLE);
        c.save();
        c.translate(X, Y);
        c.scale(K, K);
        look.shape(c, cloth, CLOTH);
        c.restore();
        for (double[] p : BilliardTable.POCKETS) look.dot(c, x(p[0]), y(p[1]), 5 * K, HOLE); // over the end of the cloth
        for (int i = 1; i < 8; i++) if (i != 4) for (int s = 0; s < 2; s++) look.dot(c, X + w * i / 8, s == 0 ? Y - 33 : Y + h + 33, 4, Look.CREAM);
        for (int i = 1; i < 4; i++) for (int s = 0; s < 2; s++) look.dot(c, s == 0 ? X - 33 : X + w + 33, Y + h * i / 4, 4, Look.CREAM);
        look.dot(c, x(150), y(50), 4, NOSE);
    }

    /** The spin of the balls over that many seconds. */
    void roll(BilliardTable t, double seconds) {
        for (int i = 0; i < balls.length; i++) if (t.in[i]) balls[i].roll(t.wx[i] * seconds / BilliardTable.R, t.wy[i] * seconds / BilliardTable.R);
    }

    void dropped(int ball) { falling[ball] = 1; }

    boolean busy() {
        for (float f : falling) if (f > 0) return true;
        return false;
    }

    void balls(Canvas c, BilliardTable t, float dt) {
        float r = (float) BilliardTable.R * K;
        for (int i = 0; i < balls.length; i++) {
            if (t.in[i]) {
                look.dot(c, x(t.x[i]) + 5, y(t.y[i]) + 7, r, 0x50061512);
                falling[i] = 0;
            } else if (falling[i] > 0) {
                falling[i] = Math.max(0, falling[i] - dt / 260);
                bitmap(c, balls[i].paint(), x(t.x[i]), y(t.y[i]), r * (.45f + .55f * falling[i]), falling[i]);
            }
        }
        for (int i = 0; i < balls.length; i++) if (t.in[i]) bitmap(c, balls[i].paint(), x(t.x[i]), y(t.y[i]), r, 1);
    }

    /** A ball at rest beside the table. */
    void still(Canvas c, int ball, float x, float y, float r, float opacity) { bitmap(c, still[ball].paint(), x, y, r, opacity); }

    private void bitmap(Canvas c, Bitmap b, float x, float y, float r, float opacity) {
        r *= 22f / 21; // the picture keeps one dot around the ball
        box.set(x - r, y - r, x + r, y + r);
        paint.setAlpha((int) (255 * opacity));
        c.drawBitmap(b, null, box, paint);
    }

    /** help: 2 shows where both balls go, 1 only the hit, 0 a short line. */
    void aim(Canvas c, BilliardGame g, double angle, int help) {
        BilliardTable t = g.table;
        double[] hit = t.cast(angle);
        double dx = Math.cos(angle), dy = Math.sin(angle), far = help == 0 ? Math.min(28, hit[0]) : hit[0];
        float cx = x(t.x[0]), cy = y(t.y[0]);
        dashes(c, cx, cy, dx, dy, far);
        if (help == 0) return;
        double gx = t.x[0] + dx * hit[0], gy = t.y[0] + dy * hit[0];
        int b = (int) hit[1];
        boolean wrong = b > 0 && !g.legal(b);
        ring(c, x(gx), y(gy), wrong ? Look.PLAYERS[0] : Look.CREAM);
        if (b < 0 || wrong || help < 2) return;
        double nx = (t.x[b] - gx) / (2 * BilliardTable.R), ny = (t.y[b] - gy) / (2 * BilliardTable.R), along = dx * nx + dy * ny;
        line(c, t.x[b], t.y[b], nx, ny, 5 + 26 * along, Look.PLAYERS[1]);
        double sx = dx - along * nx, sy = dy - along * ny, side = Math.hypot(sx, sy);
        if (side > .05) line(c, gx, gy, sx / side, sy / side, 4 + 18 * side, Look.CREAM);
    }

    private void dashes(Canvas c, float x, float y, double dx, double dy, double far) {
        for (double d = 5.5; d < far - 3; d += 3.4) look.dot(c, x + (float) (dx * d) * K, y + (float) (dy * d) * K, 3.2f, Look.CREAM);
    }

    private void line(Canvas c, double x, double y, double dx, double dy, double length, int color) {
        paint.setColor(color);
        paint.setStrokeWidth(5);
        c.drawLine(x(x + dx * 3.6), y(y + dy * 3.6), x(x + dx * (3.6 + length)), y(y + dy * (3.6 + length)), paint);
    }

    void ring(Canvas c, float x, float y, int color) {
        paint.setColor(color);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(4);
        c.drawCircle(x, y, (float) BilliardTable.R * K, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    /** back: how far the cue is drawn, in pixels. */
    void cue(Canvas c, BilliardTable t, double angle, float back) {
        for (int shade = 1; shade >= 0; shade--) {
            c.save();
            c.translate(x(t.x[0]) + shade * 12, y(t.y[0]) + shade * 16);
            c.rotate((float) Math.toDegrees(angle) + 180);
            c.translate((float) BilliardTable.R * K + 5 + back, 0);
            look.shape(c, stick, shade == 1 ? 0x40061512 : 0xFFE9C98A);
            if (shade == 0) {
                look.shape(c, grip, 0xFF5B2618);
                look.shape(c, tip, Look.PLAYERS[4]);
            }
            c.restore();
        }
    }
}
