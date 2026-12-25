package com.ivantrj.glasslauncher;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Sixteen balls on a cloth, in centimetres and seconds: they slide, then roll, hit each other and drop. */
final class BilliardTable {

    static final double W = 200, H = 100, R = 3.4; // balls a little large, to be seen from the sofa
    static final int BALLS = 16, CUE = 0, EIGHT = 8;
    static final double[][] POCKETS = {{-2.2, -2.2}, {100, -3}, {202.2, -2.2}, {-2.2, 102.2}, {100, 103}, {202.2, 102.2}};
    static final double[][] CUSHIONS = cushions();
    private static final double DROP = 5, SLIDE = 196, ROLL = 22, BALL_BOUNCE = .95, CUSHION_BOUNCE = .78;

    final double[] x = new double[BALLS], y = new double[BALLS], vx = new double[BALLS], vy = new double[BALLS];
    final double[] wx = new double[BALLS], wy = new double[BALLS]; // the speed at which its spin alone would roll it
    final boolean[] in = new boolean[BALLS];
    /** Of the shot being played. */
    final List<Integer> potted = new ArrayList<>();
    int first = -1;
    double knock, wall; // the hardest hit between two balls and on a cushion since somebody asked, for the sounds

    BilliardTable(Random random) {
        int[] rack = {1, 9, 2, 10, 8, 3, 11, 4, 12, 5, 6, 13, 7, 14, 15};
        int n = 0;
        for (int row = 0; row < 5; row++) {
            for (int k = 0; k <= row; k++, n++) {
                int b = rack[n];
                x[b] = 146 + row * (R * 1.7321 + .03) + random.nextDouble() * .015;
                y[b] = H / 2 + (k - row / 2.0) * (2 * R + .03) + random.nextDouble() * .015;
            }
        }
        x[CUE] = 50;
        y[CUE] = H / 2;
        java.util.Arrays.fill(in, true);
    }

    BilliardTable(BilliardTable t) {
        double[][] from = {t.x, t.y, t.vx, t.vy, t.wx, t.wy}, to = {x, y, vx, vy, wx, wy};
        for (int i = 0; i < from.length; i++) System.arraycopy(from[i], 0, to[i], 0, BALLS);
        System.arraycopy(t.in, 0, in, 0, BALLS);
        potted.addAll(t.potted);
        first = t.first;
    }

    /** Each cushion with the two jaws that lead into the pockets beside it. */
    private static double[][] cushions() {
        double c = 9.2, s = 7.4;
        List<double[]> all = new ArrayList<>();
        for (int side = 0; side < 2; side++) {
            double e = side * H, out = side == 0 ? -1 : 1;
            all.add(new double[] {c, e, 100 - s, e});
            all.add(new double[] {100 + s, e, W - c, e});
            all.add(new double[] {c, e, c - 6, e + 6 * out});
            all.add(new double[] {W - c, e, W - c + 6, e + 6 * out});
            all.add(new double[] {100 - s, e, 102 - s, e + 6 * out});
            all.add(new double[] {100 + s, e, 98 + s, e + 6 * out});
            double f = side * W;
            all.add(new double[] {f, c, f, H - c});
            all.add(new double[] {f, c, f + 6 * out, c - 6});
            all.add(new double[] {f, H - c, f + 6 * out, H - c + 6});
        }
        return all.toArray(new double[0][]);
    }

    /** spin: 0 is a hit in the centre, above 0 the cue ball follows, below it comes back. */
    void shoot(double angle, double speed, double spin) {
        potted.clear();
        first = -1;
        vx[CUE] = Math.cos(angle) * speed;
        vy[CUE] = Math.sin(angle) * speed;
        wx[CUE] = vx[CUE] * spin;
        wy[CUE] = vy[CUE] * spin;
    }

    boolean moving() {
        for (int i = 0; i < BALLS; i++) if (in[i] && moves(i)) return true;
        return false;
    }

    private boolean moves(int i) { return vx[i] != 0 || vy[i] != 0 || wx[i] != 0 || wy[i] != 0; }

    /** A short instant, shorter when a ball is fast; returns its length, 0 when all is still. */
    double step() {
        double most = 0;
        boolean still = true;
        for (int i = 0; i < BALLS; i++) {
            if (!in[i] || !moves(i)) continue;
            still = false;
            most = Math.max(most, Math.hypot(vx[i], vy[i]));
        }
        if (still) return 0;
        double dt = Math.min(.004, .8 / Math.max(1, most));
        for (int i = 0; i < BALLS; i++) if (in[i] && moves(i)) advance(i, dt);
        for (int i = 0; i < BALLS; i++) for (int j = i + 1; j < BALLS; j++) if (in[i] && in[j] && (moves(i) || moves(j))) meet(i, j, dt);
        for (int i = 0; i < BALLS; i++) if (in[i] && moves(i) && (x[i] < R || y[i] < R || x[i] > W - R || y[i] > H - R)) edge(i);
        return dt;
    }

