package com.ivantrj.glasslauncher;

import java.util.Arrays;
import java.util.Random;

/**
 * Texas hold'em without a limit: blinds, four rounds of bets, side pots. {@code turn} is -1 when a round
 * is finished: advance() then turns the next cards over, or shares the pot.
 */
final class PokerGame {

    final int n;
    /** What each has left, has bet in this round, and has put in the pot since the deal. */
    final int[] stack, bet, put, won;
    final int[][] hole;
    final int[] board = new int[5];
    final boolean[] folded;
    int shown, dealer = -1, turn = -1, high, blind, hands, raises;
    boolean over = true;
    private final boolean[] acted;
    private final int every; // the blinds double after this many deals
    private int raise;
    private final Random random;

    PokerGame(int players, int chips, int blind, int every, Random random) {
        n = players;
        stack = new int[n];
        Arrays.fill(stack, chips);
        bet = new int[n];
        put = new int[n];
        won = new int[n];
        hole = new int[n][];
        folded = new boolean[n];
        acted = new boolean[n];
        this.blind = blind;
        this.every = every;
        this.random = random;
    }

    // ---------------------------------------------------------------- the deal

    void deal() {
        if (hands > 0 && hands % every == 0) blind *= 2;
        hands++;
        int[] deck = shuffled(random);
        Arrays.fill(put, 0);
        Arrays.fill(won, 0);
        int at = 0;
        for (int i = 0; i < n; i++) {
            folded[i] = stack[i] == 0; // out of the game
            hole[i] = folded[i] ? null : new int[] {deck[at++], deck[at++]};
        }
        for (int i = 0; i < 5; i++) board[i] = deck[at++];
        shown = 0;
        over = false;
        dealer = seated(dealer);
        round();
        int small = playing() == 2 ? dealer : seated(dealer), big = seated(small);
        pay(small, blind / 2);
        pay(big, blind);
        high = blind;
        turn = big;
        next();
    }

    static int[] shuffled(Random random) {
        int[] deck = new int[52];
        for (int i = 0; i < 52; i++) {
            int k = random.nextInt(i + 1);
            deck[i] = deck[k];
            deck[k] = i;
        }
        return deck;
    }

    private void round() {
        Arrays.fill(bet, 0);
        Arrays.fill(acted, false);
        high = raises = 0;
        raise = blind;
    }

    /** The next one still in this deal. */
    private int seated(int from) {
        for (int i = 1; i <= n; i++) if (!folded[(from + i + n) % n]) return (from + i + n) % n;
        return from;
    }

    int playing() {
        int k = 0;
        for (boolean f : folded) if (!f) k++;
        return k;
    }

    private boolean can(int i) { return !folded[i] && stack[i] > 0; }

    private int able() {
        int k = 0;
        for (int i = 0; i < n; i++) if (can(i)) k++;
        return k;
    }

    int pot() { return Arrays.stream(put).sum(); }

    // ---------------------------------------------------------------- the bets

    int toCall() { return Math.min(stack[turn], high - bet[turn]); }

    /** What a raise brings one's bet to, at least; it may be everything one has. */
    int leastRaise() { return Math.min(high + raise, all()); }

    int all() { return bet[turn] + stack[turn]; }

    /** A raise needs more than the call, and somebody left to answer it. */
    boolean canRaise() { return all() > high && able() > 1; }

    void fold() {
        folded[turn] = true;
        next();
    }

    void call() {
        pay(turn, toCall());
        acted[turn] = true;
        next();
    }

    void raiseTo(int total) {
        total = Math.max(leastRaise(), Math.min(all(), total));
        raise = Math.max(raise, total - high);
        pay(turn, total - bet[turn]);
        high = total;
        raises++;
        acted[turn] = true;
        next();
    }

    private void pay(int i, int chips) {
        chips = Math.min(chips, stack[i]);
        stack[i] -= chips;
        bet[i] += chips;
        put[i] += chips;
    }

    private void next() {
        if (playing() > 1) {
            boolean several = able() > 1;
            for (int k = 1; k <= n; k++) {
                int i = (turn + k) % n;
                if (!can(i) || bet[i] >= high && (acted[i] || !several)) continue;
                turn = i;
                return;
            }
        }
        turn = -1;
    }

    /** After a round: the next cards, or the end. */
    void advance() {
        if (playing() == 1 || shown == 5) {
            share();
            return;
        }
        shown = shown == 0 ? 3 : shown + 1;
        round();
        turn = dealer;
        next();
    }

    // ---------------------------------------------------------------- the pot

    int score(int i) {
        int[] seven = new int[2 + shown];
        seven[0] = hole[i][0];
        seven[1] = hole[i][1];
        System.arraycopy(board, 0, seven, 2, shown);
        return PokerHands.score(seven, seven.length);
    }

    /** Layer by layer: whoever is all in only wins from each what they put themselves. */
    private void share() {
        int[] left = put.clone();
        int carried = 0;
        while (true) {
            int layer = 0;
            for (int p : left) if (p > 0 && (layer == 0 || p < layer)) layer = p;
            if (layer == 0) break;
            boolean[] in = new boolean[n];
            int pot = carried;
            for (int i = 0; i < n; i++) {
                in[i] = !folded[i] && left[i] > 0;
                pot += Math.min(left[i], layer);
                left[i] = Math.max(0, left[i] - layer);
            }
            carried = give(pot, in);
        }
        if (carried > 0) { // those who paid the last layer have all folded
            boolean[] in = new boolean[n];
            for (int i = 0; i < n; i++) in[i] = !folded[i];
            give(carried, in);
        }
        for (int i = 0; i < n; i++) stack[i] += won[i];
        turn = -1;
        over = true;
    }

    /** To the best of those who may win it; what nobody may win is given back. */
    private int give(int pot, boolean[] in) {
        int best = -1, winners = 0;
        boolean alone = playing() == 1;
        for (int i = 0; i < n; i++) {
            if (!in[i]) continue;
            int s = alone ? 0 : score(i);
            if (s > best) {
                best = s;
                winners = 0;
            }
            if (s == best) winners++;
        }
        if (winners == 0) return pot;
        int part = pot / winners, rest = pot % winners;
        for (int k = 1; k <= n; k++) {
            int i = (dealer + k) % n;
            if (in[i] && (alone || score(i) == best)) won[i] += part + (rest-- > 0 ? 1 : 0);
        }
        return 0;
    }

    /** Those who still have chips once the pot is shared. */
    int rich() {
        int k = 0;
        for (int s : stack) if (s > 0) k++;
        return k;
    }
}
