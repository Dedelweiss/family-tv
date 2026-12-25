package com.ivantrj.glasslauncher;

import org.junit.Test;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class BlocksGameTest {

    private static BlocksGame game() { return new BlocksGame(new Random(4)); }

    private static void fillRow(BlocksGame g, int row, int except) {
        for (int c = 0; c < BlocksGame.W; c++) g.cells[row][c] = c == except ? 0 : 1;
    }

    /** An upright bar in the column. */
    private static void bar(BlocksGame g, int column) {
        g.kind = 0;
        g.turn = 1;
        g.x = column - BlocksGame.squares(0, 1)[0][0];
        g.y = 0;
    }

    @Test
    public void allSevenPiecesComeBeforeAnyRepeats() {
        BlocksGame g = game();
        Set<Integer> seen = new HashSet<>();
        for (int i = 0; i < 7; i++) {
            seen.add(g.kind);
            for (int[] row : g.cells) java.util.Arrays.fill(row, 0);
            g.drop();
        }
        assertEquals(7, seen.size());
    }

    @Test
    public void fourRowsScoreMostAndEverythingAboveFalls() {
        BlocksGame g = game();
        for (int r = 16; r < 20; r++) fillRow(g, r, 9);
        g.cells[15][0] = 5;
        bar(g, 9);
        g.y = g.landing();
        g.lock();
        assertEquals(4, g.full.size());
        assertFalse(g.move(-1)); // nothing moves while the rows go
        g.settle();
        assertEquals(800, g.score);
        assertEquals(4, g.rows);
        assertEquals(5, g.cells[19][0]);
        assertEquals(0, g.cells[19][1]);
    }

    @Test
    public void separateRowsGoWithoutTouchingTheOneBetween() {
        BlocksGame g = game();
        fillRow(g, 17, 9);
        fillRow(g, 18, 9);
        g.cells[18][0] = 0;
        fillRow(g, 19, 9);
        bar(g, 9);
        g.y = g.landing();
        g.lock();
        assertEquals(2, g.full.size());
        g.settle();
        assertEquals(0, g.cells[19][0]);
        assertEquals(1, g.cells[19][1]);
        assertEquals(1, g.cells[19][9]);
        assertEquals(1, g.cells[18][9]); // the top of the bar
        assertEquals(0, g.cells[17][9]);
    }

    @Test
    public void aBarAgainstTheWallStillTurns() {
        BlocksGame g = game();
        bar(g, 0);
        g.y = 5;
        assertTrue(g.rotate());
        for (int[] s : BlocksGame.squares(0, g.turn)) assertTrue(g.x + s[0] >= 0);
    }

    @Test
    public void theGameEndsWhenThePiecesReachTheTop() {
        BlocksGame g = game();
        for (int i = 0; i < 60 && !g.over; i++) g.drop();
        assertTrue(g.over);
    }

    @Test
    public void itGetsFasterEveryTenRows() {
        BlocksGame g = game();
        long slow = g.fallMs();
        g.rows = 10;
        assertEquals(2, g.level());
        assertTrue(g.fallMs() < slow);
        g.rows = 130; // still harder at level 14 than at level 13
        long fall = g.fallMs(), lock = g.lockMs();
        g.rows = 120;
        assertTrue(fall < g.fallMs() && lock < g.lockMs());
    }

    private static void clearOne(BlocksGame g) {
        for (int[] row : g.cells) java.util.Arrays.fill(row, 0);
        g.cells[18][0] = 1; // never quite empty
        fillRow(g, 19, 9);
        bar(g, 9);
        g.y = g.landing();
        g.lock();
        g.settle();
    }

    @Test
    public void clearingWithPieceAfterPieceBuildsACombo() {
        BlocksGame g = game();
        clearOne(g);
        assertEquals(100, g.score);
        clearOne(g);
        clearOne(g);
        assertEquals(3, g.combo);
        assertEquals(100 + 150 + 200, g.score);
        g.kind = 1;
        g.x = 0;
        g.y = g.landing();
        g.lock();
        assertEquals(0, g.combo);
    }

    @Test
    public void fourRowsTwiceRunningAndAnEmptyWellPayMore() {
        BlocksGame g = game();
        for (int time = 0; time < 2; time++) {
            for (int r = 16; r < 20; r++) fillRow(g, r, 9);
            bar(g, 9);
            g.y = g.landing();
            g.lock();
            assertTrue(g.clean);
            assertEquals(time == 1, g.twice);
            assertEquals(time == 0 ? 2300 : 1200 + 50 + 1500, g.gained);
            g.settle();
        }
    }

    @Test
    public void greyRowsPushUpFromLevelTen() {
        BlocksGame g = game();
        g.rows = 90;
        for (int i = 0; i < 9; i++) {
            for (int[] row : g.cells) java.util.Arrays.fill(row, 0);
            g.drop();
        }
        for (int[] row : g.cells) java.util.Arrays.fill(row, 0);
        g.drop();
        int holes = 0;
        for (int c : g.cells[19]) if (c == 0) holes++;
        assertEquals(1, holes);
    }

    @Test
    public void theCalmPaceNeverChangesAndTheFirstLevelCounts() {
        BlocksGame calm = new BlocksGame(new Random(1), 10, true), usual = new BlocksGame(new Random(1), 4, false);
        long pace = calm.fallMs();
        calm.rows = usual.rows = 95;
        assertEquals(pace, calm.fallMs());
        assertEquals(0, calm.greyEvery());
        assertEquals(13, usual.level());
    }
}
