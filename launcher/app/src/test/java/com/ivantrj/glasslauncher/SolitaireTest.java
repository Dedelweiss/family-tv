package com.ivantrj.glasslauncher;

import org.junit.Test;

import java.util.Random;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class SolitaireTest {

    private static int cards(Solitaire s) {
        int n = s.stock.size() + s.waste.size() + s.homeCount();
        for (int i = 0; i < 7; i++) {
            n += s.columns.get(i).size();
            assertTrue(s.columns.get(i).isEmpty() ? s.hidden[i] == 0 : s.hidden[i] < s.columns.get(i).size()); // the front card is face up
        }
        return n;
    }

    @Test
    public void theDealAndTheStock() {
        Solitaire s = new Solitaire(new Random(1), 3);
        assertEquals(24, s.stock.size());
        assertEquals(52, cards(s));
        int first = s.stock.get(23);
        for (int i = 0; i < 9; i++) assertTrue(s.draw()); // eight draws, then turned over
        assertEquals(24, s.stock.size());
        assertEquals(first, (int) s.stock.get(23));
    }

    @Test
    public void onlyAlternatingColoursAndKingsOnEmptyColumns() {
        Solitaire s = new Solitaire(new Random(1), 1);
        for (int i = 0; i < 3; i++) {
            s.columns.get(i).clear();
            s.hidden[i] = 0;
        }
        s.columns.get(0).add(13 + 7);  // eight of hearts
        s.columns.get(1).add(6);       // seven of spades
        s.waste.add(12);               // king of spades
        assertTrue(s.can(1, 1, 0));
        assertFalse(s.can(0, 1, 1));
        assertFalse(s.can(1, 1, 2));
        assertTrue(s.can(Solitaire.WASTE, 1, 2));
        s.move(1, 1, 0);
        assertTrue(s.can(Solitaire.WASTE, 1, 1));
        assertEquals(2, s.taken(0, 2).size());
        assertTrue(s.taken(0, 3).isEmpty());
    }

    @Test
    public void everyDealOfferedCanBeWon() {
        for (int each : new int[] {1, 3}) {
            for (int seed = 0; seed < 25; seed++) {
                SolitaireBot.Deal d = SolitaireBot.winnable(new Random(seed), each, 3000);
                Solitaire s = new Solitaire(d.table);
                assertFalse("no solution " + each + " " + seed, d.solution.isEmpty());
                for (int[] m : d.solution) {
                    if (m[0] != Solitaire.DRAW) assertTrue(s.can(m[0], m[1], m[2]));
                    SolitaireBot.play(s, m);
                    assertEquals(52, cards(s));
                }
                assertTrue(s.won());
            }
        }
    }
}
