package com.ivantrj.glasslauncher;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.Random;

/** A sudoku with a single solution. Below Expert it never asks to guess: each step has a cell or a digit left alone. */
final class SudokuGame {

    static final int SIZE = 81;
    private static final int[] CLUES = {42, 34, 28, 25};
    private static final int EXPERT = 3, ALL = 0x3FE; // bits 1 to 9

    final int[] solution = new int[SIZE], cells = new int[SIZE], notes = new int[SIZE];
    final boolean[] given = new boolean[SIZE], hinted = new boolean[SIZE];
    int errors, hints;
    private final Deque<int[]> done = new ArrayDeque<>(); // cell, digit, notes before each move

    SudokuGame(int level, Random random) {
        fill(solution, random);
        System.arraycopy(solution, 0, cells, 0, SIZE);
        dig(level, random);
        for (int i = 0; i < SIZE; i++) given[i] = cells[i] != 0;
    }

    static int box(int i) { return i / 27 * 3 + i % 9 / 3; }

    /** The nth cell of a group: nine rows, nine columns, nine boxes. */
    static int cell(int group, int n) {
        int g = group % 9;
        return group < 9 ? g * 9 + n : group < 18 ? n * 9 + g : g / 3 * 27 + g % 3 * 3 + n / 3 * 9 + n % 3;
    }

    static boolean linked(int a, int b) { return a / 9 == b / 9 || a % 9 == b % 9 || box(a) == box(b); }

    // ---------------------------------------------------------------- making one

    private static int free(int[] grid, int cell) {
        int used = 0;
        for (int n = 0; n < 9; n++) used |= 1 << grid[cell(cell / 9, n)] | 1 << grid[cell(9 + cell % 9, n)] | 1 << grid[cell(18 + box(cell), n)];
        return ALL & ~used;
    }

    /** The empty cell with the fewest digits left, or -1. */
    private static int tightest(int[] grid) {
        int best = -1, least = 10;
        for (int i = 0; i < SIZE; i++) {
            int n = grid[i] == 0 ? Integer.bitCount(free(grid, i)) : 10;
            if (n >= least) continue;
            least = n;
            best = i;
        }
        return best;
    }

    private static boolean fill(int[] grid, Random random) {
        int at = tightest(grid);
        if (at < 0) return true;
        List<Integer> digits = new ArrayList<>();
        for (int d = 1, free = free(grid, at); d <= 9; d++) if ((free >> d & 1) != 0) digits.add(d);
        Collections.shuffle(digits, random);
        for (int d : digits) {
            grid[at] = d;
            if (fill(grid, random)) return true;
        }
        grid[at] = 0;
        return false;
    }

    /** How many solutions, up to two. */
    static int solutions(int[] grid) {
        int at = tightest(grid), found = 0;
        if (at < 0) return 1;
        for (int d = 1, free = free(grid, at); d <= 9 && found < 2; d++) {
            if ((free >> d & 1) == 0) continue;
            grid[at] = d;
            found += solutions(grid);
        }
        grid[at] = 0;
        return Math.min(2, found);
    }

    /** Solved only with cells that have one digit left, and digits that have one place left in a group? */
    static boolean simple(int[] from) {
        int[] grid = from.clone();
        for (boolean more = true; more; ) {
            more = false;
            for (int i = 0; i < SIZE; i++) {
                int free = grid[i] == 0 ? free(grid, i) : 0;
                if (Integer.bitCount(free) != 1) continue;
                grid[i] = Integer.numberOfTrailingZeros(free);
                more = true;
            }
            for (int g = 0; g < 27; g++) more |= alone(grid, g);
        }
        for (int v : grid) if (v == 0) return false;
        return true;
    }

    private static boolean alone(int[] grid, int group) {
        int once = 0, twice = 0;
        for (int n = 0; n < 9; n++) {
            int free = grid[cell(group, n)] == 0 ? free(grid, cell(group, n)) : 0;
            twice |= once & free;
            once |= free;
        }
        int only = once & ~twice;
        for (int n = 0; only != 0 && n < 9; n++) {
            int i = cell(group, n), hit = grid[i] == 0 ? free(grid, i) & only : 0;
            if (hit == 0) continue;
            grid[i] = Integer.numberOfTrailingZeros(hit);
            return true; // the others have changed: read them again
        }
        return false;
    }

    /** Takes digits away two by two, facing each other, as in the newspapers. */
    private void dig(int level, Random random) {
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i <= SIZE / 2; i++) order.add(i);
        Collections.shuffle(order, random);
        int left = SIZE;
        for (int i : order) {
            int other = SIZE - 1 - i, a = cells[i], b = cells[other], pair = i == other ? 1 : 2;
            if (left - pair < CLUES[level]) continue;
            cells[i] = cells[other] = 0;
            if (level == EXPERT ? solutions(cells.clone()) == 1 : simple(cells)) {
                left -= pair;
            } else {
                cells[i] = a;
                cells[other] = b;
            }
        }
    }

    // ---------------------------------------------------------------- playing

    boolean fixed(int i) { return given[i] || hinted[i]; }

    private void keep(int i) { done.push(new int[] {i, cells[i], notes[i]}); }

    /** The same digit again takes it away; 0 empties the cell. */
    void put(int i, int digit) {
        if (fixed(i)) return;
        keep(i);
        cells[i] = cells[i] == digit ? 0 : digit;
        notes[i] = 0;
        if (cells[i] == 0) return;
        if (cells[i] != solution[i]) errors++;
        else tidy(i);
    }

    /** A digit in place is no longer possible around it. */
    private void tidy(int i) { for (int j = 0; j < SIZE; j++) if (linked(i, j)) notes[j] &= ~(1 << cells[i]); }

    void note(int i, int digit) {
        if (fixed(i) || cells[i] != 0) return;
        keep(i);
        notes[i] ^= 1 << digit;
    }

    void hint(int i) {
        if (fixed(i)) return;
        cells[i] = solution[i];
        notes[i] = 0;
        hinted[i] = true;
        hints++;
        tidy(i);
    }

    boolean canUndo() { return !done.isEmpty(); }

    void undo() {
        int[] was = done.pop();
        if (fixed(was[0])) return; // a hint stays
        cells[was[0]] = was[1];
        notes[was[0]] = was[2];
    }

    int count(int digit) {
        int n = 0;
        for (int v : cells) if (v == digit) n++;
        return n;
    }

    boolean full() { return count(0) == 0; }

    boolean won() { return java.util.Arrays.equals(cells, solution); }

    /** The same digit stands in its row, its column or its box. */
    boolean clash(int i) {
        for (int j = 0; j < SIZE; j++) if (j != i && cells[i] != 0 && cells[j] == cells[i] && linked(i, j)) return true;
        return false;
    }

    /** A row, a column or a box is right from one end to the other. */
    boolean complete(int group) {
        for (int n = 0; n < 9; n++) if (cells[cell(group, n)] != solution[cell(group, n)]) return false;
        return true;
    }
}
