package com.ivantrj.glasslauncher;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class GeoTest {

    @Rule public final TemporaryFolder folder = new TemporaryFolder();

    private static String line(String title, String place, String country, int level, char zone) {
        return title + "\t48.8584\t2.2945\t" + place + "\t" + country + "\t" + level + "\t" + zone + "\tAna\tCC BY 4.0";
    }

    private static List<GeoSpot> shipped() throws Exception { return GeoSpot.read(Files.readAllLines(Paths.get("src/main/assets/geo/photos.txt"))); }

    @Test
    public void theNearestGetsTheMost() {
        assertEquals(344, GeoGame.distance(48.8566, 2.3522, 51.5074, -.1278), 2); // Paris, London
        assertEquals(222, GeoGame.distance(0, 179, 0, -179), 1); // over the line where the days change
        GeoGame g = new GeoGame(3, GeoGame.Ground.WORLD, 2);
        GeoSpot paris = GeoSpot.read(List.of(line("a.jpg", "Paris", "Paris", 1, 'F'))).get(0);
        g.place(0, 48.8, 2.3, true);
        g.place(1, 40, -3, false);
        g.place(2, Double.NaN, 0, true); // what a phone sends is never trusted
        assertFalse(g.allSure());
        g.reveal(paris);
        assertEquals(GeoGame.MOST, g.scores[0]);
        assertTrue(g.scores[1] > 2000 && g.scores[1] < 4000);
        assertEquals(0, g.scores[2]);
        assertEquals(-1, g.km[2], 0);
        assertEquals(0, g.closest());
        assertFalse(g.finished());
        g.next();
        assertNull(g.guess[0]);
        assertTrue(g.finished()); // the second photo of two is the last
        assertTrue(GeoGame.points(100, GeoGame.Ground.FRANCE) < GeoGame.points(100, GeoGame.Ground.WORLD));
    }

    @Test
    public void distancesAreEasyToRead() {
        assertEquals("300 m", GeoGame.far(.31));
        assertEquals("12 km", GeoGame.far(12.4));
        assertEquals("rien posé", GeoGame.far(-1));
    }

    @Test
    public void namesReadWell() {
        List<GeoSpot> s = GeoSpot.read(List.of(line("a", "Chambord", "Loir-et-Cher", 1, 'F'), line("b", "~Agra", "Inde", 1, 'A'), line("c", "", "Norvège", 1, '-'), line("d", "~Le Caire", "Égypte", 1, '-'), "nonsense", "x\t95\t2\t\t\t1\tF\ta\tb"));
        assertEquals(4, s.size());
        assertEquals("Chambord, Loir-et-Cher", s.get(0).name(false));
        assertEquals("Chambord, France", s.get(0).name(true));
        assertEquals("Près d'Agra, Inde", s.get(1).name(true));
        assertEquals("Norvège", s.get(2).name(true));
        assertEquals("Près du Caire, Égypte", s.get(3).name(true));
    }

    @Test
    public void commonsAddress() {
        assertEquals("https://upload.wikimedia.org/wikipedia/commons/thumb/a/a8/Tour_Eiffel_Wikimedia_Commons.jpg/1920px-Tour_Eiffel_Wikimedia_Commons.jpg",
                GeoSpot.read(List.of(line("Tour Eiffel Wikimedia Commons.jpg", "", "", 1, 'F'))).get(0).url());
    }

    @Test
    public void aPlaceWaitsForAllTheOthers() throws Exception {
        List<String> lines = new ArrayList<>();
        for (int i = 0; i < 12; i++) for (int k = 0; k < 2; k++) lines.add(line("p" + i + k, "Ville " + i, "Pays " + i % 4, 1, '-'));
        List<GeoSpot> all = GeoSpot.read(lines);
        File file = new File(folder.getRoot(), "seen.txt");
        Random random = new Random(4);
        Set<String> places = new HashSet<>(), photos = new HashSet<>();
        for (int round = 0; round < 24; round++) {
            GeoDeck deck = new GeoDeck(file); // read again each time: the TV was off in between
            GeoSpot s = deck.pick(all, List.of(), true, random);
            if (round == 12) places.clear(); // everything has been seen once
            assertTrue("round " + round, places.add(s.group()));
            assertTrue(photos.add(s.title)); // and the second time, the other photo
            deck.shown(s);
        }
    }

    @Test
    public void aRefusedPhotoNeverComesBack() {
        List<GeoSpot> all = GeoSpot.read(List.of(line("good", "Ici", "Pays", 1, '-'), line("bad", "Ici", "Pays", 1, '-')));
        File file = new File(folder.getRoot(), "seen.txt");
        new GeoDeck(file).refuse(all.get(1));
        for (int i = 0; i < 40; i++) {
            GeoDeck deck = new GeoDeck(file);
            GeoSpot s = deck.pick(all, List.of(), true, new Random(i));
            assertEquals("good", s.title);
            deck.shown(s);
        }
        assertNull(new GeoDeck(file).pick(all, List.of(all.get(0)), true, new Random()));
    }

    @Test
    public void oneGameGoesFromCountryToCountry() throws Exception {
        List<GeoSpot> all = shipped();
        for (int game = 0; game < 30; game++) {
            GeoDeck deck = new GeoDeck(new File(folder.getRoot(), "none"));
            List<GeoSpot> taken = new ArrayList<>();
            Set<String> countries = new HashSet<>();
            for (int i = 0; i < 10; i++) {
                GeoSpot s = deck.pick(all, taken, true, new Random(game * 100 + i));
                taken.add(s);
                assertTrue(countries.add(s.land(true)));
            }
        }
    }

    @Test
    public void theListShippedFillsEveryKindOfGame() throws Exception {
        List<GeoSpot> all = shipped();
        Set<String> titles = new HashSet<>();
        for (GeoSpot s : all) {
            assertTrue(s.title, titles.add(s.title));
            assertNotEquals("Photo : , ", s.credit);
        }
        for (GeoGame.Ground g : GeoGame.Ground.values()) {
            if (g == GeoGame.Ground.TRIP) continue; // from the family's album
            for (boolean known : new boolean[] {true, false}) { // Connus, Perdus; Mélangés takes both
                Set<String> places = new HashSet<>();
                for (GeoSpot s : all) if (g.takes(s) && (s.level == 1) == known) places.add(s.group());
                assertTrue(g + (known ? " connus: " : " perdus: ") + places.size(), places.size() >= 40);
            }
        }
    }

    private static final GeoSpot PARIS = GeoSpot.own(new java.io.File("a.jpg"), 48.85, 2.35, "Paris");

    @Test
    public void theBestOfADuelTakesTheDifference() {
        GeoGame g = new GeoGame(3, GeoGame.Ground.WORLD, 0).duel();
        g.place(0, 48.85, 2.35, true);
        g.place(1, 40.4, -3.7, true);
        g.reveal(PARIS);
        assertEquals(GeoGame.LIFE, g.life[0]);
        assertEquals(GeoGame.LIFE - (GeoGame.MOST - g.gained[1]), g.life[1]);
        assertEquals(1000, g.life[2]); // no answer
        assertFalse(g.finished());
        g.next();
        g.place(0, 48.85, 2.35, true);
        g.reveal(PARIS);
        assertTrue(g.out(1) || g.life[1] > 0);
        assertTrue(g.out(2));
        g.next();
        g.place(2, 48.85, 2.35, true); // no longer plays
        assertFalse(g.answered());
    }

    @Test
    public void aDuelAlwaysEnds() {
        GeoGame g = new GeoGame(2, GeoGame.Ground.WORLD, 0).duel();
        int rounds = 0;
        while (rounds++ < 100) { // always very close
            g.place(0, 48.85, 2.35, true);
            g.place(1, 48.85, 5.5, true);
            g.reveal(PARIS);
            if (g.finished()) break;
            g.next();
        }
        assertTrue("" + rounds, rounds < 25);
        assertTrue(g.out(1));
        assertTrue(g.scores[0] > g.scores[1]);
    }

    @Test
    public void theWalksStopBeforeTheyCost() {
        assertEquals(Walks.DAY, Walks.left(0, 0));
        assertEquals(1, Walks.left(Walks.DAY - 1, 1000));
        assertEquals(0, Walks.left(Walks.DAY + 3, 1000));
        assertEquals(20, Walks.left(0, Walks.MONTH - 20));
        assertEquals(0, Walks.left(0, Walks.MONTH));
        assertTrue(Walks.MONTH < 5000);
    }

    @Test
    public void aWalkIsMeasuredFromItsStreet() {
        GeoSpot photo = GeoSpot.read(List.of(line("a.jpg", "~Paris", "Paris", 1, 'F'))).get(0), start = photo.seen(48.86, 2.29);
        assertEquals(48.86, start.lat, 0);
        assertEquals(photo.name(true), start.name(true));
        assertEquals(photo.group(), start.group());
        assertNotEquals(photo.credit, start.credit);
        assertEquals("340 m", GeoLanes.length(338));
        assertEquals("1,2 km", GeoLanes.length(1230));
        assertEquals("1:42", GeoClock.text(101_200));
        assertEquals("0:09", GeoClock.text(8_300));
        assertEquals("0:00", GeoClock.text(-5));
    }

    @Test
    public void theFirstToDecideHurriesTheOthers() {
        GeoClock c = new GeoClock(120_000), free = new GeoClock(0);
        assertFalse(c.step(1000));
        c.rush();
        assertEquals(15, c.seconds());
        assertTrue(c.hurry());
        assertFalse(free.runs());
        free.rush(); // also when there was no limit
        assertTrue(free.runs());
        GeoClock late = new GeoClock(9000);
        late.rush(); // never gives time back
        assertEquals(9, late.seconds());
        for (int i = 0; i < 14; i++) assertFalse(c.step(1000));
        assertTrue(c.step(1000));
        c.restart();
        assertEquals(120, c.seconds());
        assertTrue(GeoClock.beat(12_000, true) > GeoClock.beat(6000, true) && GeoClock.beat(6000, true) > GeoClock.beat(2000, true));
        assertEquals(0, GeoClock.beat(60_000, false), 0);
    }
}
