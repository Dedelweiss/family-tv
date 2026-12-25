package com.ivantrj.glasslauncher;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * 8 américain: the same suit or the same rank, an 8 at any time. With the special cards a 2 makes the
 * next one draw two (another 2 passes it on), a jack skips, an ace turns the round about.
 */
final class EightsGame {

    static final int ACE = 0, TWO = 1, EIGHT = 7, JACK = 10;
    static final String[] SUITS = {"Pique", "Cœur", "Trèfle", "Carreau"};
    private static final int DEALT = 7;

    final int n;
    final List<List<Integer>> hands = new ArrayList<>();
    final List<Integer> stock = new ArrayList<>(), pile = new ArrayList<>();
    final boolean special;
    int turn, way = 1, suit, debt; // debt: cards the next one has to draw
    boolean drew;                  // has drawn a card that may be played
    private final Random random;

    /** From five players on, two packs. */
    EightsGame(int players, boolean special, int first, Random random) {
        n = players;
        this.special = special;
        this.random = random;
        turn = first;
        for (int c = 0; c < (n > 4 ? 104 : 52); c++) stock.add(c % 52);
        Collections.shuffle(stock, random);
        for (int i = 0; i < n; i++) hands.add(new ArrayList<>());
        for (int k = 0; k < DEALT * n; k++) hands.get(k % n).add(take());
        int at = stock.size() - 1;
        while (power(stock.get(at))) at--; // the first card does nothing to anybody
        pile.add(stock.remove(at));
        suit = top() / 13;
    }

    private boolean power(int card) {
        int r = card % 13;
        return r == EIGHT || special && (r == ACE || r == TWO || r == JACK);
    }

    int top() { return pile.get(pile.size() - 1); }

    boolean fits(int card) {
        int r = card % 13;
        if (debt > 0) return r == TWO;
        return r == EIGHT || card / 13 == suit || r == top() % 13;
    }

    /** What the one whose turn it is may play. After drawing, only the card just drawn. */
    List<Integer> playable() {
        List<Integer> hand = hands.get(turn), out = new ArrayList<>();
        for (int i = drew ? hand.size() - 1 : 0; i < hand.size(); i++) if (fits(hand.get(i)) && !out.contains(hand.get(i))) out.add(hand.get(i));
        return out;
    }

    /** {@code asked}: the suit wanted, for an 8. True when it was the last card of the hand. */
    boolean play(int card, int asked) {
        int player = turn, r = card % 13;
        hands.get(player).remove((Integer) card);
        pile.add(card);
        suit = r == EIGHT ? asked : card / 13;
        drew = false;
        if (hands.get(player).isEmpty()) return true;
        int steps = 1;
        if (special && r == TWO) debt += 2;
        if (special && r == JACK) steps = 2;
        if (special && r == ACE) {
            way = -way;
            if (n == 2) steps = 2; // turning about between two people: one plays again
        }
        move(steps);
        return false;
    }

    /** One card, or all those a 2 asks for. Returns how many came. */
    int draw() {
        int want = Math.max(1, debt), got = 0;
        boolean owed = debt > 0;
        debt = 0;
        for (; got < want; got++) {
            if (stock.isEmpty()) refill();
            if (stock.isEmpty()) break; // everything is in the hands
            hands.get(turn).add(take());
        }
        if (!owed && got == 1 && fits(hands.get(turn).get(hands.get(turn).size() - 1))) drew = true;
        else move(1);
        return got;
    }

    void pass() {
        drew = false;
        move(1);
    }

    private void move(int steps) { turn = ((turn + way * steps) % n + n) % n; }

    private int take() { return stock.remove(stock.size() - 1); }

    private void refill() {
        int top = pile.remove(pile.size() - 1);
        stock.addAll(pile);
        pile.clear();
        pile.add(top);
        Collections.shuffle(stock, random);
    }

    // ---------------------------------------------------------------- the TV

    /** The card the TV plays, or -1 to draw. The 8s wait; the traps are for whoever is about to finish. */
    int choose() {
        List<Integer> can = playable(), hand = hands.get(turn);
        int after = ((turn + way) % n + n) % n, best = -1, most = Integer.MIN_VALUE;
        boolean danger = hands.get(after).size() < 3;
        for (int card : can) {
            int r = card % 13, worth = count(hand, card / 13);
            if (r == EIGHT) worth -= hand.size() > 2 ? 20 : 0;
            else if (special && (r == TWO || r == JACK)) worth += danger ? 15 : -3;
            if (worth > most) {
                most = worth;
                best = card;
            }
        }
        return best;
    }

    /** The suit held most, once this 8 is gone. */
    int favourite(int without) {
        int best = 0;
        List<Integer> hand = new ArrayList<>(hands.get(turn));
        hand.remove((Integer) without);
        for (int s = 1; s < 4; s++) if (count(hand, s) > count(hand, best)) best = s;
        return best;
    }

    private static int count(List<Integer> hand, int suit) {
        int k = 0;
        for (int c : hand) if (c / 13 == suit && c % 13 != EIGHT) k++;
        return k;
    }
}
