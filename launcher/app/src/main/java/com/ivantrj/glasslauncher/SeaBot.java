package com.ivantrj.glasslauncher;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Fires for the TV, knowing only what a player would: water, hits and sunk ships. Levels as in ChessBot. */
final class SeaBot {

    private static final int[] SIDES = {-1, 1, -SeaGame.SIZE, SeaGame.SIZE};

    private final int level;
    private final Random random;

    SeaBot(int level, Random random) {
        this.level = level;
        this.random = random;
    }

    int choose(SeaGame.Fleet f) {
        for (int i = 0; i < SeaGame.CELLS; i++) if (f.seen(i) == '!') return i; // the radar said so
        if (level >= 3 && !(level == 3 && random.nextInt(4) == 0)) return likely(f);
        List<Integer> chase = level == 0 && random.nextInt(5) > 1 ? new ArrayList<>() : chase(f);
        if (!chase.isEmpty()) return pick(chase);
        List<Integer> free = new ArrayList<>(), checkers = new ArrayList<>();
        for (int i = 0; i < SeaGame.CELLS; i++) {
            if (f.seen(i) != '.') continue;
            free.add(i);
            if ((i % SeaGame.SIZE + i / SeaGame.SIZE) % 2 == 0) checkers.add(i);
        }
        return pick(level >= 2 && !checkers.isEmpty() ? checkers : free);
    }

    private int pick(List<Integer> from) { return from.get(random.nextInt(from.size())); }

    private static boolean beside(int a, int b) {
        return b >= 0 && b < SeaGame.CELLS && Math.abs(a % SeaGame.SIZE - b % SeaGame.SIZE) + Math.abs(a / SeaGame.SIZE - b / SeaGame.SIZE) == 1;
    }

    /** Around the hits; from "Moyen" on, first at the ends of a line of hits. */
    private List<Integer> chase(SeaGame.Fleet f) {
        List<Integer> around = new ArrayList<>(), line = new ArrayList<>();
        for (int i = 0; i < SeaGame.CELLS; i++) {
            if (f.seen(i) != 'x') continue;
            for (int d : SIDES) {
                if (!beside(i, i + d) || f.seen(i + d) != '.') continue;
                around.add(i + d);
                if (beside(i, i - d) && f.seen(i - d) == 'x') line.add(i + d);
            }
        }
        return level >= 2 && !line.isEmpty() ? line : around;
    }

    /** Counts, for every square, the ways the remaining ships could lie on it. */
    private int likely(SeaGame.Fleet f) {
        boolean wounded = false;
        for (int i = 0; i < SeaGame.CELLS; i++) wounded |= f.seen(i) == 'x';
        double[] weight = new double[SeaGame.CELLS];
        for (int k = 0; k < SeaGame.SHIPS; k++) {
            if (f.sunk(k)) continue;
            for (int at = 0; at < 2 * SeaGame.CELLS; at++) weigh(f, k, at % SeaGame.CELLS, at >= SeaGame.CELLS, wounded, weight);
        }
        int best = -1;
        for (int i = 0; i < SeaGame.CELLS; i++) {
            if (f.seen(i) != '.') continue;
            weight[i] += random.nextDouble() * .5;
            if (best < 0 || weight[i] > weight[best]) best = i;
        }
        return best;
    }

    private static void weigh(SeaGame.Fleet f, int k, int at, boolean down, boolean wounded, double[] weight) {
        if (!SeaGame.Fleet.inside(k, at, down)) return;
        int hits = 0;
        for (int i = 0; i < SeaGame.LENGTHS[k]; i++) {
            char seen = f.seen(SeaGame.Fleet.cell(k, at, down, i));
            if (seen == 'o' || seen == '#') return;
            if (seen == 'x') hits++;
        }
        if (wounded && hits == 0) return;
        for (int i = 0; i < SeaGame.LENGTHS[k]; i++) weight[SeaGame.Fleet.cell(k, at, down, i)] += Math.pow(12, hits);
    }
}
