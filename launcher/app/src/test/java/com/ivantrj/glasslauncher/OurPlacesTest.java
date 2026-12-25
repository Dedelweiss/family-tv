package com.ivantrj.glasslauncher;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.After;
import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class OurPlacesTest {

    private static final List<String> FILE = Arrays.asList("\uFEFF# Chez nous", "ville|Le Havre|49.494|0.108", "ville | Oslo | 59.913 | 10.739 | Europe/Oslo", "ville|Nulle part|999|0", "pont|Le \"pont\" de Normandie",
            "jeu|Le Havre|49.494|0.108|Le Port|La Plage|Sainte-Adresse", "jeu|Rouen|49.443|1.099|A|B|C", "jeu|Caen|49.183|-0.371|D|E|F", "jeu|Paris|48.853|2.349|G|H|I", "jeu|Oslo|59.913|10.739|J|K|L");

    @After
    public void usual() { EstateBoard.name(OurPlaces.read(Collections.emptyList())); }

    @Test
    public void aHouseholdHasItsOwnPlaces() {
        OurPlaces p = OurPlaces.read(FILE);
        assertEquals(Arrays.asList("Le Havre|49.494|0.108", "Oslo|59.913|10.739|Europe/Oslo"), p.cities);
        assertEquals("au Havre", p.town(0).at());
        assertEquals("Arriver à Oslo. Le pont de Normandie mène", p.fill("Arriver {à fin}. {pont} mène"));
        EstateBoard.name(p);
        assertEquals("Le Port", EstateBoard.SQUARES[1].name);
        assertEquals("L", EstateBoard.SQUARES[27].name);
        assertTrue(EstateBoard.CARDS[1].text.contains("Vide-grenier au Havre"));
    }

    @Test
    public void fourTownsAreNotEnough() {
        OurPlaces p = OurPlaces.read(FILE.subList(0, FILE.size() - 1));
        assertEquals("Lille", p.town(0).name);
        assertEquals("Le pont de Normandie", p.bridge);
        assertTrue(OurPlaces.read(Collections.emptyList()).cities.isEmpty());
    }

    @Test
    public void everySquareOfTheGooseGameKeepsItsTown() {
        assertEquals("Bordeaux", GooseGame.city(5).name);
        assertEquals("Paris", GooseGame.city(13).name);
        assertEquals("Marseille", GooseGame.city(20).name);
        assertEquals("Lille", GooseGame.city(28).name);
        assertEquals("Tokyo", OurPlaces.now().end().name);
    }
}
