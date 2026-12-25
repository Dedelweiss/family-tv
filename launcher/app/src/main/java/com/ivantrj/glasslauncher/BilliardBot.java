package com.ivantrj.glasslauncher;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Plays its ideas on a copy of the table, keeps the best, then its hand shakes more or less. */
final class BilliardBot {

    static final class Shot {
        double x, y;       // where the cue ball is put, when it is in hand
        double angle, spin;
        int force;
    }

    private static final double[] SHAKE = {2.6, 1.3, .6, .22, .05}; // degrees
    private static final double[][] AIMS = {{1.4, 1.4}, {100, 0}, {198.6, 1.4}, {1.4, 98.6}, {100, 100}, {198.6, 98.6}};

    private final int level;
    private final Random random;
    private final long millis;
    private Shot best;
    private double bestScore;

    BilliardBot(int level, Random random, long millis) {
        this.level = level;
        this.random = random;
        this.millis = millis;
    }

    Shot choose(BilliardGame g) {
        Shot s = g.breaking ? opening(g) : think(g);
        s.angle += Math.toRadians(random.nextGaussian() * SHAKE[level]);
        return s;
    }

    private Shot opening(BilliardGame g) {
        Shot s = new Shot();
        s.x = g.table.x[0];
        s.y = g.table.y[0];
        s.angle = (random.nextDouble() - .5) * .03;
        s.force = 10;
        return s;
    }

    private Shot think(BilliardGame g) {
        long end = System.nanoTime() + millis * 1_000_000;
        best = null;
        bestScore = -1e9;
        List<Shot> ideas = ideas(g);
        ideas.sort((a, b) -> Double.compare(b.spin, a.spin)); // the easiest first, see direct()
        int[] forces = level < 2 ? new int[] {6} : level < 3 ? new int[] {5, 7} : new int[] {5, 6, 7, 4};
        double[] spins = level < 3 ? new double[] {0} : new double[] {0, 1.1, -1.1};
        for (double spin : spins) for (int force : forces) for (Shot s : ideas) if (best == null || System.nanoTime() < end) weigh(g, s, s.angle, force, spin);
        if (bestScore >= 100) return best;
        double from = random.nextDouble() * 6;
        for (int i = 0; i < 90 && (best == null || i < 12 || System.nanoTime() < end); i++) { // nothing goes in: at least no foul
            Shot s = new Shot();
            s.x = g.table.x[0];
            s.y = g.table.y[0];
            weigh(g, s, from + i * 2.39996, i % 2 == 0 ? 5 : 7, 0);
        }
        return best;
    }

    private void weigh(BilliardGame g, Shot from, double angle, int force, double spin) {
        BilliardGame t = new BilliardGame(g);
        t.table.x[0] = from.x;
        t.table.y[0] = from.y;
        t.shoot(angle, force, spin);
        while (t.table.step() > 0) { }
        t.settle();
        double score = t.winner >= 0 ? t.winner == g.turn ? 1000 : -1000 : t.foul != BilliardGame.CLEAN ? -100 : t.turn == g.turn ? 100 : 0;
        if (level > 2 && t.winner < 0) score += (t.turn == g.turn ? 40 : -40) * ease(t); // what comes next
        if (score <= bestScore) return;
        bestScore = score;
        best = new Shot();
        best.x = from.x;
        best.y = from.y;
        best.angle = angle;
        best.force = force;
        best.spin = spin;
    }

    /** Straight pots, from where the cue ball is or, in hand, from just behind each ball. Until it is weighed, spin holds how easy. */
    private List<Shot> ideas(BilliardGame g) {
        List<Shot> out = new ArrayList<>();
        BilliardTable t = g.table;
        for (int b = 1; b < BilliardTable.BALLS; b++) {
            if (!g.legal(b)) continue;
            for (double[] p : AIMS) {
                if (g.inHand) {
                    double d = Math.hypot(p[0] - t.x[b], p[1] - t.y[b]), nx = (p[0] - t.x[b]) / d, ny = (p[1] - t.y[b]) / d;
                    for (double back = 18; back < 50; back += 12) direct(t, b, p, t.x[b] - nx * back, t.y[b] - ny * back, out);
                } else {
                    direct(t, b, p, t.x[0], t.y[0], out);
                }
            }
        }
        return out;
    }

    private static void direct(BilliardTable t, int b, double[] pocket, double cx, double cy, List<Shot> out) {
        double ease = ease(t, b, pocket, cx, cy);
        if (ease <= 0 || !t.free(0, cx, cy)) return;
        double d = Math.hypot(pocket[0] - t.x[b], pocket[1] - t.y[b]);
        double gx = t.x[b] - (pocket[0] - t.x[b]) / d * 2 * BilliardTable.R, gy = t.y[b] - (pocket[1] - t.y[b]) / d * 2 * BilliardTable.R;
        Shot s = new Shot();
        s.x = cx;
        s.y = cy;
        s.angle = Math.atan2(gy - cy, gx - cx);
        s.spin = ease;
        out.add(s);
    }

    private static double ease(BilliardGame g) {
        double most = 0;
        for (int b = 1; b < BilliardTable.BALLS; b++) if (g.legal(b)) for (double[] p : AIMS) most = Math.max(most, g.inHand ? .9 : ease(g.table, b, p, g.table.x[0], g.table.y[0]));
        return most;
    }

    /** 0 when it cannot go straight in; close to 1 when it can hardly be missed. */
    private static double ease(BilliardTable t, int b, double[] pocket, double cx, double cy) {
        double px = pocket[0] - t.x[b], py = pocket[1] - t.y[b], d = Math.hypot(px, py);
        if (d < .01) return 1;
        px /= d;
        py /= d;
        if (pocket[0] == 100 && Math.abs(py) < .55) return 0; // a side pocket is closed at that angle
        double gx = t.x[b] - px * 2 * BilliardTable.R, gy = t.y[b] - py * 2 * BilliardTable.R, far = Math.hypot(gx - cx, gy - cy);
        double cut = far < .01 ? 1 : ((gx - cx) * px + (gy - cy) * py) / far;
        if (cut < .22 || blocked(t, b, cx, cy, gx, gy) || blocked(t, b, t.x[b], t.y[b], pocket[0], pocket[1])) return 0;
        return cut / (1 + d * (far + 20) / 6000);
    }

    private static boolean blocked(BilliardTable t, int but, double ax, double ay, double bx, double by) {
        double dx = bx - ax, dy = by - ay, l2 = dx * dx + dy * dy;
        for (int i = 1; i < BilliardTable.BALLS; i++) {
            if (i == but || !t.in[i]) continue;
            double k = l2 == 0 ? 0 : Math.max(0, Math.min(1, ((t.x[i] - ax) * dx + (t.y[i] - ay) * dy) / l2));
            if (Math.hypot(ax + k * dx - t.x[i], ay + k * dy - t.y[i]) < 2 * BilliardTable.R - .05) return true;
        }
        return false;
    }
}
