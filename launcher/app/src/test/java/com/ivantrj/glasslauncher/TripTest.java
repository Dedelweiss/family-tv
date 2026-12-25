package com.ivantrj.glasslauncher;

import org.junit.Test;

import java.time.Instant;
import java.time.ZoneId;
import java.util.Arrays;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class TripTest {

    private static final ZoneId HOME = ZoneId.of("Europe/Paris"), HANOI = ZoneId.of("Asia/Bangkok");
    private final Trip trip = Trip.read(Arrays.asList("# words", "Ana", "Hanoï|21.03|105.85|Asia/Bangkok|2030-04-02|2030-05-26", "nonsense|x", "> 37.5|122.1",
            "Séoul|37.57|126.98|Asia/Seoul|2030-07-09|2031-07-08"));

    private static long ms(String iso) { return Instant.parse(iso).toEpochMilli(); }

    @Test
    public void theStepsFollowTheCalendarOverThere() {
        assertEquals("Ana", trip.who);
        assertEquals(2, trip.stops.size());
        assertEquals(1, trip.stops.get(1).via.size());
        assertEquals(-1, trip.at(ms("2030-04-01T16:59:00Z")));
        assertEquals(0, trip.at(ms("2030-04-01T17:01:00Z"))); // already the 2nd in Hanoï
        assertEquals(0, trip.at(ms("2030-06-20T12:00:00Z")));
        assertEquals(1, trip.at(ms("2030-07-09T12:00:00Z")));
        assertTrue(!trip.over(ms("2031-07-08T12:00:00Z")) && trip.over(ms("2031-07-09T12:00:00Z")));
        assertNull(Trip.read(Arrays.asList("Ana", "")));
    }

    @Test
    public void datesAreSaidInWords() {
        assertEquals("Du 2 avril au 26 mai", Trip.dates(trip.stops.get(0), ms("2030-04-01T12:00:00Z")));
        assertEquals("Du 2 avril au 26 mai 2030", Trip.dates(trip.stops.get(0), ms("2029-12-24T12:00:00Z")));
        assertEquals("Du 9 juillet 2030 au 8 juillet 2031", Trip.dates(trip.stops.get(1), ms("2029-12-24T12:00:00Z")));
        long now = ms("2030-04-10T12:00:00Z");
        assertEquals("hier", Trip.ago(ms("2030-04-09T01:00:00Z"), now, HANOI));
        assertEquals("il y a 3 jours", Trip.ago(ms("2030-04-07T01:00:00Z"), now, HANOI));
        assertEquals("le 1er avril", Trip.ago(ms("2030-04-01T01:00:00Z"), now, HANOI));
    }

    @Test
    public void theFamilyKnowsWhenToCall() {
        assertEquals("Bon moment pour appeler, jusqu'à 17 h.", Trip.call(HOME, HANOI, ms("2030-04-10T10:00:00Z"))); // noon and 17:00
        assertEquals("Là-bas on dort. Appeler plutôt entre 8 h et 17 h.", Trip.call(HOME, HANOI, ms("2030-04-10T18:00:00Z")));
        assertEquals("Là-bas on est debout. Appeler plutôt entre 8 h et 17 h.", Trip.call(HOME, HANOI, ms("2030-04-10T02:00:00Z")));
    }

    @Test
    public void aCaptionMayBeginWithThePlace() {
        assertEquals("Luang Prabang", Trip.told("Luang Prabang : le marché de nuit"));
        assertEquals("Le marché de nuit", Trip.words("Luang Prabang : le marché de nuit"));
        assertNull(Trip.told("Le marché de nuit"));
        assertNull(Trip.told("Réveil à 6:30"));
        assertEquals("Réveil à 6:30", Trip.words("Réveil à 6:30"));
    }
}
