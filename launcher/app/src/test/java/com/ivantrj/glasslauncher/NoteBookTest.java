package com.ivantrj.glasslauncher;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.Assert.assertEquals;

public class NoteBookTest {

    @Rule public TemporaryFolder dir = new TemporaryFolder();

    private static FamilyNote note(String by, long at) {
        FamilyNote n = FamilyNote.read(("{\"by\":\"" + by + "\",\"lines\":[{\"c\":1,\"p\":[10,20,30,40]}]}").getBytes(StandardCharsets.UTF_8));
        n.at = at;
        return n;
    }

    @Test
    public void keepsTheLastOnesNewestFirst() {
        for (int i = 1; i <= NoteBook.KEPT + 3; i++) NoteBook.add(dir.getRoot(), note("n" + i, 1000L * i));
        List<FamilyNote> all = NoteBook.all(dir.getRoot());
        assertEquals(NoteBook.KEPT, all.size());
        assertEquals("n15", all.get(0).author);
        assertEquals("n4", all.get(NoteBook.KEPT - 1).author);
        NoteBook.remove(dir.getRoot(), all.get(0));
        assertEquals("n14", NoteBook.all(dir.getRoot()).get(0).author);
    }

    @Test
    public void theNoteFromBeforeTheBookIsNotLost() {
        note("Ana", 1000).save(dir.getRoot());
        NoteBook.open(dir.getRoot());
        assertEquals(1, NoteBook.count(dir.getRoot()));
        NoteBook.add(dir.getRoot(), note("Bob", 2000));
        assertEquals("Ana", NoteBook.all(dir.getRoot()).get(1).author);
        NoteBook.add(dir.getRoot(), note("Ana", 1000)); // put back on the sign: not a second one
        assertEquals(2, NoteBook.count(dir.getRoot()));
    }

    @Test
    public void saysWhereTheJourneyIs() {
        Trip trip = Trip.read(List.of("Ana", "Hanoï|21.03|105.85|Asia/Bangkok|2030-04-02|2030-05-26"));
        java.time.ZoneId home = java.time.ZoneId.of("Europe/Paris");
        assertEquals("départ dans 68 jours", trip.where(java.time.Instant.parse("2030-01-24T18:00:00Z").toEpochMilli(), home));
        assertEquals("départ demain", trip.where(java.time.Instant.parse("2030-04-01T08:00:00Z").toEpochMilli(), home));
        assertEquals("en ce moment : Hanoï", trip.where(java.time.Instant.parse("2030-05-01T08:00:00Z").toEpochMilli(), home));
        assertEquals("terminé", trip.where(java.time.Instant.parse("2031-04-01T08:00:00Z").toEpochMilli(), home));
        assertEquals("Ana part dans 68 jours", FamilyMenu.news(trip, java.time.Instant.parse("2030-01-24T18:00:00Z").toEpochMilli(), home));
        assertEquals("Ana : Hanoï", FamilyMenu.news(trip, java.time.Instant.parse("2030-05-01T08:00:00Z").toEpochMilli(), home));
        assertEquals("Ana est de retour", FamilyMenu.news(trip, java.time.Instant.parse("2031-04-01T08:00:00Z").toEpochMilli(), home));
    }

    @Test
    public void saysWhatBecameOfTheGreeting() {
        assertEquals("Coucou envoyé à Ana", FamilyMenu.result(2, "Ana"));
        assertEquals("Coucou gardé pour la prochaine visite d'Ana sur sa page", FamilyMenu.result(RelayLink.KEPT, "Ana"));
        assertEquals("Pas de réseau : le coucou n'est pas parti", FamilyMenu.result(RelayLink.FAILED, "Ana"));
        Trip trip = Trip.read(List.of("Ana", "Hanoï|21.03|105.85|Asia/Bangkok|2030-04-02|2030-05-26"));
        assertEquals("", FamilyMenu.there(trip, 1_800_000_000_000L)); // 15 January
        assertEquals("Il est 07:00 là-bas, de la part de", FamilyMenu.there(trip, java.time.Instant.parse("2030-05-01T00:00:00Z").toEpochMilli()));
    }
}
