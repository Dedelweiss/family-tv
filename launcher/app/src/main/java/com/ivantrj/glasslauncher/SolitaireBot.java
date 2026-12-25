package com.ivantrj.glasslauncher;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Plays solitaire by simple good sense, with more or less slips; tried many times over, it also finds deals that can be won. */
final class SolitaireBot {

    static final class Deal {
        final Solitaire table;
        final List<int[]> solution; // empty when none was found

        private Deal(Solitaire table, List<int[]> solution) {
            this.table = table;
            this.solution = solution;
        }
    }

    private final Random random;
    private final float slips;
    private int idle; // draws in a row

    SolitaireBot(Random random, float slips) {
        this.random = random;
        this.slips = slips;
    }

    /** The next move, {from, n, to} or {DRAW}; null when it goes round in circles. */
    int[] next(Solitaire s) {
        int[] best = null;
        float top = 0;
        for (int from = 0; from <= Solitaire.WASTE; from++) {
            int most = from == Solitaire.WASTE ? 1 : s.columns.get(from).size() - s.hidden[from];
            for (int n = 1; n <= most; n++) {
                for (int to : s.places(from, n)) {
                    float worth = worth(s, from, n, to) + slips * random.nextFloat();
                    if (worth > slips && worth > top) {
                        top = worth;
                        best = new int[] {from, n, to};
                    }
                }
            }
        }
        if (best != null && top > 12 + slips * random.nextFloat()) {
            idle = 0;
            return best;
        }
        int around = (s.stock.size() + s.waste.size()) / s.each + 3;
        return idle++ > 2 * around ? null : new int[] {Solitaire.DRAW};
    }

    /** 0 or less: not worth it. */
    private static float worth(Solitaire s, int from, int n, int to) {
        int card = s.taken(from, n).get(0), rank = card % 13;
        if (to >= Solitaire.HOME) {
            int low = Math.min(s.home[Solitaire.red(card) ? 0 : 1], s.home[Solitaire.red(card) ? 2 : 3]);
            return rank < 2 || rank <= low + 1 ? 100 : 44; // nothing could still need it in a column
        }
        if (from == Solitaire.WASTE) return 40 + rank;
        boolean all = n == s.columns.get(from).size() - s.hidden[from];
        if (all && s.hidden[from] > 0) return 70 + s.hidden[from];
        if (all) return rank == 12 ? -100 : 20; // makes room for a king
        // Part of a run: only to send home the card it covers
        int under = s.columns.get(from).get(s.columns.get(from).size() - n - 1);
        return s.home[under / 13] == under % 13 ? 42 : -100;
    }

    static void play(Solitaire s, int[] move) {
        if (move[0] == Solitaire.DRAW) s.draw();
        else s.move(move[0], move[1], move[2]);
    }

    /** A deal it has won itself, within {@code millis}; otherwise any deal. */
    static Deal winnable(Random random, int each, long millis) {
        long until = System.nanoTime() + millis * 1_000_000;
        Solitaire deal = new Solitaire(random, each);
        for (int tries = 0; System.nanoTime() < until; tries++) {
            if (tries % 20 == 19) deal = new Solitaire(random, each);
            Solitaire s = new Solitaire(deal);
            SolitaireBot bot = new SolitaireBot(random, tries % 20 == 0 ? 0 : 30);
            List<int[]> played = new ArrayList<>();
            for (int[] m; !s.won() && played.size() < 600 && (m = bot.next(s)) != null; ) {
                played.add(m);
                play(s, m);
            }
            if (s.won()) return new Deal(deal, played);
        }
        return new Deal(deal, new ArrayList<>());
    }
}
