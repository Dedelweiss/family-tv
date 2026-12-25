package com.ivantrj.glasslauncher;

import org.junit.Test;

import java.util.Arrays;
import java.util.Random;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class MemoryGameTest {

    private static int twin(MemoryGame g, int card) {
        for (int i = 0; i < g.cards.length; i++) if (i != card && g.cards[i] == g.cards[card]) return i;
        throw new AssertionError();
    }

    private static int other(MemoryGame g, int card) {
        for (int i = 0; i < g.cards.length; i++) if (g.cards[i] != g.cards[card] && !g.faceUp(i)) return i;
        throw new AssertionError();
    }

    @Test
    public void aPairScoresAndTheSamePlayerGoesOn() {
        MemoryGame g = new MemoryGame(6, 2, new Random(1));
        assertTrue(g.flip(0));
        assertFalse(g.flip(0)); // the same card twice is not a pair
        assertTrue(g.flip(twin(g, 0)));
        assertEquals(1, g.scores[0]);
        assertEquals(0, g.turn);
    }

    @Test
    public void aMissStaysVisibleThenPassesTheTurn() {
        MemoryGame g = new MemoryGame(6, 2, new Random(1));
        g.flip(0);
        int miss = other(g, 0);
        g.flip(miss);
        assertTrue(g.waiting() && g.faceUp(miss));
        assertFalse(g.flip(twin(g, 0)));
        g.hide();
        assertFalse(g.faceUp(0));
        assertEquals(1, g.turn);
    }

    @Test
    public void endsWithATieWhenScoresAreEqual() {
        MemoryGame g = new MemoryGame(2, 2, new Random(3));
        int a = 0, b = twin(g, 0);
        g.flip(a);
        g.flip(other(g, a));
        g.hide(); // player 2
        g.flip(a);
        g.flip(b);
        int c = other(g, a);
        g.turn = 0;
        g.flip(c);
        g.flip(twin(g, c));
        assertTrue(g.over());
        assertEquals(Arrays.asList(0, 1), g.winners());
    }
}
