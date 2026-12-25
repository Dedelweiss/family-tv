package com.ivantrj.glasslauncher;

import org.junit.Test;

import java.util.Random;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class MinesTest {

    @Test
    public void theFirstStepIsSafeAndNoGuessIsNeeded() {
        int[][] sizes = {{10, 7, 9}, {15, 9, 22}, {20, 11, 40}};
        for (int[] z : sizes) {
            int fair = 0;
            for (int seed = 0; seed < 15; seed++) {
                MinesGame g = new MinesGame(z[0], z[1], z[2], new Random(seed));
                int first = seed * 7 % (z[0] * z[1]);
                g.step(first, 1500);
                assertFalse(g.lost);
                assertEquals(0, g.near[first]);
                if (g.fair) fair++;
                int n = 0;
                for (boolean m : g.mine) if (m) n++;
                assertEquals(z[2], n);
            }
            assertTrue(z[0] + ": " + fair, fair > 13);
        }
    }

    @Test
    public void flagsProtectAndNumbersOpenTheirNeighbours() {
        MinesGame g = new MinesGame(10, 7, 9, new Random(4));
        g.step(33, 500);
        for (int i = 0; i < 70; i++) if (g.mine[i]) g.flag(i);
        assertEquals(0, g.flagsLeft());
        for (int i = 0; i < 70; i++) if (g.mine[i]) g.step(i, 0);
        assertFalse(g.lost);
        for (int round = 0; round < 9; round++) for (int i = 0; i < 70; i++) if (g.state[i] == MinesGame.OPEN) g.step(i, 0);
        assertTrue(g.won());
        g = new MinesGame(10, 7, 9, new Random(4));
        g.step(33, 500);
        for (int i = 0; i < 70; i++) if (g.mine[i]) { g.step(i, 0); break; }
        assertTrue(g.lost && !g.won());
    }
}
