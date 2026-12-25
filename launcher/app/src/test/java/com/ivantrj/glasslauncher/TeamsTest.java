package com.ivantrj.glasslauncher;

import org.junit.Test;

import java.util.Arrays;
import java.util.Random;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** Duos and trios, and what they change in each game. */
public class TeamsTest {

    private static final int[] DUOS = {0, 1, 0, 1};
    private static final PongGame.Events NOBODY = new PongGame.Events() {
        @Override public void hit(int side, PongGame.Ball ball) {}
        @Override public void missed(int side, PongGame.Ball ball) {}
        @Override public void bonus(PongBonus.Kind kind, int player) {}
    };

    @Test
    public void makingTheTeams() {
        Teams t = new Teams(6, false, 2);
        assertTrue(t.ready());
        t.recount();
        assertEquals(3, t.count);
        assertTrue(t.ready());
        t.recount();
        assertEquals(2, t.count);
        t.move(0, 1);
        assertEquals(4, t.members(1).size());
        t.move(2, 1);
        assertFalse(t.ready()); // someone is alone
        for (int seed = 0; seed < 50; seed++) {
            t.shuffle(new Random(seed));
            assertEquals(3, t.members(0).size());
        }
    }

    @Test
    public void twoAgainstTwoStaysSo() {
        Teams t = new Teams(4, true, 2);
        assertFalse(t.canCount());
        t.move(0, 1);
        assertEquals(1, t.of[0]);
        assertEquals(2, t.members(0).size());
        assertTrue(t.ready());
    }

    @Test
    public void oneFromEachInTurn() {
        assertArrayEquals(new int[] {0, 2, 1, 3}, Teams.alternated(new int[] {0, 0, 1, 1}));
        assertArrayEquals(new int[] {0, 1, 3, 2, 4}, Teams.alternated(new int[] {0, 1, 0, 2, 0}));
    }

    @Test
    public void pongEndsWithOneTeam() {
        PongGame g = new PongGame(4, new PongGame.Rules(), new Random(1), NOBODY);
        g.team = DUOS;
        g.lives[1] = 0;
        assertFalse(g.over());
        g.lives[3] = 0;
        assertTrue(g.over()); // 0 and 2 are both still there
    }

    @Test
    public void theNearestPawnOfTheTeamCounts() {
        GeoGame g = new GeoGame(4, GeoGame.Ground.WORLD, 5);
        g.team = DUOS;
        g.place(0, 10, 10, true);
        g.place(2, 48, 2, true);
        g.place(1, 40, 2, true);
        g.reveal(GeoSpot.own(new java.io.File("a.jpg"), 48, 2, "x"));
        assertEquals(2, g.best(0));
        assertEquals(1, g.best(3)); // had no time to answer
        assertEquals(5000, g.scores[0]);
        assertEquals(5000, g.scores[2]);
        assertEquals(g.scores[1], g.scores[3]);
    }

    @Test
    public void theFirstToFindScoresForTheTeam() {
        DrawGame g = new DrawGame(4, 1, Arrays.asList("chat", "chien", "loup"), new Random(1));
        g.team = DUOS;
        g.word = "chat";
        assertEquals(DrawGame.Guess.RIGHT, g.guess(1, "chat"));
        assertArrayEquals(new int[] {0, 1, 0, 1}, g.scores);
        assertTrue(g.allFound());
    }

    @Test
    public void partnersOnTheHorseBoard() {
        HorsesGame g = new HorsesGame(4, new HorsesGame.Rules()).pair(new int[] {0, 0, 1, 1});
        assertArrayEquals(new int[] {0, 2, 1, 3}, g.corner);
        g.next();
        assertEquals(2, g.turn); // round the board, not by number
        g.turn = 0;
        g.pos[0][0] = 26;
        g.pos[1][0] = 0; // the partner, on square 28
        assertNull(g.rival(0, 28));
        assertArrayEquals(new int[] {27}, g.path(0, 0, 2)); // stops behind
        Arrays.fill(g.pos[0], HorsesGame.CUP);
        assertFalse(g.won(0));
        g.turn = 3;
        g.next();
        assertEquals(2, g.turn); // the one who has finished is passed over
        Arrays.fill(g.pos[1], HorsesGame.CUP);
        assertTrue(g.won(0));
    }

    @Test
    public void aWholeGameOfHorsesInTeamsEnds() {
        for (int seed = 0; seed < 30; seed++) {
            Random r = new Random(seed);
            HorsesGame.Rules rules = new HorsesGame.Rules();
            rules.surprises = true;
            HorsesGame g = new HorsesGame(4, rules).pair(DUOS).scatter(r);
            int rolls = 0;
            while (!g.won(g.turn) && rolls++ < 20_000) {
                int die = 1 + r.nextInt(6), h = g.choose(die);
                if (h >= 0) {
                    int[] way = g.path(g.turn, h, die);
                    g.move(h, way[way.length - 1]);
                }
                if (!g.won(g.turn) && (die != 6 || g.home(g.turn) == rules.horses)) g.next();
            }
            assertTrue("seed " + seed, g.won(g.turn));
        }
    }

    @Test
    public void aTeamAheadCountsOnce() {
        assertArrayEquals(new int[] {1, 2, 1, 2}, Podium.places(new int[] {9, 5, 9, 5}, DUOS));
        assertArrayEquals(new int[] {1, 3, 1, 3}, Podium.places(new int[] {9, 5, 9, 5}));
    }
}
