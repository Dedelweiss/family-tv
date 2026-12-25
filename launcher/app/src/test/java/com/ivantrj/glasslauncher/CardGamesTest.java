package com.ivantrj.glasslauncher;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class CardGamesTest {

    /** "Ah Ks 10d": suits s, h, c, d. */
    private static int[] cards(String s) {
        return Arrays.stream(s.split(" ")).mapToInt(c -> {
            String r = c.substring(0, c.length() - 1);
            int rank = "AJQK".contains(r) ? new int[] {0, 10, 11, 12}["AJQK".indexOf(r)] : Integer.parseInt(r) - 1;
            return "shcd".indexOf(c.charAt(c.length() - 1)) * 13 + rank;
        }).toArray();
    }

    private static int score(String s) { return PokerHands.score(cards(s), s.split(" ").length); }

    // ---------------------------------------------------------------- poker

    @Test
    public void handsRankInOrderAndSayTheirName() {
        String[][] hands = {{"Ah Kd 9s 7c 5h 3d 2s", "carte haute, l'as"}, {"Kh Kd 9s 7c 5h 3d 2s", "paire de rois"}, {"Ah Ad 9s 7c 5h 3d 2s", "paire d'as"},
                {"Kh Kd 7s 7c 5h 5d 2s", "deux paires, rois et 7"}, {"Qh Qd Qs 7c 5h 3d 2s", "brelan de dames"}, {"Ah 2d 3s 4c 5h Kd Ks", "suite au 5"},
                {"10h Jd Qs Kc Ah 3d 2s", "suite à l'as"}, {"Kh 9h 7h 4h 2h Kd Ks", "couleur au roi"}, {"7h 7d 7s Kc Kh 3d 2s", "full aux 7 par les rois"},
                {"Kh Kd Ks 7c 7h 7d 2s", "full aux rois par les 7"}, {"8h 8d 8s 8c Kh 3d 2s", "carré de 8"}, {"5h 6h 7h 8h 9h Ad As", "quinte flush au 9"}, {"10s Js Qs Ks As Ad Ah", "quinte flush royale"}};
        for (int i = 0; i < hands.length; i++) {
            assertEquals(hands[i][1], PokerHands.name(score(hands[i][0])));
            if (i > 0) assertTrue(hands[i][0], score(hands[i][0]) > score(hands[i - 1][0]));
        }
        assertEquals(score("Ah Ad Ks Qc Jh 3d 2s"), score("As Ac Kh Qd Js 5d 4s")); // the sixth card never counts
        assertTrue(score("Ah Ad Ks Qc Jh 3d 2s") > score("As Ac Kh Qd 10s 5d 4s"));
    }

    @Test
    public void blindsAndTurns() {
        PokerGame g = new PokerGame(3, 1000, 20, 6, new Random(1));
        g.deal();
        assertArrayEquals(new int[] {0, 10, 20}, g.bet);
        assertEquals(0, g.turn); // the one after the big blind
        assertEquals(20, g.toCall());
        g.call();
        g.call();
        assertEquals(2, g.turn); // the big blind may still raise
        assertEquals(0, g.toCall());
        g.call();
        assertEquals(-1, g.turn);
        g.advance();
        assertEquals(3, g.shown);
        assertEquals(1, g.turn);
        assertEquals(20, g.leastRaise());
        PokerGame two = new PokerGame(2, 1000, 20, 6, new Random(1));
        two.deal();
        assertEquals(10, two.bet[two.dealer]); // between two, the dealer pays the small one and speaks first
        assertEquals(two.dealer, two.turn);
    }

    @Test
    public void whoeverIsAllInWinsOnlyTheirPart() {
        PokerGame g = new PokerGame(3, 1000, 20, 6, new Random(1));
        g.stack[0] = 100;
        g.stack[2] = 400;
        g.deal();
        g.hole[0] = cards("As Ah");
        g.hole[1] = cards("Ks Kh");
        g.hole[2] = cards("Qs Qh");
        System.arraycopy(cards("2c 3d 7h 8s 9c"), 0, g.board, 0, 5);
        g.raiseTo(g.all());
        g.raiseTo(g.all());
        g.call();
        while (!g.over) g.advance();
        assertArrayEquals(new int[] {300, 1200, 0}, g.stack); // 100 from each, then 300 from two, and 600 back
    }

    @Test
    public void chipsNeverAppearNorVanish() {
        Random r = new Random(5);
        for (int t = 0; t < 60; t++) {
            int n = 2 + t % 5;
            PokerGame g = new PokerGame(n, 1000, 20, 4, r);
            PokerBot bot = new PokerBot(t % 3, r);
            while (g.rich() > 1) {
                g.deal();
                for (int moves = 0; !g.over; moves++) {
                    assertTrue(moves < 400);
                    if (g.turn < 0) g.advance();
                    else {
                        int m = bot.decide(g);
                        if (m < 0) g.fold();
                        else if (m == 0 || !g.canRaise()) g.call();
                        else g.raiseTo(m);
                    }
                }
                assertEquals(1000 * n, Arrays.stream(g.stack).sum());
                assertTrue(g.hands < 500);
            }
        }
    }

    @Test
    public void theBotKnowsAcesFromRags() {
        PokerGame g = new PokerGame(2, 1000, 20, 6, new Random(1));
        g.deal();
        PokerBot bot = new PokerBot(2, new Random(1));
        g.hole[0] = cards("As Ah");
        g.hole[1] = cards("2s 7h");
        assertEquals(.85, bot.chance(g, 0, 1), .08);
        assertEquals(.35, bot.chance(g, 1, 1), .1);
    }

    // ---------------------------------------------------------------- 8 américain

    private static EightsGame eights(int n, String top, String... hands) {
        EightsGame g = new EightsGame(n, true, 0, new Random(3));
        g.pile.add(cards(top)[0]);
        g.suit = g.top() / 13;
        for (int i = 0; i < hands.length; i++) {
            g.hands.get(i).clear();
            for (int c : cards(hands[i])) g.hands.get(i).add(c);
        }
        return g;
    }

    @Test
    public void suitRankOrEight() {
        EightsGame g = eights(3, "9h", "9s 4h 8c Kd");
        List<Integer> can = g.playable();
        assertEquals(3, can.size());
        assertFalse(can.contains(cards("Kd")[0]));
        g.play(cards("8c")[0], 3);
        assertEquals(3, g.suit); // diamonds were asked for
        assertEquals(1, g.turn);
    }

    @Test
    public void specialCards() {
        EightsGame g = eights(3, "9h", "2h 5h", "2c 6h", "Kd Kc 3s");
        g.play(cards("2h")[0], 0);
        assertEquals(1, g.playable().size()); // only another 2 answers a 2
        g.play(cards("2c")[0], 0);
        assertTrue(g.playable().isEmpty());
        assertEquals(4, g.draw());
        assertEquals(7, g.hands.get(2).size());
        assertEquals(0, g.turn);
        g = eights(3, "9h", "Jh 5h");
        g.play(cards("Jh")[0], 0);
        assertEquals(2, g.turn);
        g = eights(3, "9h", "Ah 5h");
        g.play(cards("Ah")[0], 0);
        assertEquals(2, g.turn);
        g = eights(2, "9h", "Ah 5h");
        g.play(cards("Ah")[0], 0);
        assertEquals(0, g.turn);
        assertTrue(g.play(cards("5h")[0], 0)); // the last card wins
    }

    @Test
    public void everyGameOfEightsEnds() {
        Random r = new Random(9);
        for (int t = 0; t < 200; t++) {
            EightsGame g = new EightsGame(2 + t % 5, t % 2 == 0, 0, r);
            int all = g.n > 4 ? 104 : 52;
            boolean won = false;
            for (int moves = 0; !won; moves++) {
                assertTrue(moves < 3000);
                int card = g.choose();
                if (card >= 0) won = g.play(card, g.favourite(card));
                else if (g.drew) g.pass();
                else g.draw();
                int total = g.stock.size() + g.pile.size();
                for (List<Integer> h : g.hands) total += h.size();
                assertEquals(all, total);
            }
        }
    }

    // ---------------------------------------------------------------- bataille

    @Test
    public void battlesAndTheirEnd() {
        Random r = new Random(2);
        for (int t = 0; t < 200; t++) {
            WarGame g = new WarGame(r);
            for (int flips = 0; g.winner() == WarGame.TIED; flips++) {
                assertTrue(flips < 20_000);
                int w = g.flip();
                if (w != WarGame.TIED) g.take(w);
                List<Integer> all = new ArrayList<>(g.laid.get(0));
                all.addAll(g.laid.get(1));
                assertEquals(52, all.size() + g.packs.get(0).size() + g.packs.get(1).size());
            }
        }
    }
}
