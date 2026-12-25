package com.ivantrj.glasslauncher;

import org.junit.Test;

import java.util.Collections;
import java.util.HashSet;
import java.util.Random;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ChessTest {

    private static long count(ChessBoard b, int depth) {
        int[] moves = b.moves(false);
        if (depth == 1) return moves.length;
        long n = 0;
        for (int m : moves) {
            b.make(m);
            n += count(b, depth - 1);
            b.undo(m);
        }
        return n;
    }

    /** The number of possible games after a few moves is known exactly: any wrong rule shows. */
    @Test
    public void everyRuleOfMovement() {
        assertEquals(197_281, count(new ChessBoard(ChessBoard.START), 4));
        assertEquals(97_862, count(new ChessBoard("r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq -"), 3));
        assertEquals(43_238, count(new ChessBoard("8/2p5/3p4/KP5r/1R3p1k/8/4P1P1/8 w - -"), 4));
        assertEquals(9_467, count(new ChessBoard("r3k2r/Pppp1ppp/1b3nbN/nP6/BBP1P3/q4N2/Pp1P2PP/R2Q1RK1 w kq -"), 3));
        assertEquals(62_379, count(new ChessBoard("rnbq1k1r/pp1Pbppp/2p5/8/2B5/8/PPP1NnPP/RNBQK2R w KQ -"), 3));
    }

    @Test
    public void undoPutsEverythingBack() {
        ChessBoard b = new ChessBoard("r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq -");
        int[] before = b.at.clone();
        count(b, 3);
        assertArrayEquals(before, b.at);
        assertEquals(1, b.side);
    }

    private static int move(String m) { return m.charAt(0) - 'a' + ('8' - m.charAt(1)) * 8 | m.charAt(2) - 'a' + ('8' - m.charAt(3)) * 8 << 6; }

    @Test
    public void theBotSeesAMateAndAFreeQueen() {
        for (int level = 2; level < 5; level++) {
            ChessBot bot = new ChessBot(level, new Random(3));
            assertEquals(move("a1a8"), bot.choose(new ChessBoard("6k1/5ppp/8/8/8/8/5PPP/R5K1 w - -"), Collections.emptySet()));
            assertEquals(move("e4d5"), bot.choose(new ChessBoard("4k3/8/8/3q4/4P3/8/8/4K3 w - -"), Collections.emptySet()));
        }
        // Mate in two: a rook ladder
        ChessBoard b = new ChessBoard("7k/8/8/8/8/8/R7/1R4K1 w - -");
        for (int i = 0; i < 20 && b.moves(false).length > 0; i++) b.make(new ChessBot(3, new Random(1)).choose(b, new HashSet<>()));
        assertTrue(b.check(b.side));
    }

    @Test
    public void aStrongerLevelWins() {
        int points = 0;
        for (int g = 0; g < 4; g++) points += play(g % 2 == 0 ? 2 : 0, g % 2 == 0 ? 0 : 2, new Random(g)) * (g % 2 == 0 ? 1 : -1);
        assertTrue("" + points, points >= 3);
    }

    private static int play(int white, int black, Random r) {
        ChessBoard b = new ChessBoard(ChessBoard.START);
        for (int i = 0; i < 160; i++) {
            int m = new ChessBot(b.side > 0 ? white : black, r).choose(b, Collections.emptySet());
            if (m == 0) return b.check(b.side) ? -b.side : 0;
            b.make(m);
        }
        int sum = 0;
        for (int p : b.at) sum += p;
        return Integer.signum(sum);
    }

    @Test
    public void bareKingsAreADraw() {
        assertTrue(new ChessBoard("8/8/4k3/8/8/3BK3/8/8 w - -").bare());
        assertFalse(new ChessBoard("8/8/4k3/8/4P3/4K3/8/8 w - -").bare());
    }
}
