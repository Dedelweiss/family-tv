package com.ivantrj.glasslauncher;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Président: get rid of one's cards first. Single cards, pairs, threes or fours of a rank, each at least as
 * strong as the last; the 3 is the weakest, the 2 the strongest, and it closes the trick. Suits do not count.
 */
final class PresidentGame {

    private static final int TOP = 12;

    final int n;
    final boolean strict, revolutions; // strict: an equal rank is not enough
    final List<List<Integer>> hands = new ArrayList<>();
    /** The order in which they finished the last deal; empty while nobody has. */
    final List<Integer> finished = new ArrayList<>();
    /** What lies on the table, the last play at the end. */
    final List<List<Integer>> pile = new ArrayList<>();
    final int[] points;
    final boolean[] passed;
    int turn, count, owner = -1; // count: cards of each play in this trick, 0 to lead
    boolean upside;              // a revolution: the 3 becomes the strongest
    private final Random random;

    PresidentGame(int players, boolean strict, boolean revolutions, Random random) {
        n = players;
        this.strict = strict;
        this.revolutions = revolutions;
        this.random = random;
        points = new int[n];
        passed = new boolean[n];
        deal();
    }

    /** From 0 for a 3 to 12 for a 2, the other way round after a revolution. */
    int strength(int card) {
        int s = (card % 13 + 11) % 13;
        return upside ? TOP - s : s;
    }

    /** After a deal the last one gives their two best cards for the two worst of the first, and begins. */
    void deal() {
        List<Integer> before = new ArrayList<>(finished);
        int[] deck = PokerGame.shuffled(random);
        hands.clear();
        finished.clear();
        pile.clear();
        upside = false;
        count = 0;
        owner = -1;
        java.util.Arrays.fill(passed, false);
        for (int i = 0; i < n; i++) hands.add(new ArrayList<>());
        int from = random.nextInt(n);
        for (int i = 0; i < 52; i++) hands.get((from + i) % n).add(deck[i]);
        for (List<Integer> h : hands) sort(h);
        turn = from;
        if (before.isEmpty()) return;
        swap(before.get(0), before.get(n - 1), 2);
        if (n > 3) swap(before.get(1), before.get(n - 2), 1);
        turn = before.get(n - 1);
    }

    private void sort(List<Integer> hand) { hand.sort((a, b) -> strength(a) != strength(b) ? strength(a) - strength(b) : a - b); }

    private void swap(int first, int last, int cards) {
        List<Integer> up = new ArrayList<>(), down = new ArrayList<>();
        for (int i = 0; i < cards; i++) {
            up.add(hands.get(last).remove(hands.get(last).size() - 1));
            down.add(hands.get(first).remove(0));
        }
        hands.get(first).addAll(up);
        hands.get(last).addAll(down);
        sort(hands.get(first));
        sort(hands.get(last));
    }

    int held(int player, int rank) {
        int k = 0;
        for (int c : hands.get(player)) if (c % 13 == rank) k++;
        return k;
    }

    /** Every card of a rank that may be played. */
    List<Integer> playable() {
        List<Integer> out = new ArrayList<>();
        for (int c : hands.get(turn)) if (fits(c % 13)) out.add(c);
        return out;
    }

    private boolean fits(int rank) {
        if (count == 0) return true;
        int last = strength(pile.get(pile.size() - 1).get(0)), mine = strength(rank);
        return held(turn, rank) >= count && (strict ? mine > last : mine >= last);
    }

    /** Lays {@code cards} of this rank. True when that closed the trick. */
    boolean play(int rank, int cards) {
        List<Integer> hand = hands.get(turn), laid = new ArrayList<>();
        for (int c : new ArrayList<>(hand)) if (c % 13 == rank && laid.size() < cards) {
            laid.add(c);
            hand.remove((Integer) c);
        }
        boolean top = strength(rank) == TOP;
        if (count == 0) pile.clear();
        pile.add(laid);
        count = cards;
        owner = turn;
        if (hand.isEmpty()) finished.add(turn);
        if (cards == 4 && revolutions) {
            upside = !upside;
            for (List<Integer> h : hands) sort(h);
        }
        if (over()) return true;
        return top ? close() : advance();
    }

    boolean pass() {
        passed[turn] = true;
        return advance();
    }

    private boolean in(int player) { return !hands.get(player).isEmpty(); }

    private boolean advance() {
        for (int k = 1; k <= n; k++) {
            int p = (turn + k) % n;
            if (p == owner) break;
            if (!in(p) || passed[p]) continue;
            turn = p;
            return false;
        }
        // back to the owner; those between them and the last to pass may still be in
        for (int p = 0; p < n; p++) if (p != owner && in(p) && !passed[p]) {
            turn = p;
            return false;
        }
        return close();
    }

    /** The owner leads, or the next one still in if they have finished. */
    private boolean close() {
        count = 0;
        java.util.Arrays.fill(passed, false);
        turn = owner;
        while (!in(turn)) turn = (turn + 1) % n;
        return true;
    }

    /** One player left with cards: they are last, and the points are given. */
    boolean over() {
        if (finished.size() < n - 1) return false;
        if (finished.size() == n - 1) {
            for (int p = 0; p < n; p++) if (!finished.contains(p)) {
                finished.add(p);
                break;
            }
            for (int i = 0; i < n; i++) points[finished.get(i)] += n - 1 - i;
        }
        return true;
    }

    String role(int player) {
        int at = finished.indexOf(player);
        return at < 0 ? "" : at == 0 ? "Président" : at == n - 1 ? "Trou" : n < 4 ? "Neutre" : at == 1 ? "Vice-président" : at == n - 2 ? "Vice-trou" : "Neutre";
    }

    // ---------------------------------------------------------------- the TV

    /** The rank the TV plays, all it needs of it, or -1 to pass. */
    int choose() {
        List<Integer> can = playable();
        if (can.isEmpty()) return -1;
        int fewest = 99, size = hands.get(turn).size(), best = -1;
        for (int p = 0; p < n; p++) if (p != turn && in(p)) fewest = Math.min(fewest, hands.get(p).size());
        boolean hurry = fewest < 4 || size < 5;
        double least = 1e9;
        for (int c : can) {
            int r = c % 13, have = held(turn, r), use = count == 0 ? have : count;
            double cost = strength(c) + (have > use ? 5 : 0) + (strength(c) == TOP ? hurry ? 1 : 9 : 0) - (count == 0 ? 1.5 * use : 0);
            if (cost < least) {
                least = cost;
                best = r;
            }
        }
        return count > 0 && !hurry && least > 13 ? -1 : best; // keeps its best cards for later
    }
}
