package com.ivantrj.glasslauncher;

import org.junit.Test;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class TrickGamesTest {

    private static final int S = 0, H = 13, C = 26, D = 39, A = 0, V = 10, Q = 11, K = 12;

    // ---------------------------------------------------------------- belote

    /** Hearts are trumps, player 0 leads and took. */
    private static BeloteGame belote(Integer[]... hands) {
        BeloteGame g = new BeloteGame(new int[] {0, 1, 2, 3}, new Random(1));
        g.dealer = 3;
        g.turn = 0;
        g.take(1);
        g.belote = -1;
        for (int p = 0; p < 4; p++) {
            g.hands.get(p).clear();
            g.hands.get(p).addAll(Arrays.asList(hands[p]));
        }
        return g;
    }

    private static Set<Integer> set(Integer... cards) { return new HashSet<>(Arrays.asList(cards)); }

    @Test
    public void onePlayerFollowsTrumpsAndOvertrumps() {
        BeloteGame g = belote(new Integer[] {S + 9, S + 6}, new Integer[] {H + V, H + 6, D + A}, new Integer[] {H + 8, H + 7, C + 6}, new Integer[] {S + 7, H + A});
        g.play(S + 9);
        assertEquals(set(H + V, H + 6), new HashSet<>(g.legal())); // no spade: must trump
        g.play(H + 6);
        assertEquals(set(H + 8, H + 7), new HashSet<>(g.legal())); // over the 7 of trumps: both do
        g.play(H + 7);
        assertEquals(set(S + 7), new HashSet<>(g.legal())); // has a spade
        assertTrue(g.play(S + 7));
        assertEquals(2, g.master());
    }

    @Test
    public void nothingOwedWhenThePartnerHoldsTheTrick() {
        BeloteGame g = belote(new Integer[] {S + A}, new Integer[] {S + 6}, new Integer[] {H + V, D + 6}, new Integer[] {H + 6, C + 6});
        g.play(S + A);
        g.play(S + 6);
        assertEquals(2, g.legal().size());
        g.play(D + 6);
        assertEquals(set(H + 6), new HashSet<>(g.legal())); // the other side holds it: must trump
    }

    @Test
    public void trumpsAreClimbedOrThrownUnder() {
        BeloteGame g = belote(new Integer[] {H + 8}, new Integer[] {H + V, H + A, S + 6}, new Integer[] {H + 9, H + 6, S + 7}, new Integer[] {S + 8, D + 8});
        g.play(H + 8);
        assertEquals(set(H + V), new HashSet<>(g.legal())); // only the jack beats the 9
        g.play(H + V);
        assertEquals(set(H + 9, H + 6), new HashSet<>(g.legal())); // cannot climb, still trumps
        g.play(H + 6);
        assertEquals(2, g.legal().size());
    }

    @Test
    public void beloteIsCalledTwice() {
        BeloteGame g = belote(new Integer[] {H + Q, H + K}, new Integer[] {S + 6}, new Integer[] {S + 7}, new Integer[] {S + 8});
        g.belote = 0;
        assertEquals(null, g.call(0, H + 8));
        g.play(H + K);
        assertEquals("Belote", g.call(0, H + K));
        g.played[H + Q] = true;
        assertEquals("Rebelote", g.call(0, H + Q));
        assertEquals(null, g.call(1, H + Q));
    }

    @Test
    public void everyDealAddsUp() {
        Random r = new Random(4);
        int made = 0, played = 0;
        int[] kinds = new int[3];
        for (int t = 0; t < 3000; t++) {
            BeloteGame g = new BeloteGame(new int[] {0, 2, 1, 3}, r);
            boolean live = true;
            while (g.bidding && live) {
                int s = g.bid();
                if (s >= 0) g.take(s);
                else live = g.pass();
            }
            if (!live) continue;
            while (!g.over) if (g.play(g.choose())) g.collect();
            int sum = g.points[0] + g.points[1], extra = g.belote >= 0 ? 20 : 0;
            assertTrue(sum == 162 || sum == 252);
            assertEquals(0, g.team(0) ^ g.team(1)); // 0 and 1 are partners in this order
            assertEquals(sum + extra, g.gained[0] + g.gained[1] + g.held);
            kinds[g.outcome]++;
            played++;
        }
        assertTrue(played > 2000);
        assertTrue("made " + kinds[0] + " of " + played, kinds[0] > played * .6 && kinds[0] < played * .92);
    }

    @Test
    public void theTvPlaysBetterThanChance() {
        Random r = new Random(8);
        int won = 0, lost = 0;
        for (int t = 0; t < 2000; t++) {
            BeloteGame g = new BeloteGame(new int[] {0, 1, 2, 3}, r);
            g.take(g.turned / 13);
            boolean clever = g.team(g.taker) == 0;
            while (!g.over) {
                List<Integer> can = g.legal();
                if (g.play(g.team(g.turn) == 0 ? g.choose() : can.get(r.nextInt(can.size())))) g.collect();
            }
            if (g.points[0] > g.points[1]) won++;
            else lost++;
        }
        assertTrue(won + " to " + lost, won > lost * 1.5);
    }

    // ---------------------------------------------------------------- président

    private static PresidentGame president(boolean strict, Integer[]... hands) {
        PresidentGame g = new PresidentGame(hands.length, strict, true, new Random(1));
        g.turn = 0;
        for (int p = 0; p < hands.length; p++) {
            g.hands.get(p).clear();
            g.hands.get(p).addAll(Arrays.asList(hands[p]));
        }
        return g;
    }

    @Test
    public void asManyAndAsStrong() {
        PresidentGame g = president(false, new Integer[] {S + 4, H + 4, D + K}, new Integer[] {S + 3, H + 3, C + 4, D + 4, S + 6}, new Integer[] {S + 7, H + 7, C + 7});
        assertFalse(g.play(4, 2));
        assertEquals(set(C + 4, D + 4), new HashSet<>(g.playable())); // a pair of 5 on a pair of 5
        assertFalse(g.pass());
        assertEquals(3, g.playable().size());
        assertFalse(g.play(7, 2));
        assertEquals(0, g.turn);
        assertTrue(g.pass()); // everybody else has passed
        assertEquals(2, g.turn);
        assertEquals(0, g.count);
    }

    @Test
    public void aTwoClosesAndFourTurnEverythingOver() {
        PresidentGame g = president(true, new Integer[] {S + 1, S + 2, D + 5}, new Integer[] {S + 3, H + 3, C + 3, D + 3, S + 6}, new Integer[] {S + 7, H + 8});
        assertTrue(g.play(1, 1));
        assertEquals(0, g.turn);
        g.play(5, 1);
        g.pass();
        g.pass();
        assertEquals(0, g.turn);
        g.turn = 1;
        g.play(3, 4);
        assertTrue(g.upside);
        assertTrue(g.strength(2) > g.strength(1));
    }

    @Test
    public void everyDealOfPresidentEnds() {
        Random r = new Random(6);
        for (int t = 0; t < 400; t++) {
            int n = 3 + t % 4;
            PresidentGame g = new PresidentGame(n, t % 2 == 0, t % 3 > 0, r);
            for (int deal = 0; deal < 3; deal++) {
                int cards = 0;
                for (List<Integer> h : g.hands) cards += h.size();
                assertEquals(52, cards);
                for (int moves = 0; !g.over(); moves++) {
                    assertTrue(moves < 500);
                    int rank = g.choose();
                    if (g.count == 0) assertTrue(rank >= 0);
                    if (rank < 0) g.pass();
                    else g.play(rank, g.count == 0 ? g.held(g.turn, rank) : g.count);
                }
                assertEquals(n, new HashSet<>(g.finished).size());
                assertEquals("Trou", g.role(g.finished.get(n - 1)));
                assertEquals((deal + 1) * n * (n - 1) / 2, Arrays.stream(g.points).sum());
                if (deal < 2) {
                    int last = g.finished.get(n - 1);
                    g.deal();
                    assertEquals(last, g.turn);
                }
            }
        }
    }

    @Test
    public void whoeverPlaysOutLeavesTheLead() {
        PresidentGame g = president(false, new Integer[] {S + 1}, new Integer[] {S + 3, S + 6}, new Integer[] {S + 7, S + 8});
        assertTrue(g.play(1, 1));
        assertEquals(1, g.turn);
        assertArrayEquals(new Object[] {0}, g.finished.toArray());
    }
}
