package com.ivantrj.glasslauncher;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * The rules of Memory for one to four players, without any drawing. A pair scores and lets
 * the same player go on; a miss stays visible until hide() passes the turn.
 */
final class MemoryGame {

    final int[] cards;   // the picture on each card
    final int[] foundBy; // the player who took it, or -1
    final int[] scores;
    int first = -1, second = -1;
    int turn, tries;

    MemoryGame(int pairs, int players, Random random) {
        List<Integer> deck = new ArrayList<>();
        for (int i = 0; i < pairs; i++) {
            deck.add(i);
            deck.add(i);
        }
        Collections.shuffle(deck, random);
        cards = new int[deck.size()];
        foundBy = new int[deck.size()];
        for (int i = 0; i < cards.length; i++) {
            cards[i] = deck.get(i);
            foundBy[i] = -1;
        }
        scores = new int[players];
    }

    boolean waiting() { return second >= 0; }

    boolean faceUp(int card) { return card == first || card == second || foundBy[card] >= 0; }

    boolean flip(int card) {
        if (waiting() || faceUp(card)) return false;
        if (first < 0) {
            first = card;
            return true;
        }
        tries++;
        if (cards[first] == cards[card]) {
            foundBy[first] = foundBy[card] = turn;
            scores[turn]++;
            first = -1;
        } else {
            second = card;
        }
        return true;
    }

    void hide() {
        if (!waiting()) return;
        first = second = -1;
        turn = (turn + 1) % scores.length;
    }

    boolean over() {
        for (int by : foundBy) if (by < 0) return false;
        return true;
    }

    /** Several when they tie. */
    List<Integer> winners() {
        int best = 0;
        for (int s : scores) best = Math.max(best, s);
        List<Integer> out = new ArrayList<>();
        for (int i = 0; i < scores.length; i++) if (scores[i] == best) out.add(i);
        return out;
    }
}
