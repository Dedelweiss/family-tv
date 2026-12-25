package com.ivantrj.glasslauncher;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Petits chevaux, by the usual French rules: a 6 to leave the stable and to play again, the exact
 * number to stop at the foot of the ladder (too much and one goes back), then 1 to 6 in order,
 * and a last 6 for the cup. Landing on a rival sends it home; behind one's own horse, one stops.
 * Some squares may hide a surprise for whoever stops there.
 */
final class HorsesGame {

    static final int STABLE = -1, FOOT = 55, CUP = 62, ROUND = 56, QUARTER = 14;

    static final class Rules {
        int horses = 2;
        boolean steps = true;   // the ladder one step at a time, with its number
        boolean oneToo;         // a 1 opens the stable as well
        boolean surprises;      // some squares do something
    }

    final Rules rules;
    final int[][] pos;    // for each player and horse: STABLE, 0 to FOOT around, then the ladder and the cup
    final int[] corner;   // of the board, 0 to 3; two players face each other
    int[] team;           // two against two; null when each plays for oneself
    int turn;
    final Map<Integer, Power> special = new HashMap<>(); // by square of the round

    private static final Power[] SPECIAL = {Power.CARROT, Power.MUD, Power.CLOVER, Power.BOLT, Power.SPRING, Power.TWISTER, Power.CARROT, Power.MUD};
    private static final int WALK = 4, LEAP = 8, FRIGHT = 6;

    HorsesGame(int players, Rules rules) {
        this.rules = rules;
        pos = new int[players][rules.horses];
        for (int[] p : pos) Arrays.fill(p, STABLE);
        corner = players == 2 ? new int[] {0, 2} : new int[] {0, 1, 2, 3};
    }

    /** Two against two: partners face each other, and never send each other home. */
    HorsesGame pair(int[] team) {
        this.team = team;
        int[] seen = new int[2];
        for (int p = 0; team != null && p < pos.length; p++) corner[p] = team[p] + 2 * seen[team[p]]++;
        return this;
    }

    /** Two in each quarter, never on a way out of the stable nor at the foot of a ladder. */
    HorsesGame scatter(Random random) {
        List<Power> kinds = new ArrayList<>(Arrays.asList(SPECIAL));
        Collections.shuffle(kinds, random);
        for (int i = 0; i < kinds.size(); i++) special.put(i / 2 * QUARTER + (i % 2 == 0 ? 2 + random.nextInt(4) : 8 + random.nextInt(4)), kinds.get(i));
        return this;
    }

    /** What waits on the square where this horse stands, or null. With nobody to frighten or to change with, it is a clover. */
    Power surprise(int player, int at) {
        Power p = special.get(square(player, at));
        return (p == Power.BOLT || p == Power.TWISTER) && others(player).isEmpty() ? Power.CLOVER : p;
    }

    /** The horses of the others on the round, as {player, horse}. */
    private List<int[]> others(int player) {
        List<int[]> out = new ArrayList<>();
        for (int p = 0; p < pos.length; p++) for (int h = 0; !Teams.same(team, p, player) && h < rules.horses; h++) if (square(p, pos[p][h]) >= 0) out.add(new int[] {p, h});
        return out;
    }

    /** Where a carrot, the mud or the springboard leads from here; null when it cannot. */
    int[] carried(int player, int horse, Power power) {
        int at = pos[player][horse], steps = power == Power.CARROT ? WALK : power == Power.SPRING ? LEAP : -WALK, way = steps < 0 ? -1 : 1;
        int to = Math.max(0, Math.min(FOOT, at + steps));
        while (to != at && mine(player, to)) to -= way;
        if (to == at) return null;
        if (power == Power.SPRING) return new int[] {to};
        int[] path = new int[Math.abs(to - at)];
        for (int i = 0; i < path.length; i++) path[i] = at + way * (i + 1);
        return path;
    }

    /** The lightning: the horse of the others that is furthest runs back. Returns {player, horse, where it was}. */
    int[] frighten(int player) {
        int[] far = null;
        for (int[] o : others(player)) if (far == null || pos[o[0]][o[1]] > pos[far[0]][far[1]]) far = o;
        int was = pos[far[0]][far[1]], to = Math.max(0, was - FRIGHT);
        while (to < was && (mine(far[0], to) || rival(far[0], to) != null)) to++;
        pos[far[0]][far[1]] = to;
        return new int[] {far[0], far[1], was};
    }

    /** The whirlwind: this horse changes places with one of the others. Returns {player, horse, where it was}. */
    int[] exchange(int player, int horse, Random random) {
        List<int[]> all = others(player);
        int[] o = all.get(random.nextInt(all.size()));
        int here = square(player, pos[player][horse]), there = square(o[0], pos[o[0]][o[1]]), was = pos[o[0]][o[1]];
        pos[player][horse] = Math.floorMod(there - corner[player] * QUARTER, ROUND);
        pos[o[0]][o[1]] = Math.floorMod(here - corner[o[0]] * QUARTER, ROUND);
        return new int[] {o[0], o[1], was};
    }

