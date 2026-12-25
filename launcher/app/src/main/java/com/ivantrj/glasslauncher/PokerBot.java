package com.ivantrj.glasslauncher;

import java.util.Random;

/** The TV at the poker table. It only knows its own cards: it imagines the others a few hundred times. */
final class PokerBot {

    static final String[] LEVELS = {"Tranquille", "Solide", "Maligne"};
    private static final int DEALS = 260;
    private static final double[] BLUR = {.15, .07, .02}, BLUFF = {.02, .05, .1};

    private final Random random;
    private final int level;

    PokerBot(int level, Random random) {
        this.level = level;
        this.random = random;
    }

    /** -1 to fold, 0 to check or call, otherwise what to raise to. */
    int decide(PokerGame g) {
        int me = g.turn, others = g.playing() - 1, call = g.toCall(), pot = g.pot();
        double chance = chance(g, me, others) + random.nextGaussian() * BLUR[level];
        double fair = 1.0 / (others + 1), price = call / (double) (pot + call);
        boolean bold = random.nextDouble() < BLUFF[level];
        if (g.canRaise() && g.raises < 3 && (chance > fair * 1.45 && random.nextInt(4) > 0 || bold && call <= g.blind)) {
            double size = chance > fair * 2 ? .9 : .55;
            int to = g.high + (int) Math.round((pot + call) * size / g.blind) * g.blind;
            return to > g.all() * .7 && chance < fair * 1.7 ? 0 : Math.max(g.leastRaise(), Math.min(g.all(), to));
        }
        if (call == 0) return 0;
        double fear = call > g.stack[me] / 2 ? .08 : 0; // half of one's chips deserves more than an even price
        return chance >= price + fear ? 0 : -1;
    }

    /** How often these cards win or share, against hands drawn at random. */
    double chance(PokerGame g, int me, int others) {
        int[] deck = new int[52], seven = new int[7], theirs = new int[7];
        boolean[] seen = new boolean[52];
        for (int c : g.hole[me]) seen[c] = true;
        for (int i = 0; i < g.shown; i++) seen[g.board[i]] = true;
        int size = 0;
        for (int c = 0; c < 52; c++) if (!seen[c]) deck[size++] = c;
        seven[0] = g.hole[me][0];
        seven[1] = g.hole[me][1];
        double won = 0;
        for (int d = 0; d < DEALS; d++) {
            int at = 0, need = 5 - g.shown + 2 * others;
            for (int i = 0; i < need; i++) {
                int k = i + random.nextInt(size - i), c = deck[k];
                deck[k] = deck[i];
                deck[i] = c;
            }
            for (int i = 0; i < 5; i++) theirs[2 + i] = seven[2 + i] = i < g.shown ? g.board[i] : deck[at++];
            int mine = PokerHands.score(seven, 7), same = 1;
            boolean best = true;
            for (int o = 0; o < others && best; o++) {
                theirs[0] = deck[at++];
                theirs[1] = deck[at++];
                int s = PokerHands.score(theirs, 7);
                if (s > mine) best = false;
                else if (s == mine) same++;
            }
            if (best) won += 1.0 / same;
        }
        return won / DEALS;
    }
}
