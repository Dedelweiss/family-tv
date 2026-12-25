package com.ivantrj.glasslauncher;

import java.util.Random;
import java.util.Set;

/**
 * Plays chess at five levels. Alpha-beta by growing depth, small enough for a TV stick; the weak
 * levels look less far and misjudge on purpose, so that a beginner can win.
 */
final class ChessBot {

    static final String[] LEVELS = {"Débutant", "Facile", "Moyen", "Fort", "Expert"};
    private static final int[] DEPTH = {1, 2, 3, 4, 12}, NOISE = {260, 90, 25, 6, 0}, TIME = {500, 1000, 2000, 3000, 5000};
    private static final int[] VALUE = {0, 100, 320, 330, 500, 900, 0};
    private static final int MATE = 100_000;

    private final int level;
    private final Random random;
    private ChessBoard b;
    private long until;
    private boolean late;

    ChessBot(int level, Random random) {
        this.level = level;
        this.random = random;
    }

    /** The move it plays, or 0 when there is none. {@code seen}: positions already met, worth a draw. */
    int choose(ChessBoard board, Set<String> seen) {
        b = new ChessBoard(board);
        until = System.nanoTime() + TIME[level] * 1_000_000L;
        late = false;
        int[] moves = b.moves(false);
        if (moves.length == 0) return 0;
        sort(moves);
        int[] slip = new int[moves.length];
        for (int i = 0; i < slip.length; i++) slip[i] = (int) (random.nextGaussian() * NOISE[level]);
        int best = moves[0];
        for (int depth = 1; depth <= DEPTH[level] && !late; depth++) best = round(moves, slip, depth, seen, best);
        return best;
    }

    /** One more half-move ahead; an unfinished round only counts for the moves it has compared. */
    private int round(int[] moves, int[] slip, int depth, Set<String> seen, int before) {
        int best = before, top = -MATE * 2, wide = NOISE[level] * 4;
        for (int i = 0; i < moves.length; i++) {
            b.make(moves[i]);
            int score = seen.contains(b.position()) ? 0 : -search(depth - 1, -MATE * 2, -top + wide, 1);
            b.undo(moves[i]);
            if (late) return best;
            score += Math.abs(score) > MATE / 2 && level > 0 ? 0 : slip[i]; // a mate is not missed
            if (score > top) {
                top = score;
                best = moves[i];
                for (int k = i; k > 0; k--) { // looked at first next time
                    int m = moves[k], s = slip[k];
                    moves[k] = moves[k - 1];
                    slip[k] = slip[k - 1];
                    moves[k - 1] = m;
                    slip[k - 1] = s;
                }
            }
        }
        return best;
    }

    private int search(int depth, int low, int high, int ply) {
        if (System.nanoTime() > until) late = true;
        if (late) return 0;
        boolean check = b.check(b.side);
        if (check && ply < 20) depth++;
        if (depth <= 0) return calm(low, high, 0);
        int[] moves = b.moves(false);
        if (moves.length == 0) return check ? ply - MATE : 0;
        sort(moves);
        for (int m : moves) {
            b.make(m);
            int score = -search(depth - 1, -high, -low, ply + 1);
            b.undo(m);
            if (score >= high) return score;
            low = Math.max(low, score);
        }
        return low;
    }

    /** Finishes the exchanges before judging. */
    private int calm(int low, int high, int ply) {
        int still = judge();
        if (still >= high || ply > 6) return still;
        low = Math.max(low, still);
        int[] moves = b.moves(true);
        sort(moves);
        for (int m : moves) {
            b.make(m);
            int score = -calm(-high, -low, ply + 1);
            b.undo(m);
            if (score >= high) return score;
            low = Math.max(low, score);
        }
        return low;
    }

    /** The best captures first: a pawn taking a queen before a queen taking a pawn. */
    private void sort(int[] moves) {
        int[] worth = new int[moves.length];
        for (int i = 0; i < moves.length; i++) {
            int m = moves[i], taken = Math.abs(b.at[ChessBoard.to(m)]);
            int w = VALUE[ChessBoard.promotion(m)] + (taken > 0 ? VALUE[taken] * 10 - VALUE[Math.abs(b.at[ChessBoard.from(m)])] : 0), k = i;
            for (; k > 0 && worth[k - 1] < w; k--) {
                worth[k] = worth[k - 1];
                moves[k] = moves[k - 1];
            }
            worth[k] = w;
            moves[k] = m;
        }
    }

    // ---------------------------------------------------------------- judging a position

    /** For the side to move. */
    private int judge() {
        int sum = 0, army = 0;
        for (int p : b.at) if (Math.abs(p) != ChessBoard.PAWN) army += VALUE[Math.abs(p)];
        for (int sq = 0; sq < 64; sq++) {
            int p = b.at[sq];
            if (p == 0) continue;
            int color = p > 0 ? 1 : -1;
            sum += color * (VALUE[p * color] + place(p * color, color > 0 ? sq : sq ^ 56, army < 2600));
        }
        return sum * b.side;
    }

    /** What the square is worth, seen from white. */
    private static int place(int piece, int sq, boolean ending) {
        int row = sq >> 3, col = sq & 7, away = Math.max(Math.abs(2 * row - 7), Math.abs(2 * col - 7)) / 2; // 0 in the centre, 3 on the rim
        switch (piece) {
            case ChessBoard.PAWN: return (6 - row) * (6 - row) * (ending ? 4 : 2) + (col > 1 && col < 6 ? (6 - row) * 5 : 0) - (row == 6 && (col == 3 || col == 4) ? 18 : 0);
            case ChessBoard.KNIGHT: return 24 - 18 * away;
            case ChessBoard.BISHOP: return 14 - 8 * away - (row == 7 ? 8 : 0);
            case ChessBoard.ROOK: return row == 1 ? 18 : col == 3 || col == 4 ? 6 : 0;
            case ChessBoard.QUEEN: return 6 - 3 * away;
            default: return ending ? 30 - 14 * away : row == 7 ? col == 6 || col == 2 ? 34 : col == 7 || col < 2 ? 22 : 0 : -28 * (7 - row);
        }
    }
}