    /** Which square of the shared round, or -1 in the stable and on the ladder. */
    int square(int player, int at) { return at < 0 || at > FOOT ? -1 : (corner[player] * QUARTER + at) % ROUND; }

    private boolean mine(int player, int at) {
        if (at == CUP) return false; // there is room for all
        for (int p : pos[player]) if (p == at) return true;
        int square = square(player, at);
        for (int p = 0; team != null && square >= 0 && p < pos.length; p++) for (int o : pos[p]) if (team[p] == team[player] && square(p, o) == square) return true;
        return false;
    }

    /** Where the horse passes, the last one being where it stops; null when it cannot move. */
    int[] path(int player, int horse, int die) {
        int at = pos[player][horse];
        if (at == CUP) return null;
        if (at == STABLE) return (die == 6 || rules.oneToo && die == 1) && !mine(player, 0) ? new int[] {0} : null;
        if (rules.steps && at >= FOOT) return die == Math.min(6, at - FOOT + 1) && !mine(player, at + 1) ? new int[] {at + 1} : null;
        int end = rules.steps ? FOOT : CUP;
        List<Integer> way = new ArrayList<>();
        for (int k = 1; k <= die; k++) way.add(at + k <= end ? at + k : 2 * end - at - k);
        while (!way.isEmpty() && (mine(player, way.get(way.size() - 1)))) way.remove(way.size() - 1);
        int[] path = new int[way.size()];
        for (int i = 0; i < path.length; i++) path[i] = way.get(i);
        return path.length == 0 ? null : path;
    }

    /** The horses that can use this die. */
    List<Integer> movable(int die) {
        List<Integer> out = new ArrayList<>();
        for (int h = 0; h < rules.horses; h++) if (path(turn, h, die) != null && !(pos[turn][h] == STABLE && twin(h))) out.add(h);
        return out;
    }

    /** Another horse of the stable is already proposed: they are all the same. */
    private boolean twin(int horse) {
        for (int h = 0; h < horse; h++) if (pos[turn][h] == STABLE) return true;
        return false;
    }

    /** Who stands on that square, as {player, horse}, or null. */
    int[] rival(int player, int at) {
        int square = square(player, at);
        for (int p = 0; square >= 0 && p < pos.length; p++) {
            for (int h = 0; !Teams.same(team, p, player) && h < rules.horses; h++) if (square(p, pos[p][h]) == square) return new int[] {p, h};
        }
        return null;
    }

    /** Moves the horse; the rival sent home, or null. */
    int[] move(int horse, int to) {
        int[] out = rival(turn, to);
        pos[turn][horse] = to;
        if (out != null) pos[out[0]][out[1]] = STABLE;
        return out;
    }

    int home(int player) {
        int n = 0;
        for (int p : pos[player]) if (p == CUP) n++;
        return n;
    }

    /** All the horses of the player are in, and those of the partner. */
    boolean won(int player) {
        for (int p = 0; p < pos.length; p++) if (Teams.same(team, p, player) && home(p) < rules.horses) return false;
        return true;
    }

    /** Round the board; whoever has finished lets the partner go on. */
    void next() {
        int from = corner[turn];
        for (int k = 1; k <= 4; k++) for (int p = 0; p < pos.length; p++) if (corner[p] == (from + k) % 4 && home(p) < rules.horses) {
            turn = p;
            return;
        }
    }

    /** How far everybody went: the winner has the most. */
    int[] values() {
        int[] v = new int[pos.length];
        for (int p = 0; p < v.length; p++) for (int o = 0; o < v.length; o++) if (Teams.same(team, o, p)) for (int at : pos[o]) v[p] += at + 1;
        return v;
    }

    // ---------------------------------------------------------------- the TV plays

    /** Takes a rival, brings one home, leaves the stable, or flees. */
    int choose(int die) {
        int best = -1, most = Integer.MIN_VALUE;
        for (int h : movable(die)) {
            int[] way = path(turn, h, die);
            int at = pos[turn][h], to = way[way.length - 1];
            int worth = to + (to == CUP ? 200 : to >= FOOT ? 60 : 0) + (rival(turn, to) != null ? 150 + pos[rival(turn, to)[0]][rival(turn, to)[1]] : 0)
                    + (at == STABLE ? 90 : 0) + liking(special.get(square(turn, to))) + 25 * (chased(at) - chased(to)) - (to < at ? 80 : 0);
            if (worth <= most) continue;
            most = worth;
            best = h;
        }
        return best;
    }

    private static int liking(Power p) { return p == null || p == Power.TWISTER ? 0 : p == Power.MUD ? -40 : 45; }

    /** The rivals six squares behind or less. */
    private int chased(int at) {
        int square = square(turn, at), n = 0;
        for (int p = 0; square >= 0 && p < pos.length; p++) {
            for (int h = 0; !Teams.same(team, p, turn) && h < rules.horses; h++) {
                int other = square(p, pos[p][h]);
                int behind = (square - other + ROUND) % ROUND;
                if (other >= 0 && behind > 0 && behind <= 6) n++;
            }
        }
        return n;
    }
}
