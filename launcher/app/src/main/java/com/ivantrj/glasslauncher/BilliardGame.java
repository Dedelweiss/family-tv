package com.ivantrj.glasslauncher;

import java.util.Random;

/** Eight-ball between two sides: seven solids or seven stripes, then the black. */
final class BilliardGame {

    static final int OPEN = 0, SOLIDS = 1, STRIPES = 2;
    static final int CLEAN = 0, SCRATCH = 1, NOTHING = 2, WRONG = 3; // what was wrong with the last shot

    final BilliardTable table;
    final int[] group = new int[2];
    int turn;
    int winner = -1;
    boolean breaking = true;
    boolean inHand;   // the cue ball may be put anywhere
    int foul;
    private final boolean[] before = new boolean[BilliardTable.BALLS];

    BilliardGame(Random random, int first) {
        table = new BilliardTable(random);
        turn = first;
    }

    BilliardGame(BilliardGame g) {
        table = new BilliardTable(g.table);
        group[0] = g.group[0];
        group[1] = g.group[1];
        turn = g.turn;
        winner = g.winner;
        breaking = g.breaking;
        inHand = g.inHand;
        foul = g.foul;
        System.arraycopy(g.before, 0, before, 0, before.length);
    }

    /** From 1 to 10. */
    static double speed(int force) { return 40 * Math.pow(1.33, force); }

    static int kind(int ball) { return ball == BilliardTable.CUE || ball == BilliardTable.EIGHT ? OPEN : ball < BilliardTable.EIGHT ? SOLIDS : STRIPES; }

    void shoot(double angle, int force, double spin) {
        System.arraycopy(table.in, 0, before, 0, before.length);
        inHand = false;
        table.shoot(angle, speed(force), spin);
    }

    /** Whether the side to play may hit that ball first. */
    boolean legal(int ball) { return table.in[ball] && allowed(ball, table.in); }

    private boolean allowed(int ball, boolean[] in) {
        if (ball <= BilliardTable.CUE) return false;
        if (ball == BilliardTable.EIGHT) return cleared(turn, in);
        return group[turn] == OPEN || kind(ball) == group[turn];
    }

    boolean onBlack(int side) { return cleared(side, table.in); }

    private boolean cleared(int side, boolean[] in) {
        if (group[side] == OPEN) return false;
        for (int b = 1; b < in.length; b++) if (in[b] && kind(b) == group[side]) return false;
        return true;
    }

    /** Once every ball is still: who plays next, or who has won. */
    void settle() {
        boolean scratch = table.potted.contains(BilliardTable.CUE);
        foul = scratch ? SCRATCH : table.first < 0 ? NOTHING : !allowed(table.first, before) ? WRONG : CLEAN;
        if (table.potted.contains(BilliardTable.EIGHT) && !breaking) {
            winner = foul == CLEAN && cleared(turn, before) ? turn : 1 - turn;
            return;
        }
        if (table.potted.contains(BilliardTable.EIGHT)) table.place(BilliardTable.EIGHT, 150, BilliardTable.H / 2);
        if (scratch) table.place(BilliardTable.CUE, 50, BilliardTable.H / 2);
        boolean again = false;
        for (int b : table.potted) {
            if (kind(b) == OPEN || foul != CLEAN) continue;
            if (!breaking && group[turn] == OPEN) {
                group[turn] = kind(b);
                group[1 - turn] = 3 - kind(b);
            }
            again |= group[turn] == OPEN || kind(b) == group[turn];
        }
        breaking = false;
        inHand = foul != CLEAN;
        if (!again) turn = 1 - turn;
    }
}
