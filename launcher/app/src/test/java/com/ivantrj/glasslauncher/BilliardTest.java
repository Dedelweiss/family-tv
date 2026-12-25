package com.ivantrj.glasslauncher;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.Random;

public class BilliardTest {

    /** Only the cue ball and those given: ball, x, y. */
    private static BilliardGame lone(double cx, double cy, double... balls) {
        BilliardGame g = new BilliardGame(new Random(1), 0);
        Arrays.fill(g.table.in, false);
        g.table.in[0] = true;
        g.table.x[0] = cx;
        g.table.y[0] = cy;
        for (int i = 0; i < balls.length; i += 3) {
            int b = (int) balls[i];
            g.table.in[b] = true;
            g.table.x[b] = balls[i + 1];
            g.table.y[b] = balls[i + 2];
        }
        g.breaking = false;
        return g;
    }

    private static double run(BilliardGame g, double angle, int force, double spin) {
        g.shoot(angle, force, spin);
        double time = 0, dt;
        while ((dt = g.table.step()) > 0) time += dt;
        g.settle();
        return time;
    }

    @Test
    public void spinDecidesWhereTheCueBallGoes() {
        double[] end = new double[3];
        for (int i = 0; i < 3; i++) {
            BilliardGame g = lone(60, 50, 1, 80, 50);
            g.table.shoot(0, 160, i - 1);
            for (int k = 0; k < 250; k++) g.table.step();
            end[i] = g.table.x[0];
        }
        assertTrue(end[0] < 70);
        assertTrue(end[1] > end[0] + 5);
        assertTrue(end[2] > end[1] + 5);
    }

    @Test
    public void aStraightBallDropsAndGivesItsGroup() {
        BilliardGame g = lone(60, 60, 3, 30, 30, 12, 150, 80);
        run(g, Math.atan2(-1, -1), 6, -1);
        assertFalse(g.table.in[3]);
        assertEquals(BilliardGame.SOLIDS, g.group[0]);
        assertEquals(BilliardGame.STRIPES, g.group[1]);
        assertEquals(0, g.turn);
        assertTrue(g.onBlack(0));
    }

    @Test
    public void foulsGiveTheCueBallAway() {
        BilliardGame g = lone(60, 50, 3, 30, 30);
        run(g, Math.PI / 2, 2, 0);
        assertEquals(BilliardGame.NOTHING, g.foul);
        assertTrue(g.inHand && g.turn == 1);
        g = lone(60, 50, 9, 90, 50, 3, 30, 30);
        g.group[0] = BilliardGame.SOLIDS;
        g.group[1] = BilliardGame.STRIPES;
        run(g, 0, 3, 0);
        assertEquals(BilliardGame.WRONG, g.foul);
        g = lone(30, 30);
        run(g, Math.atan2(-1, -1), 5, 0);
        assertEquals(BilliardGame.SCRATCH, g.foul);
        assertTrue(g.table.in[0]);
    }

    @Test
    public void theBlackWinsLastAndLosesEarly() {
        for (int left = 0; left < 2; left++) {
            BilliardGame g = left == 0 ? lone(60, 60, 8, 30, 30, 12, 150, 80) : lone(60, 60, 8, 30, 30, 2, 150, 80);
            g.group[0] = BilliardGame.SOLIDS;
            g.group[1] = BilliardGame.STRIPES;
            run(g, Math.atan2(-1, -1), 6, -1);
            assertEquals(left, g.winner);
        }
    }

    @Test
    public void ballsNeverLeaveNorStickNorOverlap() {
        Random r = new Random(5);
        BilliardGame g = new BilliardGame(r, 0);
        for (int n = 0; n < 1500; n++) {
            if (g.winner >= 0) g = new BilliardGame(r, 0);
            double time = run(g, r.nextDouble() * 7, 1 + r.nextInt(10), r.nextInt(3) - 1);
            assertTrue("took " + time, time < 25);
            BilliardTable t = g.table;
            for (int i = 0; i < 16; i++) {
                if (!t.in[i]) continue;
                assertTrue(t.x[i] > -5 && t.x[i] < 205 && t.y[i] > -5 && t.y[i] < 105);
                for (int j = 0; j < i; j++) assertTrue(!t.in[j] || Math.hypot(t.x[i] - t.x[j], t.y[i] - t.y[j]) > 2 * BilliardTable.R - .1);
            }
        }
    }

    @Test
    public void aBetterLevelWins() {
        int[] won = new int[2];
        int shots = 0;
        Random r = new Random(9);
        for (int n = 0; n < 16; n++) {
            BilliardGame g = new BilliardGame(r, n % 2);
            BilliardBot[] bots = {new BilliardBot(0, r, 40), new BilliardBot(3, r, 40)};
            for (int k = 0; g.winner < 0; k++, shots++) {
                assertTrue("endless", k < 400);
                BilliardBot.Shot s = bots[g.turn].choose(g);
                if (g.inHand) {
                    g.table.x[0] = s.x;
                    g.table.y[0] = s.y;
                }
                run(g, s.angle, s.force, s.spin);
            }
            won[g.winner]++;
        }
        System.out.println("billiard " + Arrays.toString(won) + ", " + shots / 16 + " shots a game");
        assertTrue(won[1] >= 13);
    }
}
