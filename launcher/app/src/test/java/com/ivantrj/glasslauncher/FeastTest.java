package com.ivantrj.glasslauncher;

import org.junit.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class FeastTest {

    private static Feast at(int year, int month, int day) { return Feast.at(LocalDate.of(year, month, day)); }

    private static String words(int year, int month, int day) { return Feast.words(LocalDate.of(year, month, day)); }

    @Test
    public void eachComesAndGoesWithTheCalendar() {
        assertNull(at(2026, 11, 30));
        assertEquals(Feast.CHRISTMAS, at(2026, 12, 1));
        assertEquals(Feast.CHRISTMAS, at(2027, 1, 1));
        assertNull(at(2027, 1, 2));
        assertNull(at(2027, 2, 7));
        assertEquals(Feast.VALENTINE, at(2027, 2, 8));
        assertNull(at(2027, 2, 15));
        assertEquals(Feast.JULY, at(2027, 7, 14));
        assertNull(at(2027, 7, 15));
        assertNull(at(2027, 10, 14));
        assertEquals(Feast.HALLOWEEN, at(2027, 10, 15));
        assertNull(at(2027, 11, 1));
    }

    @Test
    public void easterMovesEveryYear() {
        assertEquals(LocalDate.of(2026, 4, 5), Feast.easter(2026));
        assertEquals(LocalDate.of(2027, 3, 28), Feast.easter(2027));
        assertEquals(LocalDate.of(2028, 4, 16), Feast.easter(2028));
        assertEquals(LocalDate.of(2038, 4, 25), Feast.easter(2038)); // the latest it can be
        assertEquals(Feast.EASTER, at(2027, 3, 21));
        assertEquals(Feast.EASTER, at(2027, 3, 29));
        assertNull(at(2027, 3, 30));
    }

    @Test
    public void theDateSaysWhatIsNear() {
        assertEquals(", Halloween dans 3 jours", words(2027, 10, 28));
        assertEquals(", Halloween demain", words(2027, 10, 30));
        assertEquals(", joyeux Halloween", words(2027, 10, 31));
        assertEquals("", words(2027, 11, 1));
        assertEquals(", Noël dans 40 jours", words(2027, 11, 15));
        assertEquals(", joyeux Noël", words(2027, 12, 25));
        assertEquals(", Nouvel An dans 6 jours", words(2026, 12, 26));
        assertEquals(", Nouvel An demain", words(2028, 12, 31)); // a leap year
        assertEquals(", bonne année", words(2027, 1, 1));
        assertEquals(", joyeuses Pâques", words(2027, 3, 28));
    }

    @Test
    public void whatIsPutAwayComesBackTheNextYear() {
        assertEquals(2026, Feast.year(LocalDate.of(2026, 12, 26)));
        assertEquals(2026, Feast.year(LocalDate.of(2027, 1, 1))); // still the same winter
        assertEquals(2027, Feast.year(LocalDate.of(2027, 10, 31)));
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
