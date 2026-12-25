package com.ivantrj.glasslauncher;

import java.util.Random;

/** A game of Nos villes between two turns, as one line of text: numbers, then the names. */
final class EstateSave {

    private static final int VERSION = 3, HEAD = 6;

    static String write(EstateGame g) {
        EstateProperty p = g.property;
        StringBuilder s = new StringBuilder().append(VERSION).append(' ').append(g.money.length).append(' ').append(g.limit)
                .append(' ').append(g.round).append(' ').append(g.turn).append(' ').append(g.doubles);
        for (int[] list : new int[][] {g.money, g.pos, g.jail, g.passes, g.ruined, p.owner, p.buildings}) for (int v : list) s.append(' ').append(v);
        for (boolean[] list : new boolean[][] {g.out, p.mortgaged}) for (boolean v : list) s.append(v ? " 1" : " 0");
        return s.append('|').append(String.join("|", g.names)).toString();
    }

    /** Null when the text is not a saved game of this version. */
    static EstateGame read(String saved, Random random) {
        try {
            String[] parts = saved.split("\\|"), numbers = parts[0].split(" ");
            int[] v = new int[numbers.length];
            for (int i = 0; i < v.length; i++) v[i] = Integer.parseInt(numbers[i]);
            int n = v[1];
            if (v[0] != VERSION || n < 2 || n > 6 || parts.length != n + 1 || v.length != HEAD + 6 * n + 3 * EstateBoard.SIZE) return null;
            EstateGame g = new EstateGame(java.util.Arrays.copyOfRange(parts, 1, n + 1), v[2], random);
            g.round = v[3];
            g.turn = v[4];
            g.doubles = v[5];
            int at = HEAD;
            for (int[] list : new int[][] {g.money, g.pos, g.jail, g.passes, g.ruined, g.property.owner, g.property.buildings}) {
                System.arraycopy(v, at, list, 0, list.length);
                at += list.length;
            }
            for (boolean[] list : new boolean[][] {g.out, g.property.mortgaged}) for (int i = 0; i < list.length; i++) list[i] = v[at++] == 1;
            return g.out[g.turn] ? null : g;
        } catch (RuntimeException e) {
            return null;
        }
    }

    private EstateSave() {}
}
