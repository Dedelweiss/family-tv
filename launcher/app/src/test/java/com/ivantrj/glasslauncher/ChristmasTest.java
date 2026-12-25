package com.ivantrj.glasslauncher;

import org.junit.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ChristmasTest {

    @Test
    public void itComesAndGoesWithTheCalendar() {
        assertFalse(Christmas.season(LocalDate.of(2026, 11, 30)));
        assertTrue(Christmas.season(LocalDate.of(2026, 12, 1)));
        assertTrue(Christmas.season(LocalDate.of(2027, 1, 1)));
        assertFalse(Christmas.season(LocalDate.of(2027, 1, 2)));
        assertEquals(2026, Christmas.winter(LocalDate.of(2027, 1, 1))); // put away for this winter, back for the next
    }

    @Test
    public void snowLiesOnEveryLedge() {
        // a table: a top 40 wide, one leg, and a shelf under it
        List<SnowCap.Ledge> found = SnowCap.ledges((x, y) -> x >= 5 && x < 45 && y >= 10 && y < 14 || x >= 5 && x < 25 && y >= 30 && y < 40, 60, 50);
        assertEquals(2, found.size());
        for (SnowCap.Ledge l : found) assertEquals(l.last() == 10 ? 40 : 20, l.ys.size());
        assertEquals(0, SnowCap.ledges((x, y) -> y > 200 - x * 10, 30, 300).size()); // too steep
    }
}
