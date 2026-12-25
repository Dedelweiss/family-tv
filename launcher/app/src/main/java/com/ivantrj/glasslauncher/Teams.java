package com.ivantrj.glasslauncher;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/** Who is with whom, while the teams are being made. */
final class Teams {

    final int[] of;       // the team of each player
    final boolean pairs;  // two against two, always
    final int least;      // people in a team
    int count = 2;

    Teams(int players, boolean pairs, int least) {
        of = new int[players];
        this.pairs = pairs;
        this.least = least;
        deal();
    }

    /** {@code team} null: each for oneself. */
    static boolean same(int[] team, int a, int b) { return a == b || team != null && team[a] == team[b]; }

    private void deal() { for (int i = 0; i < of.length; i++) of[i] = i % count; }

    List<Integer> members(int team) {
        List<Integer> out = new ArrayList<>();
        for (int i = 0; i < of.length; i++) if (of[i] == team) out.add(i);
        return out;
    }

    private int most() { return pairs ? 2 : Math.max(2, Math.min(4, of.length / 2)); }

    boolean canCount() { return most() > 2; }

    /** Two teams, three, four, then two again. */
    int nextCount() { return count >= most() ? 2 : count + 1; }

    void recount() {
        count = nextCount();
        deal();
    }

    void shuffle(Random random) {
        List<Integer> all = new ArrayList<>();
        for (int i = 0; i < of.length; i++) all.add(i % count);
        Collections.shuffle(all, random);
        for (int i = 0; i < of.length; i++) of[i] = all.get(i);
    }

    /** To that team; two against two, someone comes back the other way. */
    void move(int player, int team) {
        if (team < 0 || team >= count || of[player] == team) return;
        if (pairs) of[members(team).get(members(of[player]).indexOf(player))] = of[player];
        of[player] = team;
    }

    boolean ready() {
        for (int t = 0; t < count; t++) if (members(t).size() < least) return false;
        return true;
    }

    /** The players one team after the other, for games where the order matters. */
    static int[] alternated(int[] team) {
        List<Integer> out = new ArrayList<>();
        for (int round = 0; out.size() < team.length; round++) {
            int[] seen = new int[team.length];
            List<Integer> now = new ArrayList<>();
            for (int i = 0; i < team.length; i++) if (seen[team[i]]++ == round) now.add(i);
            now.sort((a, b) -> team[a] - team[b]);
            out.addAll(now);
        }
        int[] order = new int[team.length];
        for (int i = 0; i < order.length; i++) order[i] = out.get(i);
        return order;
    }
}
