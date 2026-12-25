package com.ivantrj.glasslauncher;

import org.junit.Test;

import java.util.Random;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class MahjongTest {

    @Test
    public void everyFaceComesByPairs() {
        for (int shape = 0; shape < 10; shape++) {
            boolean turtle = shape < 5;
            for (int faces : new int[] {36, 18, 7}) {
                MahjongGame g = new MahjongGame(turtle, shape % 5, faces, new Random(faces));
                java.util.Set<String> places = new java.util.HashSet<>();
                for (MahjongGame.Tile t : g.tiles) {
                    assertTrue(places.add(t.x + " " + t.y + " " + t.z));
                    assertTrue(t.x >= 0 && t.y >= 0 && t.x <= 2 * g.columns - 2 && t.y <= 2 * g.rows - 2);
                    for (MahjongGame.Tile o : g.tiles) assertTrue(o == t || o.z != t.z || Math.abs(o.x - t.x) > 1 || Math.abs(o.y - t.y) > 1);
                    boolean held = t.z == 0;
                    for (MahjongGame.Tile o : g.tiles) held |= o.z == t.z - 1 && Math.abs(o.x - t.x) < 2 && Math.abs(o.y - t.y) < 2;
                    assertTrue("floats in shape " + shape, held);
                }
                assertEquals(turtle ? 144 : 72, g.tiles.size());
                int[] n = new int[faces];
                for (MahjongGame.Tile t : g.tiles) n[t.face]++;
                for (int k : n) assertEquals(0, k % 2);
                assertNotNull(g.hint());
            }
        }
    }

    /** Playing carelessly gets stuck; shuffling what is left always lets it end, save for tiles piled on each other. */
    @Test
    public void aStuckGameGoesOnAfterAShuffle() {
        int won = 0;
        for (int seed = 0; seed < 40; seed++) {
            MahjongGame g = new MahjongGame(seed % 2 == 0, seed / 2 % 5, 36, new Random(seed));
            while (g.left() > 0) {
                MahjongGame.Tile[] h = g.hint();
                if (h == null) {
                    if (!g.shuffle()) break;
                    h = g.hint();
                }
                assertTrue(g.take(h[0], h[1]));
            }
            if (g.left() == 0) won++;
        }
        assertTrue("" + won, won > 30);
    }

    @Test
    public void onlyFreeTilesGoAndTheyComeBack() {
        MahjongGame g = new MahjongGame(true, 0, 36, new Random(2));
        MahjongGame.Tile covered = null;
        for (MahjongGame.Tile t : g.tiles) if (t.z == 3) covered = t;
        assertFalse(g.free(covered));
        MahjongGame.Tile[] h = g.hint();
        assertFalse(g.take(h[0], h[0]));
        assertTrue(g.take(h[0], h[1]));
        assertEquals(142, g.left());
        assertTrue(g.takeBack());
        assertEquals(144, g.left());
        assertFalse(g.takeBack());
    }
}
