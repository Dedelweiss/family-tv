package com.ivantrj.glasslauncher;

import org.junit.Test;

import java.io.File;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** The surprises of Bataille, Petits chevaux and Bataille navale. */
public class PowerTest {

    @Test
    public void eachHasItsPictureAndItsSound() {
        for (Power p : Power.values()) {
            assertTrue(p.title, new File("src/main/assets/pieces/" + p.piece() + ".webp").isFile());
            assertTrue(p.title, new File("src/main/assets/sounds/" + p.sound + ".m4a").isFile());
        }
    }

    // ---------------------------------------------------------------- Bataille

    private static WarGame turned(Power power, Random random) {
        WarGame g = new WarGame(random);
        g.hidden.put(g.packs.get(0).peek(), power);
        g.lay();
        return g;
    }

    @Test
    public void theCardsOfBataille() {
        for (int seed = 0; seed < 40; seed++) {
            Random r = new Random(seed);
            WarGame g = turned(Power.BOLT, r);
            g.spark();
            assertEquals(0, g.result());
            g = turned(Power.SHEEP, r);
            g.spark();
            assertEquals(1, g.result());
            g = turned(Power.POTION, r);
            int force = g.force[0];
            g.spark();
            assertEquals(force + 5, g.force[0]);
            g = turned(Power.MAGNET, r);
            g.spark();
            assertEquals(28, g.packs.get(0).size());
            g = turned(Power.BOMB, r);
            g.spark();
            assertEquals(28, g.packs.get(1).size());
            g = turned(Power.SHIELD, r);
            g.spark();
            if (g.result() != 1) continue;
            assertEquals(0, g.saved(1));
            g.take(1);
            assertEquals(26, g.packs.get(0).size());
        }
    }

    @Test
    public void noCardIsEverLost() {
        for (int seed = 0; seed < 60; seed++) {
            WarGame g = new WarGame(new Random(seed)).withPowers();
            for (int flips = 0; g.winner() == WarGame.TIED && flips < 3000; flips++) {
                int w = g.flip();
                if (w != WarGame.TIED) g.take(w);
                List<Integer> all = new ArrayList<>(g.laid.get(0));
                all.addAll(g.laid.get(1));
                all.addAll(g.packs.get(0));
                all.addAll(g.packs.get(1));
                assertEquals(52, new HashSet<>(all).size());
                assertEquals(52, all.size());
                assertEquals(9, g.hidden.size());
            }
        }
    }

    // ---------------------------------------------------------------- Petits chevaux

    @Test
    public void theSquaresLeaveTheGateAndTheLadderAlone() {
        for (int seed = 0; seed < 200; seed++) {
            HorsesGame g = new HorsesGame(4, new HorsesGame.Rules()).scatter(new Random(seed));
            assertEquals(8, g.special.size());
            for (int s : g.special.keySet()) assertTrue(s % HorsesGame.QUARTER != 0 && s % HorsesGame.QUARTER != HorsesGame.QUARTER - 1);
        }
    }

    @Test
    public void carriedForwardAndBack() {
        HorsesGame g = new HorsesGame(2, new HorsesGame.Rules());
        g.pos[0][0] = 10;
        assertArrayEquals(new int[] {11, 12, 13, 14}, g.carried(0, 0, Power.CARROT));
        assertArrayEquals(new int[] {9, 8, 7, 6}, g.carried(0, 0, Power.MUD));
        assertArrayEquals(new int[] {18}, g.carried(0, 0, Power.SPRING));
        g.pos[0][1] = 14; // one's own horse: just behind it
        assertArrayEquals(new int[] {11, 12, 13}, g.carried(0, 0, Power.CARROT));
        g.pos[0][0] = 53;
        assertArrayEquals(new int[] {HorsesGame.FOOT}, g.carried(0, 0, Power.SPRING)); // never beyond the ladder
        g.pos[0][0] = 2;
        assertArrayEquals(new int[] {1, 0}, g.carried(0, 0, Power.MUD));
    }

    @Test
    public void lightningAndWhirlwind() {
        HorsesGame g = new HorsesGame(2, new HorsesGame.Rules());
        g.special.put(10, Power.BOLT);
        g.pos[0][0] = 10;
        assertEquals(Power.CLOVER, g.surprise(0, 10)); // nobody to frighten
        g.pos[1][0] = 30;
        g.pos[1][1] = 5;
        assertEquals(Power.BOLT, g.surprise(0, 10));
        assertArrayEquals(new int[] {1, 0, 30}, g.frighten(0));
        assertEquals(24, g.pos[1][0]);
        for (int seed = 0; seed < 20; seed++) {
            int here = g.square(0, g.pos[0][0]);
            int[] o = g.exchange(0, 0, new Random(seed));
            assertEquals(here, g.square(1, g.pos[1][o[1]]));
            assertEquals(g.square(1, o[2]), g.square(0, g.pos[0][0]));
        }
    }

    // ---------------------------------------------------------------- Bataille navale

    @Test
    public void theCratesAreInTheWater() {
        for (int seed = 0; seed < 100; seed++) {
            SeaGame.Fleet f = new SeaGame.Fleet(new Random(seed));
            f.drop(new Random(seed));
            assertEquals(4, f.crates.size());
            for (int cell : f.crates.keySet()) assertEquals(-1, f.ship(cell));
        }
    }

    @Test
    public void whatTheCratesDo() {
        Random r = new Random(3);
        SeaGame g = new SeaGame(false, 0, r);
        int water = 0;
        while (g.fleets[1].ship(water) >= 0) water++;
        g.fleets[1].crates.put(water, Power.CLOVER);
        assertEquals(SeaGame.MISS, g.fire(water));
        assertEquals(Power.CLOVER, g.found);
        assertEquals(1, g.turn);
        g.open(0, water, g.found, r);
        assertEquals(0, g.turn);
        int seen = g.open(0, water, Power.RADAR, r).get(0);
        assertEquals('!', g.fleets[1].seen(seen));
        assertEquals(seen, new SeaBot(0, r).choose(g.fleets[1]));
        int back = g.open(0, water, Power.TWISTER, r).get(0);
        assertTrue(g.fleets[0].shot[back]);
        assertFalse(g.open(0, 55, Power.BOMB, r).isEmpty());
        assertTrue(g.open(0, 0, Power.BOMB, r).size() <= 2); // a corner
        g.fire(seen);
        assertNull(g.found);
        assertNotNull(g.fleets[1].crates);
    }

    @Test
    public void aFleetCanSinkByACrate() {
        Random r = new Random(5);
        SeaGame g = new SeaGame(false, 0, r);
        for (int i = 0; i < SeaGame.CELLS; i++) g.fleets[1].shot[i] = true;
        int last = g.fleets[1].at[0];
        g.fleets[1].shot[last] = false;
        g.open(0, last % 10 == 0 ? last + 1 : last - 1, Power.BOMB, r);
        assertEquals(0, g.winner);
    }
}
