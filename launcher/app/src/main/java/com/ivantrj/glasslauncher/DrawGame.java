package com.ivantrj.glasslauncher;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/** One draws, the others guess: whose turn, the words, the points. */
final class DrawGame {

    enum Guess { RIGHT, CLOSE, WRONG }

    static final int CHOICE = 3;

    final int[] scores;
    final boolean[] found;
    final int turns;          // in the whole game
    int turn;
    int[] team;               // null when each plays for oneself
    String word;              // null while the drawer chooses
    private final List<String> words;
    private int next;

    DrawGame(int players, int each, List<String> words, Random random) {
        scores = new int[players];
        found = new boolean[players];
        turns = players * each;
        this.words = new ArrayList<>(words);
        Collections.shuffle(this.words, random);
    }

    int drawer() { return turn % scores.length; }

    String[] proposed() {
        String[] out = new String[CHOICE];
        for (int i = 0; i < CHOICE; i++) out[i] = words.get(next++ % words.size());
        return out;
    }

    /** Three points for the first to find it, then two, then one; the drawer gains two with the first. */
    Guess guess(int player, String text) {
        if (word == null || player == drawer() || found[player]) return Guess.WRONG;
        String a = plain(text), b = plain(word);
        if (!a.equals(b)) return b.length() > 3 && distance(a, b) == 1 ? Guess.CLOSE : Guess.WRONG;
        int before = count();
        if (team != null) { // the first to find it scores for the team, whoever draws
            for (int p = 0; p < scores.length; p++) if (team[p] == team[player]) scores[p]++;
            found[player] = true;
            return Guess.RIGHT;
        }
        scores[player] += Math.max(1, 3 - before);
        if (before == 0) scores[drawer()] += 2;
        found[player] = true;
        return Guess.RIGHT;
    }

    private int count() {
        int n = 0;
        for (boolean f : found) if (f) n++;
        return n;
    }

    boolean allFound() { return count() == (team == null ? scores.length - 1 : 1); }

    void next() {
        turn++;
        word = null;
        java.util.Arrays.fill(found, false);
    }

    boolean over() { return turn >= turns; }

    /** The best score; several names when they tie. */
    List<Integer> winners() {
        int best = 0;
        for (int s : scores) best = Math.max(best, s);
        List<Integer> out = new ArrayList<>();
        for (int p = 0; p < scores.length; p++) if (scores[p] == best) out.add(p);
        return out;
    }

    /** Without accents, case, article or plural. */
    static String plain(String s) {
        String t = Normalizer.normalize(s.toLowerCase(Locale.FRENCH).replace("œ", "oe"), Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        t = t.replaceAll("[’']", " ").replaceAll("[^a-z0-9]+", " ").trim().replaceFirst("^(les|des|une|un|le|la|l) ", "");
        return t.replaceAll("(?<=[a-z]{3})[sx]\\b", "").replace(" ", "");
    }

    private static int distance(String a, String b) {
        int[] row = new int[b.length() + 1];
        for (int j = 0; j < row.length; j++) row[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            int corner = row[0];
            row[0] = i;
            for (int j = 1; j < row.length; j++) {
                int up = row[j];
                row[j] = Math.min(Math.min(up, row[j - 1]) + 1, corner + (a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1));
                corner = up;
            }
        }
        return row[b.length()];
    }
}
