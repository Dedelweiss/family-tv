package com.ivantrj.glasslauncher;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class WayTest {

    private static SetupScreen.Option option(String name, int usual, String... values) {
        SetupScreen.Option o = new SetupScreen.Option(name, name, usual, values);
        o.usual = usual;
        return o;
    }

    @Test
    public void theSummarySaysOnlyWhatCounts() {
        SetupScreen.Option ground = option("g", 0, "La France", "Le voyage").brief("la France", "le voyage"), level = option("l", 1, "Connus", "Perdus").brief("lieux connus", "lieux perdus").when(() -> ground.index == 0);
        SetupScreen.Option teams = option("t", 0, "Sans", "Avec").brief("", "en équipes");
        Way way = new Way("Photos", "", null, () -> {}, ground, level, teams);
        assertEquals("La France, lieux perdus", way.summary());
        ground.index = 1;
        teams.index = 1;
        assertEquals("Le voyage, en équipes", way.summary());
        assertEquals(2, way.useful().length);
    }

    @Test
    public void aWayGoesBackToItsOwnSettings() {
        SetupScreen.Option horses = option("h", 1, "1", "2", "4");
        Way way = new Way("Classique", "", null, () -> {}, horses);
        assertFalse(way.changed());
        horses.index = 2;
        assertTrue(way.changed());
        way.reset();
        assertEquals("2", way.summary());
    }
}
