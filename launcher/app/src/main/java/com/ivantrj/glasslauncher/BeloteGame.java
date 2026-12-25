package com.ivantrj.glasslauncher;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/**
 * Belote for four, two against two: 32 cards, one turned over to choose the trump, eight tricks. No
 * announcements but belote and rebelote. {@code order} is who sits where: partners face each other.
 */
final class BeloteGame {

    static final int[] RANKS = {0, 6, 7, 8, 9, 10, 11, 12}; // A 7 8 9 10 V D R
    private static final int[] TRUMP_ORDER = {5, 0, 0, 0, 0, 0, 0, 1, 6, 4, 7, 2, 3}, ORDER = {7, 0, 0, 0, 0, 0, 0, 1, 2, 6, 3, 4, 5};
    private static final int[] TRUMP_POINTS = {11, 0, 0, 0, 0, 0, 0, 0, 14, 10, 20, 3, 4}, POINTS = {11, 0, 0, 0, 0, 0, 0, 0, 0, 10, 2, 3, 4};
    private static final int BELOTE = 20, ALL = 162, CAPOT = 252;
    static final int MADE = 0, FAILED = 1, TIED = 2;

    final int[] order;
    private final int[] seat = new int[4];
    final List<List<Integer>> hands = new ArrayList<>();
    /** By team, 0 for order[0] and order[2]. */
    final int[] total = new int[2], points = new int[2], tricks = new int[2], gained = new int[2];
    /** What each player has laid in this trick, or -1. */
    final int[] trick = new int[4];
    final boolean[] played = new boolean[52];
    int dealer, turn, turned, trump = -1, taker = -1, passes, leader, laid, held, belote = -1, outcome;
    boolean bidding, over;
    private int[] deck;
    private final Random random;

    BeloteGame(int[] order, Random random) {
        this.order = order;
        this.random = random;
        for (int i = 0; i < 4; i++) seat[order[i]] = i;
        dealer = random.nextInt(4);
        deal();
    }

    int next(int player) { return order[(seat[player] + 1) % 4]; }

    int team(int player) { return seat[player] % 2; }

    int partner(int player) { return order[(seat[player] + 2) % 4]; }

    // ---------------------------------------------------------------- the deal and the trump

    void deal() {
        deck = new int[32];
        for (int i = 0; i < 32; i++) {
            int k = random.nextInt(i + 1);
            deck[i] = deck[k];
            deck[k] = i / 8 * 13 + RANKS[i % 8];
        }
        hands.clear();
        for (int p = 0; p < 4; p++) hands.add(new ArrayList<>());
        for (int i = 0; i < 20; i++) hands.get(i % 4).add(deck[i]);
        turned = deck[20];
        trump = taker = belote = -1;
        passes = laid = 0;
        Arrays.fill(points, 0);
        Arrays.fill(tricks, 0);
        Arrays.fill(gained, 0);
        Arrays.fill(trick, -1);
        Arrays.fill(played, false);
        bidding = true;
        over = false;
        dealer = next(dealer);
        turn = next(dealer);
    }

    boolean secondRound() { return passes >= 4; }

    /** False when nobody wants it, twice: the cards are dealt again. */
    boolean pass() {
        turn = next(turn);
        return ++passes < 8;
    }

    void take(int suit) {
        trump = suit;
        taker = turn;
        bidding = false;
        hands.get(taker).add(turned);
        int at = 21;
        for (int p = 0; p < 4; p++) while (hands.get(p).size() < 8) hands.get(p).add(deck[at++]);
        for (int p = 0; p < 4; p++) if (hands.get(p).contains(trump * 13 + 11) && hands.get(p).contains(trump * 13 + 12)) belote = p;
        turn = leader = next(dealer);
    }

    // ---------------------------------------------------------------- the tricks

    int worth(int card) { return (card / 13 == trump ? TRUMP_POINTS : POINTS)[card % 13]; }

    /** Higher wins, within what was led and the trump. */
    int strength(int card) { return card / 13 == trump ? 20 + TRUMP_ORDER[card % 13] : ORDER[card % 13]; }

    private boolean beats(int card, int other) { return card / 13 == other / 13 || card / 13 == trump ? strength(card) > strength(other) : false; }

    /** Who holds the trick for now, or -1 before the first card. */
    int master() {
        if (laid == 0) return -1;
        int best = leader;
        for (int k = 1, p = next(leader); k < laid; k++, p = next(p)) if (beats(trick[p], trick[best])) best = p;
        return best;
    }

    /** Follow; otherwise trump, unless one's partner holds the trick; and always over a trump when one can. */
    List<Integer> legal() {
        List<Integer> hand = hands.get(turn);
        if (laid == 0) return new ArrayList<>(hand);
        int led = trick[leader] / 13, best = trick[master()];
        List<Integer> suit = of(hand, led);
        if (led != trump && !suit.isEmpty()) return suit;
        if (led != trump && master() == partner(turn)) return new ArrayList<>(hand);
        List<Integer> trumps = of(hand, trump), over = new ArrayList<>();
        for (int c : trumps) if (beats(c, best)) over.add(c);
        return !over.isEmpty() ? over : !trumps.isEmpty() ? trumps : new ArrayList<>(hand);
    }

