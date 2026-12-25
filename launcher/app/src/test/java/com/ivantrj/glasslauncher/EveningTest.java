package com.ivantrj.glasslauncher;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Random;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class EveningTest {

    private static Evening evening(int players, int games, boolean doubles) {
        return new Evening(Party.of(Collections.nCopies(players, null)), games, doubles, new Random(1));
    }

    private static boolean fits(int players, String game) { return Evening.fitting(players).contains(Arrays.asList(Evening.GAMES).indexOf(game)); }

    @Test
    public void onlyGamesThatFitTheTable() {
        for (int n = 2; n <= 6; n++) {
            assertTrue(Evening.fitting(n).size() >= 4);
            assertEquals(n <= 4, fits(n, "Pong"));
            assertEquals(n >= 3, fits(n, "Président"));
            assertEquals(n >= 3, fits(n, "Dessin")); // with two, both always get the same points
            assertEquals(n == 2, fits(n, "Bataille"));
            assertEquals(4, new HashSet<>(evening(n, 4, true).games).size());
        }
        for (String g : Evening.GAMES) assertTrue(g, Arrays.asList(Results.TITLES).contains(g));
        assertFalse(Arrays.asList(Evening.GAMES).contains("Loups-garous"));
        assertEquals(Evening.GAMES.length, Evening.ART.length);
    }

    @Test
    public void placesGivePointsAndTheLastGameCountsDouble() {
        assertArrayEquals(new int[] {3, 5, 2}, Evening.points(new int[] {20, 90, 10}, false));
        assertArrayEquals(new int[] {5, 5, 2}, Evening.points(new int[] {90, 90, 10}, false)); // equal: both first, nobody second
        Evening e = evening(3, 3, true);
        assertFalse(e.settle()); // nothing has ended
        for (int i = 0; i < 3; i++) {
            assertFalse(e.over());
            e.heard(new int[] {1, 2, 3});
            assertTrue(e.settle());
            assertFalse(e.settle()); // once only
        }
        assertTrue(e.over());
        assertArrayEquals(new int[] {8, 12, 20}, e.total);
        e.heard(new int[] {9, 0, 0});
        assertFalse(e.settle());
    }

    @Test
    public void aGameCanBeChangedOrLeftOut() {
        Evening e = evening(4, 3, false);
        int was = e.games.get(1), other = e.spare().get(0);
        e.change(1, other);
        assertEquals(other, (int) e.games.get(1));
        assertTrue(e.spare().contains(was));
        e.change(2, other); // twice the same: no
        assertEquals(3, new HashSet<>(e.games).size());
        e.heard(new int[] {4, 3, 2, 1});
        e.settle();
        int first = e.games.get(0);
        e.change(0, e.spare().get(0)); // already played
        assertEquals(first, (int) e.games.get(0));
        e.skip();
        assertEquals(2, e.games.size());
    }
}
