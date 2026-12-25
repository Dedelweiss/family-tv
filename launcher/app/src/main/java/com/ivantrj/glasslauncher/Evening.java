package com.ivantrj.glasslauncher;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/** Several short games in a row with the same people: each one gives points for the place, and they add up. */
final class Evening {

    /** The short games that everyone plays with a phone, by their name in the menu. */
    static final String[] GAMES = {"Dessin", "Où est-ce ?", "8 américain", "Pong", "Président", "Bataille", "Petits chevaux"};
    static final String[] ART = {"pencil", "globe", "eights", "pong", "president", "war", "horse0"};
    /** How many people each one needs: a drawing with two gives both the same points. */
    private static final int[] LEAST = {3, 2, 2, 2, 3, 2, 2}, MOST = {6, 6, 6, 4, 6, 2, 4};
    private static final int[] POINTS = {5, 3, 2, 1, 0, 0};

    final Party party;
    final boolean lastDoubles;
    final List<Integer> games; // places in GAMES
    final int[] total;
    final List<int[]> gained = new ArrayList<>(); // of each game over
    private int[] heard; // the game has ended, its board has not been shown yet

    Evening(Party party, int count, boolean lastDoubles, Random random) {
        this.party = party;
        this.lastDoubles = lastDoubles;
        total = new int[party.size()];
        games = fitting(party.size());
        Collections.shuffle(games, random);
        while (games.size() > count) games.remove(games.size() - 1);
    }

    static List<Integer> fitting(int players) {
        List<Integer> out = new ArrayList<>();
        for (int i = 0; i < GAMES.length; i++) if (players >= LEAST[i] && players <= MOST[i]) out.add(i);
        return out;
    }

    int at() { return gained.size(); }

    boolean over() { return at() >= games.size(); }

    boolean doubled(int game) { return lastDoubles && game == games.size() - 1; }

    /** The games that could be played instead: they fit the table and are not in the evening. */
    List<Integer> spare() {
        List<Integer> out = fitting(party.size());
        out.removeAll(games);
        return out;
    }

    void change(int i, int game) { if (i >= at() && spare().contains(game)) games.set(i, game); }

    /** From Scores, when a game ends; higher is better. */
    void heard(int[] values) { if (!over() && values.length == total.length) heard = values.clone(); }

    /** Adds the points of the game that has just ended, if one has. */
    boolean settle() {
        if (heard == null) return false;
        int[] points = points(heard, doubled(at()));
        for (int i = 0; i < total.length; i++) total[i] += points[i];
        gained.add(points);
        heard = null;
        return true;
    }

    /** The game is left out: nobody gains anything. */
    void skip() {
        heard = null;
        games.remove(at());
    }

    /** Equal results share the better place. */
    static int[] points(int[] values, boolean doubled) {
        int[] place = Podium.places(values), out = new int[values.length];
        for (int i = 0; i < out.length; i++) out[i] = POINTS[Math.min(POINTS.length - 1, place[i] - 1)] * (doubled ? 2 : 1);
        return out;
    }
}
