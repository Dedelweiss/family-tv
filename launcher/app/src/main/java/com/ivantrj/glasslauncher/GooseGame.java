package com.ivantrj.glasslauncher;

/**
 * The rules of the goose game, without drawing: forty squares from the start to the last town, one
 * die, two to six players. Only the die (and a goose) triggers a square; the steps won or
 * lost in a dare or a photo do not.
 */
final class GooseGame {

    static final int END = 40, START = 1;

    enum Kind { PLAIN, DARE, PHOTO, CITY, GOOSE, BRIDGE, SLEEP, PLANE, END }

    private static final int[] DARES = {3, 11, 15, 22, 26, 31, 35, 38}, PHOTOS = {7, 16, 24, 33}, GEESE = {9, 18, 27, 36};
    private static final int[] TOWNS = {28, 5, 20, 13}; // the squares of the first four towns
    static final int BRIDGE = 6, BRIDGE_TO = 12;
    static final int SLEEP = 30, PLANE = 37, PLANE_TO = 25;

    final int[] pos;
    final boolean[] skips; // misses the next turn
    int turn, die;
    boolean again;         // the same player plays once more

    private final boolean exact; // too many steps: back from the end

    GooseGame(int players, boolean exact) {
        this.exact = exact;
        pos = new int[players];
        java.util.Arrays.fill(pos, START);
        skips = new boolean[players];
    }

    static Kind kind(int square) {
        if (square == END) return Kind.END;
        if (square == BRIDGE) return Kind.BRIDGE;
        if (square == SLEEP) return Kind.SLEEP;
        if (square == PLANE) return Kind.PLANE;
        if (city(square) != null) return Kind.CITY;
        for (int s : DARES) if (s == square) return Kind.DARE;
        for (int s : PHOTOS) if (s == square) return Kind.PHOTO;
        for (int s : GEESE) if (s == square) return Kind.GOOSE;
        return Kind.PLAIN;
    }

    /** The town on that square; null elsewhere. */
    static OurPlaces.Town city(int square) {
        for (int i = 0; i < TOWNS.length; i++) if (TOWNS[i] == square) return OurPlaces.now().town(i);
        return null;
    }

    int here() { return pos[turn]; }

    /** Every square walked on, in order: the end must be reached exactly, or one walks back. */
    int[] path(int steps) {
        int[] out = new int[Math.abs(steps)];
        int at = here(), way = steps < 0 ? -1 : 1;
        for (int i = 0; i < out.length; i++) {
            if (at == END && !exact) return java.util.Arrays.copyOf(out, i);
            if (at == END) way = -1;
            at = Math.max(START, at + way);
            out[i] = at;
        }
        return out;
    }

    void walk(int steps) {
        int[] path = path(steps);
        if (path.length > 0) pos[turn] = path[path.length - 1];
    }

    void jump(int square) { pos[turn] = square; }

    boolean over() {
        for (int p : pos) if (p == END) return true;
        return false;
    }

    /** Passes the turn; whoever must miss one is jumped over once. */
    void next() {
        if (again) {
            again = false;
            return;
        }
        do {
            turn = (turn + 1) % pos.length;
            if (!skips[turn]) return;
            skips[turn] = false;
        } while (true);
    }
}
