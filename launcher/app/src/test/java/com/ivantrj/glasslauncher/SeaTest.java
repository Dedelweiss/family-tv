package com.ivantrj.glasslauncher;

import org.junit.Test;

import java.util.Random;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class SeaTest {

    @Test
    public void shipsStayInsideAndApart() {
        for (int seed = 0; seed < 200; seed++) {
            SeaGame.Fleet f = new SeaGame.Fleet(new Random(seed));
            int n = 0;
            for (int i = 0; i < 100; i++) if (f.ship(i) >= 0) n++;
            assertEquals(17, n); // 5 + 4 + 3 + 3 + 2: none overlaps, none sticks out
        }
        SeaGame.Fleet f = lined();
        assertFalse(f.fits(0, 6, false));  // over the right edge
        assertFalse(f.fits(0, 60, true));  // over the bottom
        assertFalse(f.fits(0, 10, false)); // on the cruiser
        assertTrue(f.place(0, 55, false));
        assertEquals(0, f.ship(59));
        assertEquals(-1, f.ship(0));
        f.at[0] = -1; // lifted
        assertEquals(5, f.afloat());
        assertEquals('.', f.seen(55));
    }

    /** Ship k lies at the start of line k. */
    private static SeaGame.Fleet lined() {
        SeaGame.Fleet f = new SeaGame.Fleet(new Random(1));
        java.util.Arrays.fill(f.at, -1);
        for (int k = 0; k < 5; k++) assertTrue(f.place(k, 10 * k, false));
        return f;
    }

    @Test
    public void turnsHitsAndTheEnd() {
        for (boolean again : new boolean[] {false, true}) {
            SeaGame g = new SeaGame(again, 0, new Random(2));
            for (int i = 0; i < 2; i++) g.fleets[i] = lined();
            assertEquals(SeaGame.MISS, g.fire(99));
            assertEquals(1, g.turn);
            assertEquals(SeaGame.HIT, g.fire(40));
            assertEquals(again ? 1 : 0, g.turn);
            g.turn = 1;
            assertEquals(SeaGame.REFUSED, g.fire(40));
            assertEquals('x', g.fleets[0].seen(40));
            assertEquals(SeaGame.SUNK, g.fire(41));
            assertEquals('#', g.fleets[0].seen(40));
            assertEquals(4, g.fleets[0].afloat());
            for (int k = 0; k < 4; k++) for (int i = 0; i < SeaGame.LENGTHS[k]; i++) {
                assertEquals(-1, g.winner);
                g.turn = 1;
                g.fire(10 * k + i);
            }
            assertEquals(1, g.winner);
            assertEquals(SeaGame.REFUSED, g.fire(70));
        }
        assertEquals("B4", SeaGame.name(31));
    }

    @Test
    public void everyLevelFinishesAndTheBetterNeedFewerShots() {
        double before = 200;
        for (int level = 0; level < 5; level++) {
            int shots = 0, games = 150;
            for (int seed = 0; seed < games; seed++) {
                SeaGame g = new SeaGame(false, 0, new Random(seed));
                SeaBot bot = new SeaBot(level, new Random(seed + 7));
                while (g.winner < 0) {
                    g.turn = 0;
                    assertTrue(g.fire(bot.choose(g.fleets[1])) != SeaGame.REFUSED);
                }
                shots += g.shots[0];
            }
            double mean = shots / (double) games;
            System.out.println("sea level " + level + ": " + mean);
            assertTrue("level " + level + ": " + mean + " after " + before, mean < before - 1);
            before = mean;
        }
        assertTrue(before < 50);
    }
}
