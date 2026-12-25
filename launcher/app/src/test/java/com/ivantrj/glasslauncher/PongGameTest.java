package com.ivantrj.glasslauncher;

import org.junit.Test;

import java.util.Random;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class PongGameTest {

    private static final PongGame.Events NOBODY = new PongGame.Events() {
        @Override public void hit(int side, PongGame.Ball ball) {}
        @Override public void missed(int side, PongGame.Ball ball) {}
        @Override public void bonus(PongBonus.Kind kind, int player) {}
    };

    private static PongGame game(int players, int seed, boolean bonuses) {
        PongGame.Rules r = new PongGame.Rules();
        r.bonuses = bonuses;
        return new PongGame(players, r, new Random(seed), NOBODY);
    }

    private static void wait(PongGame g) { while (g.wait > 0) g.step(16); }

    /** Every paddle follows the ball: nobody loses, the ball stays on the table. */
    @Test
    public void aPaddleInFrontOfTheBallSendsItBack() {
        for (int players = 2; players <= 4; players++) {
            PongGame g = game(players, players, false);
            for (int i = 0; i < 20_000; i++) {
                PongGame.Ball b = g.balls.get(0);
                for (int p = 0; p < players; p++) {
                    float room = PongGame.upright(p) ? PongGame.H : PongGame.W, half = g.half(p), at = PongGame.upright(p) ? b.y : b.x;
                    g.paddle[p] = g.wanted[p] = Math.max(0, Math.min(1, (at - half) / (room - 2 * half)));
                }
                g.step(16);
                b = g.balls.get(0);
                assertTrue(b.x > -40 && b.x < PongGame.W + 40 && b.y > -40 && b.y < PongGame.H + 40);
            }
            for (int l : g.lives) assertEquals(g.rules.lives, l);
            assertTrue(g.hits > 50);
        }
    }

    @Test
    public void aGameWithMovingPaddlesHasOneWinner() {
        for (int seed = 0; seed < 60; seed++) {
            PongGame g = game(2 + seed % 3, seed, seed % 2 == 0);
            Random r = new Random(seed);
            for (int i = 0; i < 400_000 && !g.over(); i++) {
                if (i % 60 == 0) for (int p = 0; p < g.wanted.length; p++) g.wanted[p] = r.nextFloat();
                g.step(16 + r.nextInt(34));
                assertTrue(g.balls.size() <= PongBonus.MAX_BALLS);
            }
            assertTrue(g.over());
            assertTrue(g.lives[g.winner()] > 0);
            assertEquals(g.lives.length, g.places[g.winner()]);
        }
    }

    @Test
    public void theSecondBallOnlyCostsALifeWhenItIsMissed() {
        PongGame g = game(2, 1, true);
        wait(g);
        PongGame.Ball b = g.balls.get(0);
        b.last = 0;
        g.bonus.give(PongBonus.Kind.TWO, b);
        assertEquals(2, g.balls.size());
        assertEquals(Math.hypot(b.vx, b.vy), Math.hypot(g.balls.get(1).vx, g.balls.get(1).vy), .001);
        g.balls.get(1).x = -100;
        g.balls.get(1).vx = -.5f;
        g.balls.get(1).y = 20;
        g.step(16);
        assertEquals(1, g.balls.size());
        assertEquals(4, g.lives[0]);
        assertTrue(g.wait <= 0); // the other ball goes on
    }

    @Test
    public void theShieldSavesOneBall() {
        PongGame g = game(2, 1, true);
        wait(g);
        PongGame.Ball b = g.balls.get(0);
        b.last = 1;
        g.bonus.give(PongBonus.Kind.SHIELD, b);
        g.wanted[1] = g.paddle[1] = 1;
        b.x = PongGame.W - 60;
        b.y = 40;
        b.vx = .6f;
        b.vy = 0;
        for (int i = 0; i < 12; i++) g.step(16);
        assertFalse(g.shield[1]);
        assertEquals(5, g.lives[1]);
        assertTrue(b.vx < 0);
    }

    @Test
    public void paddlesGrowAndShrinkForAWhile() {
        PongGame g = game(3, 1, true);
        wait(g);
        PongGame.Ball b = g.balls.get(0);
        b.vx = b.vy = 0;
        b.last = 2;
        g.bonus.give(PongBonus.Kind.BIG, b);
        g.bonus.give(PongBonus.Kind.SMALL, b);
        for (int i = 0; i < 100; i++) g.step(16);
        assertEquals(1.65f, g.size[2], .02f);
        assertEquals(.6f, g.size[0], .02f);
        for (int i = 0; i < 700; i++) g.step(16);
        assertEquals(1, g.size[2], .02f);
        assertEquals(1, g.size[0], .02f);
    }
}