    private void advance(int i, double dt) {
        double ux = vx[i] - wx[i], uy = vy[i] - wy[i], slip = Math.hypot(ux, uy);
        if (slip > SLIDE * 3.5 * dt) { // the cloth slows the ball and spins it, until it rolls
            double k = SLIDE * dt / slip;
            vx[i] -= ux * k;
            vy[i] -= uy * k;
            wx[i] += ux * k * 2.5;
            wy[i] += uy * k * 2.5;
        } else {
            double rx = (5 * vx[i] + 2 * wx[i]) / 7, ry = (5 * vy[i] + 2 * wy[i]) / 7, v = Math.hypot(rx, ry), k = v <= ROLL * dt ? 0 : 1 - ROLL * dt / v;
            vx[i] = wx[i] = rx * k;
            vy[i] = wy[i] = ry * k;
        }
        x[i] += vx[i] * dt;
        y[i] += vy[i] * dt;
    }

    /** Goes back to the very instant the two touched: the angle of the hit is what the game is about. */
    private void meet(int i, int j, double dt) {
        double px = x[j] - x[i], py = y[j] - y[i], d2 = px * px + py * py, gap = 4 * R * R;
        if (d2 >= gap) return;
        double rx = vx[j] - vx[i], ry = vy[j] - vy[i], pv = px * rx + py * ry, v2 = rx * rx + ry * ry;
        if (i == CUE && first < 0) first = j;
        if (pv >= 0 || v2 == 0) {
            double d = Math.sqrt(Math.max(d2, 1e-9)), push = (2 * R - d) / 2 + 1e-6;
            shift(i, -px / d * push, -py / d * push);
            shift(j, px / d * push, py / d * push);
            return;
        }
        double back = Math.min(dt, (pv + Math.sqrt(pv * pv - v2 * (d2 - gap))) / v2);
        shift(i, -vx[i] * back, -vy[i] * back);
        shift(j, -vx[j] * back, -vy[j] * back);
        double nx = x[j] - x[i], ny = y[j] - y[i], n = Math.hypot(nx, ny);
        nx /= n;
        ny /= n;
        double hit = -(rx * nx + ry * ny) * (1 + BALL_BOUNCE) / 2;
        knock = Math.max(knock, hit);
        vx[i] -= hit * nx;
        vy[i] -= hit * ny;
        vx[j] += hit * nx;
        vy[j] += hit * ny;
        shift(i, vx[i] * back, vy[i] * back);
        shift(j, vx[j] * back, vy[j] * back);
    }

    private void shift(int i, double dx, double dy) {
        x[i] += dx;
        y[i] += dy;
    }

    private void edge(int i) {
        for (double[] p : POCKETS) {
            if (Math.hypot(x[i] - p[0], y[i] - p[1]) < DROP) {
                drop(i);
                return;
            }
        }
        for (double[] s : CUSHIONS) bounce(i, s);
        if (x[i] < -5 || y[i] < -5 || x[i] > W + 5 || y[i] > H + 5) drop(i); // squeezed past a jaw
    }

    private void drop(int i) {
        in[i] = false;
        vx[i] = vy[i] = wx[i] = wy[i] = 0;
        potted.add(i);
    }

    private void bounce(int i, double[] s) {
        double sx = s[2] - s[0], sy = s[3] - s[1], t = ((x[i] - s[0]) * sx + (y[i] - s[1]) * sy) / (sx * sx + sy * sy);
        t = Math.max(0, Math.min(1, t));
        double nx = x[i] - s[0] - t * sx, ny = y[i] - s[1] - t * sy, d = Math.hypot(nx, ny);
        if (d >= R || d == 0) return;
        nx /= d;
        ny /= d;
        shift(i, nx * (R - d), ny * (R - d));
        double into = vx[i] * nx + vy[i] * ny;
        if (into >= 0) return;
        wall = Math.max(wall, -into);
        vx[i] -= into * nx * (1 + CUSHION_BOUNCE);
        vy[i] -= into * ny * (1 + CUSHION_BOUNCE);
        wx[i] = vx[i];
        wy[i] = vy[i];
    }

    // ---------------------------------------------------------------- before a shot

    /** How far the cue ball goes that way, and the ball it meets (-1 for a cushion). */
    double[] cast(double angle) {
        double dx = Math.cos(angle), dy = Math.sin(angle), far = 1e9;
        int hit = -1;
        if (dx != 0) far = Math.min(far, ((dx > 0 ? W - R : R) - x[CUE]) / dx);
        if (dy != 0) far = Math.min(far, ((dy > 0 ? H - R : R) - y[CUE]) / dy);
        for (int b = 1; b < BALLS; b++) {
            if (!in[b]) continue;
            double px = x[b] - x[CUE], py = y[b] - y[CUE], along = px * dx + py * dy, aside = px * dy - py * dx, room = 4 * R * R - aside * aside;
            if (along <= 0 || room <= 0 || along - Math.sqrt(room) >= far) continue;
            far = along - Math.sqrt(room);
            hit = b;
        }
        return new double[] {Math.max(0, far), hit};
    }

    boolean free(int ball, double px, double py) {
        if (px < R || py < R || px > W - R || py > H - R) return false;
        for (int b = 0; b < BALLS; b++) if (b != ball && in[b] && Math.hypot(x[b] - px, y[b] - py) < 2 * R + .02) return false;
        return true;
    }

    /** Back on the cloth, as near as possible to that point. */
    void place(int ball, double px, double py) {
        for (double far = 0; far < W; far += .5) {
            for (int a = 0; a < 16; a++) {
                double nx = px + far * Math.cos(a * Math.PI / 8), ny = py + far * Math.sin(a * Math.PI / 8);
                if (!free(ball, nx, ny)) continue;
                x[ball] = nx;
                y[ball] = ny;
                in[ball] = true;
                return;
            }
        }
    }
}
