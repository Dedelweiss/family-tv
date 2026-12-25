package com.ivantrj.glasslauncher;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Bataille: the higher card takes both, the ace above all. Equal: a card face down, then one face up.
 * Some cards may hide a power, which plays when they are turned over and then hides under another card.
 */
final class WarGame {

    static final int TIED = -1;

    final List<Deque<Integer>> packs = new ArrayList<>();
    /** What each has laid since the last trick; with a battle, every second card lies face down. */
    final List<List<Integer>> laid = new ArrayList<>();
    int tricks, battles;
    /** Which cards hide what; the powers of the last flip that remain to be played, as {player, power}. */
    final Map<Integer, Power> hidden = new HashMap<>();
    final Deque<int[]> sparks = new ArrayDeque<>();
    final int[] force = new int[2];                 // of the cards turned over
    private final boolean[] shielded = new boolean[2];
    private final Random random;

    WarGame(Random random) {
        this.random = random;
        int[] deck = PokerGame.shuffled(random);
        for (int p = 0; p < 2; p++) {
            packs.add(new ArrayDeque<>());
            laid.add(new ArrayList<>());
            for (int i = p; i < 52; i += 2) packs.get(p).add(deck[i]);
        }
    }

    static final Power[] POWERS = {Power.BOLT, Power.POTION, Power.SHEEP, Power.SHIELD, Power.MAGNET, Power.BOMB, Power.TWISTER};
    private static final int HIDDEN = 9, MOVED = 3, STRONGER = 5;

    /** Hides powers under cards of both packs. */
    WarGame withPowers() {
        while (hidden.size() < HIDDEN) hide(POWERS[hidden.size() % POWERS.length]);
        return this;
    }

    private void hide(Power power) {
        int card;
        do card = random.nextInt(52); while (hidden.containsKey(card) || laid.get(0).contains(card) || laid.get(1).contains(card));
        hidden.put(card, power);
    }

    boolean battle() { return !laid.get(0).isEmpty(); }

    /** Turns the cards over, plays their powers, and says who takes the trick, or TIED. */
    int flip() {
        lay();
        while (!sparks.isEmpty()) spark();
        return result();
    }

    /** Both turn a card over, two in a battle. */
    void lay() {
        for (int p = 0; p < 2; p++) {
            int cards = battle(p) ? 2 : 1;
            while (cards-- > 0 && !packs.get(p).isEmpty()) laid.get(p).add(packs.get(p).poll());
        }
        for (int p = 0; p < 2; p++) {
            force[p] = PokerHands.value(up(p));
            shielded[p] = false;
            Power power = hidden.remove(up(p));
            if (power == null) continue;
            sparks.add(new int[] {p, power.ordinal()});
            hide(power);
        }
    }

    /** Plays the next power: {@code player} turned it over. */
    void spark() {
        int[] s = sparks.poll();
        int me = s[0], other = 1 - me;
        switch (Power.values()[s[1]]) {
            case BOLT: force[other] = 0; break;
            case POTION: force[me] += STRONGER; break;
            case SHEEP: force[me] = 0; break;
            case SHIELD: shielded[me] = true; break;
            case MAGNET: move(other, me); break;
            case BOMB: move(me, other); break;
            default: Collections.swap(packs, 0, 1);
        }
    }

    /** Nobody loses the last card that way. */
    private void move(int from, int to) {
        for (int i = 0; i < MOVED && packs.get(from).size() > 1; i++) packs.get(to).add(packs.get(from).poll());
    }

    /** Whose shield saves the cards of this trick, or TIED. */
    int saved(int winner) { return shielded[1 - winner] ? 1 - winner : TIED; }

    int result() {
        int a = force[0], b = force[1];
        if (a != b) return a > b ? 0 : 1;
        if (packs.get(0).isEmpty()) return 1; // nothing left to fight with
        if (packs.get(1).isEmpty()) return 0;
        battles++;
        return TIED;
    }

    private boolean battle(int p) { return !laid.get(p).isEmpty(); }

    int up(int p) { return laid.get(p).get(laid.get(p).size() - 1); }

    /** Under the winner's pack, shuffled: in a fixed order some games would never end. */
    int take(int winner) {
        int loser = 1 - winner;
        if (saved(winner) != TIED) packs.get(loser).addAll(laid.get(loser));
        List<Integer> all = new ArrayList<>(laid.get(winner));
        if (saved(winner) == TIED) all.addAll(laid.get(loser));
        Collections.shuffle(all, random);
        packs.get(winner).addAll(all);
        laid.get(0).clear();
        laid.get(1).clear();
        tricks++;
        return all.size();
    }

    /** Who has every card, or TIED while both still have some. */
    int winner() { return packs.get(0).isEmpty() ? 1 : packs.get(1).isEmpty() ? 0 : TIED; }

    /** Who holds more cards. */
    int ahead() { return Integer.compare(packs.get(1).size(), packs.get(0).size()) > 0 ? 1 : packs.get(0).size() == packs.get(1).size() ? TIED : 0; }
}
