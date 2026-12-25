package com.ivantrj.glasslauncher;

import org.junit.Test;

import java.util.Random;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class GooseGameTest {

    @Test
    public void theEndMustBeReachedExactly() {
        GooseGame g = new GooseGame(2, true);
        g.pos[0] = 38;
        assertArrayEquals(new int[] {39, 40, 39, 38}, g.path(4));
        g.walk(2);
        assertTrue(g.over());
    }

    @Test
    public void nobodyWalksBackBeforeTheStart() {
        GooseGame g = new GooseGame(2, true);
        g.pos[0] = 3;
        g.walk(-5);
        assertEquals(GooseGame.START, g.here());
    }

    @Test
    public void aMissedTurnIsMissedOnce() {
        GooseGame g = new GooseGame(2, true);
        g.skips[1] = true;
        g.next();
        assertEquals(0, g.turn);
        g.next();
        assertEquals(1, g.turn);
    }

    @Test
    public void everyGameEnds() {
        for (int seed = 0; seed < 200; seed++) {
            GooseGame g = new GooseGame(2, true);
            Random r = new Random(seed);
            int turns = 0;
            while (!g.over()) {
                assertTrue(turns++ < 2000);
                int die = 1 + r.nextInt(6);
                g.walk(die);
                for (int i = 0; i < 9 && GooseGame.kind(g.here()) == GooseGame.Kind.GOOSE; i++) g.walk(die);
                if (g.here() == GooseGame.PLANE) g.jump(GooseGame.PLANE_TO);
                if (g.here() == GooseGame.SLEEP) g.skips[g.turn] = true;
                if (!g.over()) g.next();
            }
        }
    }

    @Test
    public void theEndCanAlsoBeReachedWithStepsToSpare() {
        GooseGame g = new GooseGame(2, false);
        g.pos[0] = 38;
        assertArrayEquals(new int[] {39, 40}, g.path(5));
    }
}
