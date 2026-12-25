package com.ivantrj.glasslauncher;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * The rules of Blocs, without any drawing: falling pieces of four squares, full rows vanish.
 * When a piece lands and fills rows, they stay in {@link #full} until settle() is called, so
 * the screen has time to show them going.
 */
final class BlocksGame {

    static final int W = 10, H = 20, KINDS = 7;

    /** Each piece in its first position, as {x, y} squares inside a box of SIZE[kind]. */
    private static final int[][][] SHAPES = {
            {{0, 1}, {1, 1}, {2, 1}, {3, 1}}, {{0, 0}, {1, 0}, {0, 1}, {1, 1}}, {{1, 0}, {0, 1}, {1, 1}, {2, 1}},
            {{1, 0}, {2, 0}, {0, 1}, {1, 1}}, {{0, 0}, {1, 0}, {1, 1}, {2, 1}}, {{0, 0}, {0, 1}, {1, 1}, {2, 1}},
            {{2, 0}, {0, 1}, {1, 1}, {2, 1}}};
    private static final int[] SIZE = {4, 2, 3, 3, 3, 3, 3};
    /** A turn that does not fit is tried a little to the side, or one row up. */
    private static final int[][] KICKS = {{0, 0}, {-1, 0}, {1, 0}, {0, -1}, {-2, 0}, {2, 0}};
    private static final int COMBO_POINTS = 50, CLEAN_POINTS = 1500, GREY = KINDS + 1, GREY_LEVEL = 10;
    private static final int[] ROW_POINTS = {0, 100, 300, 500, 800};

    final int[][] cells = new int[H][W]; // 0 empty, otherwise kind + 1
    final List<Integer> full = new ArrayList<>();
    private final int firstLevel;
    final boolean calm; // the speed never changes
    private final Random random;
    private final List<Integer> bag = new ArrayList<>();
    int kind, turn, x, y;
    int next, score, rows;
    int combo;      // pieces in a row that cleared something
    int gained;     // points of the rows now going
    boolean twice, clean, over; // four rows twice running; nothing left in the well
    private boolean lastWasFour;
    private int landed;

    BlocksGame(Random random) { this(random, 1, false); }

    BlocksGame(Random random, int firstLevel, boolean calm) {
        this.firstLevel = firstLevel;
        this.calm = calm;
        this.random = random;
        next = draw();
        spawn();
    }

    int level() { return firstLevel + (calm ? 0 : rows / 10); }

    /** Time for one row of falling; about a frame at level 20, when a piece is on the floor at once. */
    long fallMs() { return Math.max(16, Math.round(800 * Math.pow(0.82, level() - 1))); }

    /** How long a piece on the floor can still be moved, and how many times that starts again. */
    long lockMs() { return Math.max(180, 480 - 20 * (level() - 1)); }

    int waits() { return Math.max(4, 15 - level()); }

    /** From level 10, a grey row pushes up from below: every tenth piece, then more and more often. */
    int greyEvery() { return calm || level() < GREY_LEVEL ? 0 : Math.max(3, 10 - (level() - GREY_LEVEL)); }

    static int[][] squares(int kind, int turn) {
        int[][] out = new int[4][2];
        for (int i = 0; i < 4; i++) {
            int sx = SHAPES[kind][i][0], sy = SHAPES[kind][i][1];
            for (int t = 0; t < turn; t++) {
                int old = sx;
                sx = SIZE[kind] - 1 - sy;
                sy = old;
            }
            out[i][0] = sx;
            out[i][1] = sy;
        }
        return out;
    }

    private boolean fits(int px, int py, int t) {
        for (int[] s : squares(kind, t)) {
            int cx = px + s[0], cy = py + s[1];
            if (cx < 0 || cx >= W || cy >= H || cy >= 0 && cells[cy][cx] != 0) return false;
        }
        return true;
    }

    private boolean busy() { return over || !full.isEmpty(); }

    boolean move(int dx) {
        if (busy() || !fits(x + dx, y, turn)) return false;
        x += dx;
        return true;
    }

    boolean rotate() {
        if (busy()) return false;
        int t = (turn + 1) % 4;
        for (int[] k : KICKS) {
            if (!fits(x + k[0], y + k[1], t)) continue;
            x += k[0];
            y += k[1];
            turn = t;
            return true;
        }
        return false;
    }

    boolean canFall() { return !busy() && fits(x, y + 1, turn); }

    boolean fall() {
        if (!canFall()) return false;
        y++;
        return true;
    }

    /** The row where the piece would land. */
    int landing() {
        int to = y;
        while (fits(x, to + 1, turn)) to++;
        return to;
    }

    void drop() {
        if (busy()) return;
        int to = landing();
        score += 2 * (to - y);
        y = to;
        lock();
    }

    /** Fixes the piece where it is. Without a full row the next one comes at once. */
    void lock() {
        if (busy()) return;
        for (int[] s : squares(kind, turn)) {
            if (y + s[1] < 0) over = true;
            else cells[y + s[1]][x + s[0]] = kind + 1;
        }
        if (over) return;
        for (int r = 0; r < H; r++) {
            boolean whole = true;
            for (int c : cells[r]) whole &= c != 0;
            if (whole) full.add(r);
        }
        if (!full.isEmpty()) {
            count();
            return;
        }
        combo = 0;
        landed++;
        if (greyEvery() > 0 && landed % greyEvery() == 0) pushUp();
        if (!over) spawn();
    }

    private void count() {
        boolean four = full.size() == 4;
        twice = four && lastWasFour;
        lastWasFour = four;
        combo++;
        clean = true;
        for (int r = 0; r < H; r++) if (!full.contains(r)) for (int c : cells[r]) clean &= c == 0;
        gained = (ROW_POINTS[full.size()] * (twice ? 3 : 2) / 2 + COMBO_POINTS * (combo - 1) + (clean ? CLEAN_POINTS : 0)) * level();
    }

    /** Whatever was in the top row has nowhere to go: the game is over. */
    private void pushUp() {
        for (int c : cells[0]) over |= c != 0;
        if (over) return;
        System.arraycopy(cells, 1, cells, 0, H - 1);
        cells[H - 1] = new int[W];
        java.util.Arrays.fill(cells[H - 1], GREY);
        cells[H - 1][random.nextInt(W)] = 0;
    }

    /** Removes the full rows and brings the next piece. */
    void settle() {
        if (full.isEmpty()) return;
        score += gained;
        for (int r : full) {
            System.arraycopy(cells, 0, cells, 1, r);
            cells[0] = new int[W];
        }
        rows += full.size();
        full.clear();
        spawn();
    }

    private void spawn() {
        kind = next;
        next = draw();
        turn = 0;
        x = (W - SIZE[kind]) / 2;
        y = 0;
        if (!fits(x, y, turn)) over = true;
    }

    /** All seven pieces come once before any comes again. */
    private int draw() {
        if (bag.isEmpty()) for (int i = 0; i < KINDS; i++) bag.add(i);
        return bag.remove(random.nextInt(bag.size()));
    }
}
