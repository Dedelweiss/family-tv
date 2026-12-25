package com.ivantrj.glasslauncher;

import org.junit.Test;

import java.time.ZoneId;
import java.time.ZonedDateTime;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** The sun against published almanac times, and words that stay readable at every hour. */
public class SunTest {

    private static final ZoneId PARIS = ZoneId.of("Europe/Paris"), SEOUL = ZoneId.of("Asia/Seoul");

    private static long at(ZoneId zone, int month, int day, int hour, int minute) {
        return ZonedDateTime.of(2026, month, day, hour, minute, 0, 0, zone).toInstant().toEpochMilli();
    }

    @Test
    public void sunsetsMatchTheAlmanac() {
        double minutes = 3 * 60_000;
        // Paris: 21 December 08:41 to 16:56, 21 June 05:47 to 21:58
        Sun.Day winter = Sun.day(at(PARIS, 12, 21, 12, 0), 48.853, 2.349, PARIS);
        assertEquals(at(PARIS, 12, 21, 8, 41), winter.rise, minutes);
        assertEquals(at(PARIS, 12, 21, 16, 56), winter.set, minutes);
        Sun.Day summer = Sun.day(at(PARIS, 6, 21, 12, 0), 48.853, 2.349, PARIS);
        assertEquals(at(PARIS, 6, 21, 5, 47), summer.rise, minutes);
        assertEquals(at(PARIS, 6, 21, 21, 58), summer.set, minutes);
    }

    @Test
    public void theFarCityHasItsOwnDay() {
        Sun.Day day = Sun.day(at(SEOUL, 12, 24, 12, 0), 35.102, 129.03, SEOUL);
        assertEquals(at(SEOUL, 12, 24, 17, 17), day.set, 3 * 60_000);
    }

    @Test
    public void atNoonTheSunIsInTheSouth() {
        double[] sun = Sun.at(at(PARIS, 12, 21, 12, 49), 48.853, 2.349);
        assertEquals(180, sun[1], 1.5);
        assertEquals(17.7, sun[0], .5);
    }

    @Test
    public void wordsStayReadableAtEveryHeightOfTheSun() {
        for (double alt = -30; alt < 65; alt += .5) {
            for (float cloud = 0; cloud <= 1; cloud += .25f) {
                for (float[] c : Daylight.tone(alt, cloud)) {
                    boolean ink = Daylight.inkOn(c);
                    float[] under = Daylight.under(c, ink);
                    assertTrue(alt + " " + cloud, Daylight.contrast(under, ink ? Daylight.INK : Daylight.CREAM) >= 4.5f);
                }
            }
        }
    }

    @Test
    public void theDateAnnouncesTheFeasts() {
        assertEquals("Jeudi 24 décembre, Noël demain", Places.date(at(PARIS, 12, 24, 15, 0), PARIS));
        assertEquals("Vendredi 25 décembre, joyeux Noël", Places.date(at(PARIS, 12, 25, 15, 0), PARIS));
        assertEquals("Samedi 26 décembre, Nouvel An dans 6 jours", Places.date(at(PARIS, 12, 26, 15, 0), PARIS));
        assertEquals("Mercredi 1 juillet", Places.date(at(PARIS, 7, 1, 15, 0), PARIS));
    }
}
