package com.ivantrj.glasslauncher;

/** The piles: for every layer, its first line, then for every line where it begins and how many tiles it has. In half tiles. */
final class MahjongShapes {

    static final String[] SMALL_NAMES = {"La terrasse", "La croix", "Les deux tours", "L'escalier", "Le bassin"};
    static final String[] LARGE_NAMES = {"La tortue", "La pyramide", "La forteresse", "Le papillon", "La vague"};

    /** Each row: layer, y, then x and count, several times when the line has holes. */
    static int[][] rows(boolean large, int shape) {
        if (!large) return shape == 0 ? TERRACE : shape == 1 ? CROSS : shape == 2 ? towers() : shape == 3 ? stairs() : POOL;
        return shape == 0 ? TURTLE : shape == 1 ? pyramid() : shape == 2 ? fortress() : shape == 3 ? BUTTERFLY : wave();
    }

    private static final int[][] TERRACE = {{0, 0, 0, 10}, {0, 2, 0, 10}, {0, 4, 0, 10}, {0, 6, 0, 10}, {0, 8, 0, 10},
            {1, 2, 4, 6}, {1, 4, 4, 6}, {1, 6, 4, 6}, {2, 3, 8, 2}, {2, 5, 8, 2}};

    private static final int[][] CROSS = {{0, 0, 4, 6}, {0, 2, 0, 10}, {0, 4, 0, 10}, {0, 6, 0, 10}, {0, 8, 4, 6},
            {1, 2, 2, 8}, {1, 4, 2, 8}, {1, 6, 2, 8}, {2, 4, 4, 6}};

    /** Water in the middle, a wall three tiles high at the back and the front. */
    private static final int[][] POOL = {{0, 0, 0, 10}, {0, 2, 0, 1, 18, 1}, {0, 4, 0, 1, 18, 1}, {0, 6, 0, 1, 18, 1}, {0, 8, 0, 10},
            {1, 0, 0, 10}, {1, 2, 0, 1, 18, 1}, {1, 4, 0, 1, 18, 1}, {1, 6, 0, 1, 18, 1}, {1, 8, 0, 10}, {2, 0, 0, 10}, {2, 8, 0, 10}};

    private static final int[][] TURTLE = {{0, 0, 2, 12}, {0, 2, 6, 8}, {0, 4, 4, 10}, {0, 6, 2, 12}, {0, 8, 2, 12}, {0, 10, 4, 10}, {0, 12, 6, 8}, {0, 14, 2, 12},
            {0, 7, 0, 1, 26, 2}, {1, 2, 8, 6}, {1, 4, 8, 6}, {1, 6, 8, 6}, {1, 8, 8, 6}, {1, 10, 8, 6}, {1, 12, 8, 6},
            {2, 4, 10, 4}, {2, 6, 10, 4}, {2, 8, 10, 4}, {2, 10, 10, 4}, {3, 6, 12, 2}, {3, 8, 12, 2}, {4, 7, 13, 1}};

    private static final int[][] BUTTERFLY = {{0, 0, 6, 4, 14, 1, 16, 4}, {0, 2, 2, 6, 14, 1, 16, 6}, {0, 4, 0, 7, 14, 1, 16, 7}, {0, 6, 4, 5, 14, 1, 16, 5},
            {0, 8, 4, 5, 14, 1, 16, 5}, {0, 10, 0, 7, 14, 1, 16, 7}, {0, 12, 2, 6, 14, 1, 16, 6}, {0, 14, 6, 4, 14, 1, 16, 4},
            {1, 2, 4, 4, 18, 4}, {1, 4, 4, 4, 18, 4}, {1, 6, 6, 3, 18, 3}, {1, 8, 6, 3, 18, 3}, {1, 10, 4, 4, 18, 4}, {1, 12, 4, 4, 18, 4},
            {2, 3, 7, 1, 21, 1}, {2, 11, 7, 1, 21, 1}};

    private static int[][] towers() {
        int[][] r = new int[5 + 3 + 2 + 2][];
        int n = 0;
        for (int y = 0; y < 5; y++) r[n++] = y == 2 ? new int[] {0, 4, 0, 10} : new int[] {0, 2 * y, 0, 4, 12, 4};
        for (int y = 1; y < 4; y++) r[n++] = new int[] {1, 2 * y, 1, 3, 13, 3};
        for (int y = 0; y < 2; y++) r[n++] = new int[] {2, 3 + 2 * y, 2, 2, 14, 2};
        for (int y = 0; y < 2; y++) r[n++] = new int[] {3, 3 + 2 * y, 3, 1, 15, 1};
        return r;
    }

    private static int[][] stairs() {
        int[][] r = new int[16][];
        for (int y = 0; y < 5; y++) {
            r[y] = new int[] {0, 2 * y, 2 * y, 6};
            r[5 + y] = new int[] {1, 2 * y, 2 * y + 1, 5};
            r[10 + y] = new int[] {2, 2 * y, 2 * y + 3, 3};
        }
        r[15] = new int[] {3, 4, 8, 2};
        return r;
    }

    private static int[][] pyramid() {
        int[][] r = new int[7 + 5 + 3 + 2][];
        int n = 0;
        for (int y = 0; y < 7; y++) r[n++] = new int[] {0, 1 + 2 * y, 2, 12};
        for (int y = 0; y < 5; y++) r[n++] = new int[] {1, 3 + 2 * y, 6, 8};
        for (int y = 0; y < 3; y++) r[n++] = new int[] {2, 5 + 2 * y, 10, 4};
        for (int y = 0; y < 2; y++) r[n++] = new int[] {3, 6 + 2 * y, 10, 4};
        return r;
    }

    /** Four towers and their walls around a yard. */
    private static int[][] fortress() {
        int[][] r = new int[8 + 6 + 4 + 2][];
        int n = 0;
        for (int y = 0; y < 8; y++) r[n++] = y > 1 && y < 6 ? new int[] {0, 2 * y, 0, 4, 20, 4} : new int[] {0, 2 * y, 0, 14};
        for (int y : new int[] {0, 2, 4, 10, 12, 14}) r[n++] = new int[] {1, y, 0, 3, 22, 3};
        for (int y : new int[] {1, 3, 11, 13}) r[n++] = new int[] {2, y, 1, 2, 23, 2};
        for (int y : new int[] {2, 12}) r[n++] = new int[] {3, y, 2, 1, 24, 1};
        return r;
    }

    private static int[][] wave() {
        int[][] r = new int[8 + 6 + 4 + 2][];
        int n = 0;
        for (int y = 0; y < 8; y++) r[n++] = new int[] {0, 2 * y, y, 10};
        for (int y = 1; y < 7; y++) r[n++] = new int[] {1, 2 * y, y + 3, 7};
        for (int y = 2; y < 6; y++) r[n++] = new int[] {2, 2 * y, y + 6, 4};
        for (int y = 3; y < 5; y++) r[n++] = new int[] {3, 2 * y, y + 7, 3};
        return r;
    }

    private MahjongShapes() {}
}
