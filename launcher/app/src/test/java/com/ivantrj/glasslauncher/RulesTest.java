package com.ivantrj.glasslauncher;

import org.json.JSONObject;
import org.junit.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class RulesTest {

    private static final File ASSETS = new File("src/main/assets");

    private static String json() throws Exception { return new String(Files.readAllBytes(new File(ASSETS, "rules.json").toPath()), StandardCharsets.UTF_8); }

    @Test
    public void everyGameHasItsRules() throws Exception {
        String json = json();
        for (String game : Results.TITLES) assertFalse(game, Rules.parse(json, game).isEmpty());
        assertFalse(Rules.parse(json, "Soirée").isEmpty()); // no game, but explained like one
        assertEquals(Results.TITLES.length + 1, new JSONObject(json).length());
        assertTrue(Rules.parse(json, "Autre").isEmpty());
    }

    @Test
    public void everyPageFitsAndEveryPictureExists() throws Exception {
        String json = json();
        for (String game : Results.TITLES) {
            List<Rules.Page> pages = Rules.parse(json, game);
            assertTrue(game, pages.size() <= 6);
            for (Rules.Page p : pages) {
                String where = game + ", " + p.title;
                assertTrue(where, p.lines.size() + p.figures.size() > 0 && String.join("", p.lines).length() <= 420);
                assertTrue(where, p.figures.size() <= (p.lines.isEmpty() ? 8 : 5));
                for (Rules.Figure f : p.figures) {
                    assertTrue(where, f.cards.length > 0 || !f.key.isEmpty() || new File(ASSETS, "pieces/" + f.piece + ".webp").isFile());
                    assertTrue(where, f.under.length == 0 || f.under.length == f.cards.length);
                }
            }
        }
    }

    @Test
    public void theCardsOfLoupsGarousSayTheSameEverywhere() throws Exception {
        int found = 0;
        for (Rules.Page p : Rules.parse(json(), "Loups-garous")) for (Rules.Figure f : p.figures) for (WolfRole r : WolfRole.values()) {
            if (!f.name.equals(r.title)) continue;
            assertEquals(r.power, f.text.replace('\u00a0', ' '));
            found++;
        }
        assertEquals(WolfRole.values().length, found);
    }

    @Test
    public void theBeloteTableIsTheOneOfTheGame() throws Exception {
        BeloteGame g = new BeloteGame(new int[] {0, 1, 2, 3}, new java.util.Random(1));
        g.take(1); // hearts
        for (Rules.Page p : Rules.parse(json(), "Belote")) for (Rules.Figure f : p.figures) for (int i = 0; i < f.under.length; i++) {
            assertEquals(f.under[i], String.valueOf(g.worth(f.cards[i])));
            if (i > 0) assertTrue(g.strength(f.cards[i - 1]) > g.strength(f.cards[i]));
        }
    }

    @Test
    public void thePokerHandsAreNamedRight() throws Exception {
        String[] names = {"paire", "deux paires", "brelan", "suite", "couleur", "full", "carré", "quinte flush"};
        int at = 0;
        int last = 0;
        for (Rules.Page p : Rules.parse(json(), "Poker")) for (Rules.Figure f : p.figures) {
            if (!p.title.equals("Les combinaisons")) continue;
            int score = PokerHands.score(f.cards, 5);
            assertTrue(f.name, PokerHands.name(score).startsWith(names[at++]) && score > last);
            last = score;
        }
        assertEquals(names.length, at);
    }

    @Test
    public void cardsAreReadAsTheGamesNumberThem() {
        assertEquals(0, Rules.card("A♠"));
        assertEquals(22, Rules.card("10♥"));
        assertEquals(51, Rules.card("R♦"));
        assertEquals(-1, Rules.card("?"));
    }
}