    static List<Integer> of(List<Integer> hand, int suit) {
        List<Integer> out = new ArrayList<>();
        for (int c : hand) if (c / 13 == suit) out.add(c);
        return out;
    }

    /** True when the trick is complete: collect() then takes it. */
    boolean play(int card) {
        hands.get(turn).remove((Integer) card);
        trick[turn] = card;
        played[card] = true;
        laid++;
        turn = next(turn);
        return laid == 4;
    }

    /** "Belote" with the first of the two, "Rebelote" with the other, or null. */
    String call(int player, int card) {
        if (player != belote || card / 13 != trump || card % 13 < 11) return null;
        return played[card % 13 == 11 ? card + 1 : card - 1] ? "Rebelote" : "Belote";
    }

    void collect() {
        int winner = master(), team = team(winner);
        for (int c : trick) points[team] += worth(c);
        tricks[team]++;
        Arrays.fill(trick, -1);
        laid = 0;
        turn = leader = winner;
        if (!hands.get(winner).isEmpty()) return;
        points[team] += 10;
        settle();
    }

    private void settle() {
        over = true;
        int mine = team(taker), other = 1 - mine;
        int[] extra = new int[2];
        if (belote >= 0) extra[team(belote)] = BELOTE;
        for (int t = 0; t < 2; t++) if (tricks[t] == 8) points[t] = CAPOT;
        int a = points[mine] + extra[mine], b = points[other] + extra[other];
        outcome = a > b ? MADE : a < b ? FAILED : TIED;
        if (outcome == MADE) {
            gained[mine] = a + held;
            gained[other] = b;
        } else if (outcome == FAILED) {
            gained[mine] = extra[mine];
            gained[other] = Math.max(ALL, points[other]) + extra[other] + held;
        } else {
            gained[other] = b;
        }
        held = outcome == TIED ? held + a : 0; // for whoever wins the next deal
        for (int t = 0; t < 2; t++) total[t] += gained[t];
    }

    /** The team that has reached {@code target}, or -1; with 0, the first deal decides. */
    int winner(int target) {
        if (!over || total[0] == total[1] || Math.max(total[0], total[1]) < target) return -1;
        return total[0] > total[1] ? 0 : 1;
    }

    // ---------------------------------------------------------------- the TV

    /** The suit the TV takes, or -1. */
    int bid() {
        if (!secondRound()) return promise(turned / 13) >= 46 ? turned / 13 : -1;
        int best = -1, most = 43;
        for (int s = 0; s < 4; s++) if (s != turned / 13 && promise(s) > most) {
            most = promise(s);
            best = s;
        }
        return best;
    }

    private int promise(int suit) {
        List<Integer> hand = new ArrayList<>(hands.get(turn));
        hand.add(turned);
        int sum = 0;
        for (int c : hand) {
            int r = c % 13;
            if (c / 13 == suit) sum += r == 10 ? 28 : r == 8 ? 20 : r == 0 ? 13 : r == 9 ? 11 : 8;
            else if (c != turned) sum += r == 0 ? 11 : r == 9 && hand.contains(c - 9) ? 7 : 0;
        }
        return sum;
    }

    int choose() {
        List<Integer> can = legal();
        if (can.size() == 1) return can.get(0);
        if (laid == 0) return lead(can);
        int best = trick[master()], cheap = cheapest(can), partner = partner(turn);
        boolean last = laid == 3;
        if (master() == partner && (last || surest(best))) return richest(can);
        int win = -1;
        for (int c : can) if (beats(c, best) && (last || surest(c)) && (win < 0 || strength(c) < strength(win))) win = c;
        return win >= 0 ? win : cheap;
    }

    private int lead(List<Integer> can) {
        boolean ours = team(turn) == team(taker);
        List<Integer> trumps = of(can, trump);
        int out = 0;
        for (int r : RANKS) if (played[trump * 13 + r]) out++;
        if (ours && out + trumps.size() < 8) for (int c : trumps) if (surest(c)) return c; // draw their trumps first
        for (int c : can) if (c / 13 != trump && surest(c)) return c;
        if (turn == taker && trumps.size() > 3) return cheapest(trumps);
        return cheapest(can);
    }

    /** Nothing still out beats it in its suit. */
    private boolean surest(int card) {
        for (int r : RANKS) {
            int c = card / 13 * 13 + r;
            if (!played[c] && !hands.get(turn).contains(c) && strength(c) > strength(card)) return false;
        }
        return true;
    }

    private int cheapest(List<Integer> can) {
        int best = can.get(0);
        for (int c : can) if (cost(c) < cost(best)) best = c;
        return best;
    }

    private int cost(int c) { return worth(c) * 10 + strength(c) + (c / 13 == trump ? 60 : 0); }

    /** The most points for one's partner, without giving away a sure trick or a trump. */
    private int richest(List<Integer> can) {
        int best = -1;
        for (int c : can) if (c / 13 != trump && !(surest(c) && c % 13 == 0 && can.size() > 2) && (best < 0 || worth(c) > worth(best))) best = c;
        return best < 0 ? cheapest(can) : best;
    }
}
