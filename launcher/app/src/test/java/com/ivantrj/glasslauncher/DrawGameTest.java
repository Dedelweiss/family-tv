package com.ivantrj.glasslauncher;

import org.junit.Test;

import java.util.Arrays;
import java.util.Random;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class DrawGameTest {

    private final DrawGame g = new DrawGame(3, 2, Arrays.asList("a", "b", "c", "d"), new Random(1));

    @Test
    public void spellingIsForgiving() {
        assertEquals(DrawGame.plain("crepe"), DrawGame.plain("Les Crêpes"));
        assertEquals(DrawGame.plain("arc en ciel"), DrawGame.plain("l'arc-en-ciel"));
        assertEquals(DrawGame.plain("tour eiffel"), DrawGame.plain("La Tour Eiffel"));
        g.word = "écureuil";
        assertEquals(DrawGame.Guess.CLOSE, g.guess(1, "ecureil"));
        assertEquals(DrawGame.Guess.WRONG, g.guess(1, "chat"));
        assertEquals(DrawGame.Guess.RIGHT, g.guess(1, "un Ecureuil"));
    }

    @Test
    public void theFirstToFindScoresMostAndTheDrawerCannotGuess() {
        g.word = "phare";
        assertEquals(DrawGame.Guess.WRONG, g.guess(0, "phare"));
        g.guess(2, "phare");
        g.guess(2, "phare");
        assertFalse(g.allFound());
        g.guess(1, "phare");
        assertTrue(g.allFound());
        assertEquals("[2, 2, 3]", Arrays.toString(g.scores));
        g.next();
        assertEquals(1, g.drawer());
        for (int i = 0; i < 5; i++) g.next();
        assertTrue(g.over());
        assertEquals(1, g.winners().size());
    }
}
