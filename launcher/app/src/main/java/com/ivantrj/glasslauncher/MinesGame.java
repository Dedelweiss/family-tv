package com.ivantrj.glasslauncher;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/** Démineur. The mines are laid after the first step, so that it is safe and the rest never needs a guess. */
final class MinesGame {

    static final int HIDDEN = 0, OPEN = 1, FLAG = 2;

    final int columns, rows, mines;
    final boolean[] mine;
    final int[] near, state;
    boolean laid, lost;
    boolean fair; // can be finished by reasoning alone
    int blast = -1;
    private final Random random;

    MinesGame(int columns, int rows, int mines, Random random) {
        this.columns = columns;
        this.rows = rows;
        this.mines = mines;
        this.random = random;
        mine = new boolean[columns * rows];
        near = new int[columns * rows];
        state = new int[columns * rows];
    }

    int[] around(int i) {
        int[] out = new int[8];
        int n = 0, x = i % columns, y = i / columns;
        for (int r = Math.max(0, y - 1); r <= Math.min(rows - 1, y + 1); r++) {
            for (int c = Math.max(0, x - 1); c <= Math.min(columns - 1, x + 1); c++) if (r != y || c != x) out[n++] = r * columns + c;
        }
        return Arrays.copyOf(out, n);
    }

    boolean won() {
        if (!laid || lost) return false;
        for (int i = 0; i < mine.length; i++) if (!mine[i] && state[i] != OPEN) return false;
        return true;
    }

    int flagsLeft() {
        int n = mines;
        for (int s : state) if (s == FLAG) n--;
        return n;
    }

    // ---------------------------------------------------------------- playing

    void flag(int i) { if (state[i] != OPEN && !lost) state[i] = FLAG - state[i]; }

    /** Opens a square; on a number whose flags are all there, opens the others around it. */
    void step(int i, long millis) {
        if (lost || state[i] == FLAG) return;
        if (!laid) lay(i, millis);
        if (state[i] == HIDDEN) {
            open(i);
            return;
        }
        int flags = 0;
        for (int k : around(i)) if (state[k] == FLAG) flags++;
        if (flags == near[i]) for (int k : around(i)) if (state[k] == HIDDEN) open(k);
    }

    private void open(int start) {
        if (mine[start]) {
            lost = true;
            if (blast < 0) blast = start;
            state[start] = OPEN;
            return;
        }
        spread(start, state);
    }

    /** An empty square opens its neighbours, and so on. */
    private void spread(int start, int[] state) {
        List<Integer> todo = new ArrayList<>();
        todo.add(start);
        state[start] = OPEN;
        while (!todo.isEmpty()) {
            int i = todo.remove(todo.size() - 1);
            if (near[i] == 0) for (int k : around(i)) {
                if (state[k] == HIDDEN) {
                    state[k] = OPEN;
                    todo.add(k);
                }
            }
        }
    }

    // ---------------------------------------------------------------- laying the mines

    private void lay(int first, long millis) {
        long until = System.nanoTime() + millis * 1_000_000;
        do {
            scatter(first);
            fair = reasoned(first);
        } while (!fair && System.nanoTime() < until);
        laid = true;
    }

    private void scatter(int first) {
        Arrays.fill(mine, false);
        for (int left = mines; left > 0; ) {
            int i = random.nextInt(mine.length), dx = Math.abs(i % columns - first % columns), dy = Math.abs(i / columns - first / columns);
            if (mine[i] || dx < 2 && dy < 2) continue;
            mine[i] = true;
            left--;
        }
        for (int i = 0; i < mine.length; i++) {
            near[i] = 0;
            for (int k : around(i)) if (mine[k]) near[i]++;
        }
    }

    /** Plays it like a careful person: counts around each number, then compares neighbouring numbers. */
    private boolean reasoned(int first) {
        int[] s = new int[mine.length];
        spread(first, s);
        for (boolean news = true; news; ) {
            news = false;
            for (int a = 0; a < s.length; a++) {
                if (s[a] != OPEN || near[a] == 0) continue;
                int[] hidden = hidden(a, s);
                if (hidden.length == 0) continue;
                int left = left(a, s);
                if (settle(hidden, left, s)) {
                    news = true;
                    continue;
                }
                news |= compare(a, hidden, left, s);
            }
        }
        for (int i = 0; i < s.length; i++) if (!mine[i] && s[i] != OPEN) return false;
        return true;
    }

    private int[] hidden(int a, int[] s) { return Arrays.stream(around(a)).filter(k -> s[k] == HIDDEN).toArray(); }

    private int left(int a, int[] s) { return near[a] - (int) Arrays.stream(around(a)).filter(k -> s[k] == FLAG).count(); }

    private boolean settle(int[] hidden, int left, int[] s) {
        if (left == 0) for (int k : hidden) spread(k, s);
        else if (left == hidden.length) for (int k : hidden) s[k] = FLAG;
        else return false;
        return true;
    }

    /** When everything b still hides is also around a, what is left around a holds the difference. */
    private boolean compare(int a, int[] hidden, int left, int[] s) {
        int ax = a % columns, ay = a / columns;
        for (int r = Math.max(0, ay - 2); r <= Math.min(rows - 1, ay + 2); r++) {
            for (int c = Math.max(0, ax - 2); c <= Math.min(columns - 1, ax + 2); c++) {
                int b = r * columns + c;
                if (b == a || s[b] != OPEN || near[b] == 0) continue;
                int[] other = hidden(b, s);
                if (other.length == 0 || other.length >= hidden.length) continue;
                if (!Arrays.stream(other).allMatch(k -> Arrays.stream(hidden).anyMatch(h -> h == k))) continue;
                int[] rest = Arrays.stream(hidden).filter(k -> Arrays.stream(other).noneMatch(h -> h == k)).toArray();
                if (settle(rest, left - left(b, s), s)) return true;
            }
        }
        return false;
    }
}
