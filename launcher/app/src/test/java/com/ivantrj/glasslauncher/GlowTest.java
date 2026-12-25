package com.ivantrj.glasslauncher;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class GlowTest {

    /** Nothing that could be felt as a flash: slow up, slower down, and at most one every three seconds. */
    @Test
    public void itSwellsAndNeverFlashes() {
        float before = 0, top = 0;
        for (int t = 0; t < 3000; t += 16) {
            float s = Glow.strength(t);
            assertTrue(s >= 0 && s <= 1 && Math.abs(s - before) < .11f);
            top = Math.max(top, before = s);
        }
        assertEquals(1, top, .001);
        assertEquals(0, Glow.strength(Glow.APART), 0);
    }
}
