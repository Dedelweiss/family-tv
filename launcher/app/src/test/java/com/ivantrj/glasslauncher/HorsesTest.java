package com.ivantrj.glasslauncher;

import org.junit.Test;

import java.util.Random;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class HorsesTest {

    private static HorsesGame game(int players, boolean steps) {
        HorsesGame.Rules r = new HorsesGame.Rules();
        r.steps = steps;
        return new HorsesGame(players, r);
    }

    @Test
    public void aSixOpensTheStable() {
        HorsesGame g = game(2, true);
        assertTrue(g.movable(5).isEmpty());
        assertEquals(1, g.movable(6).size()); // the two horses inside are the same choice
        g.move(0, 0);
        assertNull(g.path(0, 1, 6)); // the way out is taken
        g.rules.oneToo = true;
        g.pos[0][0] = 3;
        assertArrayEquals(new int[] {0}, g.path(0, 1, 1));
    }

    @Test
    public void theFootOfTheLadderNeedsTheExactNumber() {
        HorsesGame g = game(2, true);
        g.pos[0][0] = 52;
        assertArrayEquals(new int[] {53, 54, 55}, g.path(0, 0, 3));
        assertArrayEquals(new int[] {53, 54, 55, 54}, g.path(0, 0, 4));
        g.pos[0][0] = 55;
        assertNull(g.path(0, 0, 2));
        assertArrayEquals(new int[] {56}, g.path(0, 0, 1));
        g.pos[0][0] = 60;
        assertArrayEquals(new int[] {61}, g.path(0, 0, 6));
        g.pos[0][0] = 61;
        assertArrayEquals(new int[] {62}, g.path(0, 0, 6));
        HorsesGame free = game(2, false);
        free.pos[0][0] = 60;
        assertArrayEquals(new int[] {61, 62, 61}, free.path(0, 0, 3));
    }

    @Test
    public void rivalsGoHomeAndOnesOwnHorseStops() {
        HorsesGame g = game(2, true);
        g.pos[0][0] = 26;
        g.pos[1][0] = 0; // square 28, facing
        assertArrayEquals(new int[] {1, 0}, g.move(0, 28));
        assertEquals(HorsesGame.STABLE, g.pos[1][0]);
        g.pos[0][1] = 25;
        assertArrayEquals(new int[] {26, 27}, g.path(0, 1, 3));
        g.pos[0][1] = 27;
        assertNull(g.path(0, 1, 1));
    }

    @Test
    public void everyGameEnds() {
        for (int seed = 0; seed < 60; seed++) {
            HorsesGame g = game(2 + seed % 3, seed % 2 == 0);
            Random r = new Random(seed);
            int turns = 0;
            while (true) {
                int die = 1 + r.nextInt(6), horse = g.choose(die);
                if (horse >= 0) {
                    int[] way = g.path(g.turn, horse, die);
                    g.move(horse, way[way.length - 1]);
                }
                if (g.won(g.turn)) break;
                if (die != 6) g.next();
                assertTrue(++turns < 5000);
            }
            int[] v = g.values();
            for (int p = 0; p < v.length; p++) assertTrue(p == g.turn || v[p] < v[g.turn]);
        }
    }
}
