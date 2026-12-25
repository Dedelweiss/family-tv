package com.ivantrj.glasslauncher;

import org.junit.Test;

import java.util.Random;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class SudokuTest {

    @Test
    public void everyGridHasOneSolutionAndIsNotAGuessBelowExpert() {
        int[] clues = new int[4];
        for (int level = 0; level < 4; level++) {
            for (int seed = 0; seed < 25; seed++) {
                SudokuGame g = new SudokuGame(level, new Random(seed));
                assertEquals(1, SudokuGame.solutions(g.cells.clone()));
                if (level < 3) assertTrue(SudokuGame.simple(g.cells));
                for (int group = 0; group < 27; group++) {
                    int seen = 0;
                    for (int n = 0; n < 9; n++) seen |= 1 << g.solution[SudokuGame.cell(group, n)];
                    assertEquals(0x3FE, seen);
                }
                clues[level] += SudokuGame.SIZE - g.count(0);
            }
        }
        assertTrue(clues[0] > clues[1] && clues[1] > clues[2] && clues[2] > clues[3]);
    }

    @Test
    public void playingCountsErrorsAndTidiesNotes() {
        SudokuGame g = new SudokuGame(0, new Random(3));
        int i = 0;
        while (g.given[i]) i++;
        int right = g.solution[i], wrong = right % 9 + 1, near = -1;
        for (int j = 0; j < 81; j++) if (j != i && !g.given[j] && SudokuGame.linked(i, j)) near = j;
        g.put(i, wrong);
        assertEquals(1, g.errors);
        assertFalse(g.fixed(i));
        g.undo();
        assertEquals(0, g.cells[i]);
        g.note(near, right);
        assertTrue(g.notes[near] != 0);
        g.put(i, right);
        assertEquals(0, g.notes[near]);
        for (int j = 0; j < 81; j++) if (g.cells[j] == 0) g.hint(j);
        assertTrue(g.won() && g.full() && g.complete(0));
    }
}
