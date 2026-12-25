package com.ivantrj.glasslauncher;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class PlacesTest {

    @Test
    public void aSavedCityIsReadOnlyWhenItCanBeShown() {
        assertTrue(Cities.valid("Hanoï|21.028|105.854|Asia/Bangkok"));
        for (String bad : new String[] {"", "Hanoï", "|8|98", "Hanoï|x|98", "Hanoï|95|98", "Hanoï|8|98|Moon/Base"}) assertFalse(bad, Cities.valid(bad));
    }

    @Test
    public void theLargeClockGoesFromCityToCity() {
        java.util.List<String> rows = java.util.Arrays.asList("Paris|48.85|2.35|" + java.time.ZoneId.systemDefault(), "Tokyo|35.7|139.7|Asia/Tokyo", "Hanoï|21.0|105.8|Asia/Bangkok");
        assertEquals("Hanoï", Cities.name(Cities.nextFar(rows).get(1)));
        assertEquals(rows, Cities.nextFar(Cities.nextFar(rows)));
    }

    /** Left on the first city, Right on the last one: there is nothing there, and nothing breaks. */
    @Test
    public void nothingStandsBeforeTheFirstCityOrAfterTheLast() {
        Places p = new Places(WeatherData.parse(new String[] {"Paris|48.85|2.35", "Marseille|43.30|5.38"}));
        assertNull(p.at(-1));
        assertNotNull(p.at(1));
        assertNotNull(p.at(2));
        assertNull(p.at(3));
    }
}
