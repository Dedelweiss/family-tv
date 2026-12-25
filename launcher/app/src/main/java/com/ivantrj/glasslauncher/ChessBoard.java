package com.ivantrj.glasslauncher;

import java.util.Arrays;

/**
 * Chess: the pieces and every legal move. Squares run from 0 (a8) to 63 (h1); a piece is 1 to 6,
 * negative for black; a move is from | to << 6 | promotion << 12.
 */
final class ChessBoard {

    static final int PAWN = 1, KNIGHT = 2, BISHOP = 3, ROOK = 4, QUEEN = 5, KING = 6;
    static final String START = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq -";
    private static final int[][] JUMPS = {{1, 2}, {2, 1}, {-1, 2}, {-2, 1}, {1, -2}, {2, -1}, {-1, -2}, {-2, -1}};
    private static final int[][] RAYS = {{0, 1}, {1, 0}, {0, -1}, {-1, 0}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}}; // straight, then diagonal

    final int[] at = new int[64];
    int side = 1, castle, passing = -1; // castle: 1 K, 2 Q, 4 k, 8 q; passing: square behind a pawn that just jumped
    private final int[] king = new int[3];
    private int[] past = new int[4 * 64]; // what undo needs: moved piece, captured, castle, passing
    private int depth;

    ChessBoard(String fen) {
        String[] p = fen.split(" ");
        int sq = 0;
        for (char c : p[0].toCharArray()) {
            if (Character.isDigit(c)) sq += c - '0';
            else if (c != '/') put(sq++, "PNBRQK".indexOf(Character.toUpperCase(c)) + 1, Character.isUpperCase(c) ? 1 : -1);
        }
        side = p[1].equals("w") ? 1 : -1;
        for (int i = 0; i < 4; i++) if (p[2].indexOf("KQkq".charAt(i)) >= 0) castle |= 1 << i;
        if (!p[3].equals("-")) passing = p[3].charAt(0) - 'a' + ('8' - p[3].charAt(1)) * 8;
    }

    ChessBoard(ChessBoard o) {
        System.arraycopy(o.at, 0, at, 0, 64);
        System.arraycopy(o.king, 0, king, 0, 3);
        side = o.side;
        castle = o.castle;
        passing = o.passing;
    }

    private void put(int sq, int piece, int color) {
        at[sq] = piece * color;
        if (piece == KING) king[color + 1] = sq;
    }

    static int from(int m) { return m & 63; }

    static int to(int m) { return m >> 6 & 63; }

    static int promotion(int m) { return m >> 12; }

    // ---------------------------------------------------------------- playing

    void make(int m) {
        int from = from(m), to = to(m), piece = at[from], taken = at[to];
        if (depth * 4 == past.length) past = Arrays.copyOf(past, past.length * 2);
        past[depth * 4] = piece;
        past[depth * 4 + 1] = taken;
        past[depth * 4 + 2] = castle;
        past[depth++ * 4 + 3] = passing;
        at[from] = 0;
        at[to] = promotion(m) > 0 ? promotion(m) * side : piece;
        if (piece == PAWN * side && to == passing) at[to + 8 * side] = 0;
        passing = piece == PAWN * side && Math.abs(to - from) == 16 ? (from + to) / 2 : -1;
        if (piece == KING * side) {
            king[side + 1] = to;
            if (Math.abs(to - from) == 2) { // castling
                int corner = to > from ? to + 1 : to - 2;
                at[(from + to) / 2] = at[corner];
                at[corner] = 0;
            }
        }
        castle &= rights(from) & rights(to);
        side = -side;
    }

    private static int rights(int sq) {
        switch (sq) {
            case 60: return 12;
            case 63: return 14;
            case 56: return 13;
            case 4: return 3;
            case 7: return 11;
            case 0: return 7;
            default: return 15;
        }
    }

    void undo(int m) {
        side = -side;
        int from = from(m), to = to(m), piece = past[--depth * 4];
        at[from] = piece;
        at[to] = past[depth * 4 + 1];
        castle = past[depth * 4 + 2];
        passing = past[depth * 4 + 3];
        if (piece == PAWN * side && to == passing) at[to + 8 * side] = -PAWN * side;
        if (piece != KING * side) return;
        king[side + 1] = from;
        if (Math.abs(to - from) == 2) {
            int corner = to > from ? to + 1 : to - 2;
            at[corner] = at[(from + to) / 2];
            at[(from + to) / 2] = 0;
        }
    }

    boolean check(int color) { return attacked(king[color + 1], -color); }

    /** Could a piece of this colour take on that square? */
    private boolean attacked(int sq, int by) {
        int r = sq >> 3, c = sq & 7;
        for (int[] j : JUMPS) if (is(r + j[0], c + j[1], KNIGHT * by)) return true;
        if (is(r + by, c - 1, PAWN * by) || is(r + by, c + 1, PAWN * by)) return true;
        for (int d = 0; d < 8; d++) {
            int a = r + RAYS[d][0], b = c + RAYS[d][1];
            if (is(a, b, KING * by)) return true;
            while (((a | b) & ~7) == 0 && at[a * 8 + b] == 0) {
                a += RAYS[d][0];
                b += RAYS[d][1];
            }
            if (is(a, b, QUEEN * by) || is(a, b, (d < 4 ? ROOK : BISHOP) * by)) return true;
        }
        return false;
    }

    private boolean is(int r, int c, int piece) { return ((r | c) & ~7) == 0 && at[r * 8 + c] == piece; }

    // ---------------------------------------------------------------- moves

    private int[] list = new int[256];
    private int count;

    /** All of them, or only those that take or promote. */
    int[] moves(boolean onlyTakes) {
        count = 0;
        for (int sq = 0; sq < 64; sq++) if (at[sq] * side > 0) from(sq, Math.abs(at[sq]), onlyTakes);
        if (!onlyTakes) castling();
        int[] pseudo = Arrays.copyOf(list, count);
        int n = 0;
        for (int m : pseudo) {
            make(m);
            if (!check(-side)) pseudo[n++] = m;
            undo(m);
        }
        return Arrays.copyOf(pseudo, n);
    }

    private void from(int sq, int piece, boolean onlyTakes) {
        int r = sq >> 3, c = sq & 7;
        if (piece == PAWN) {
            pawn(sq, r, c, onlyTakes);
            return;
        }
        if (piece == KNIGHT) {
            for (int[] j : JUMPS) step(sq, r + j[0], c + j[1], onlyTakes);
            return;
        }
        for (int d = piece == BISHOP ? 4 : 0; d < (piece == ROOK ? 4 : 8); d++) {
            int a = r + RAYS[d][0], b = c + RAYS[d][1];
            while (step(sq, a, b, onlyTakes) && piece != KING) {
                a += RAYS[d][0];
                b += RAYS[d][1];
            }
        }
    }

    /** True when the square was free and the piece may slide further. */
    private boolean step(int sq, int r, int c, boolean onlyTakes) {
        if (((r | c) & ~7) != 0) return false;
        int there = at[r * 8 + c];
        if (there * side > 0) return false;
        if (there != 0 || !onlyTakes) list[count++] = sq | r * 8 + c << 6;
        return there == 0;
    }

    private void pawn(int sq, int r, int c, boolean onlyTakes) {
        int ahead = sq - 8 * side;
        if (at[ahead] == 0) {
            boolean last = ahead < 8 || ahead > 55;
            if (!onlyTakes || last) pawnTo(sq, ahead);
            if (!onlyTakes && r == (side > 0 ? 6 : 1) && at[ahead - 8 * side] == 0) pawnTo(sq, ahead - 8 * side);
        }
        if (c > 0 && (at[ahead - 1] * side < 0 || ahead - 1 == passing)) pawnTo(sq, ahead - 1);
        if (c < 7 && (at[ahead + 1] * side < 0 || ahead + 1 == passing)) pawnTo(sq, ahead + 1);
    }

    private void pawnTo(int sq, int to) {
        if (to > 7 && to < 56) list[count++] = sq | to << 6;
        else for (int p = QUEEN; p >= KNIGHT; p--) list[count++] = sq | to << 6 | p << 12;
    }

    private void castling() {
        int k = side > 0 ? 60 : 4, right = side > 0 ? 1 : 4;
        if ((castle & right * 3) == 0 || attacked(k, -side)) return;
        if ((castle & right) != 0 && at[k + 1] == 0 && at[k + 2] == 0 && !attacked(k + 1, -side)) list[count++] = k | k + 2 << 6;
        if ((castle & right * 2) != 0 && at[k - 1] == 0 && at[k - 2] == 0 && at[k - 3] == 0 && !attacked(k - 1, -side)) list[count++] = k | k - 2 << 6;
    }

    /** The same position, whoever got there and how: for draws by repetition. */
    String position() { return Arrays.toString(at) + side + ' ' + castle + ' ' + passing; }

    /** Neither side could ever give mate. */
    boolean bare() {
        int small = 0;
        for (int p : at) {
            int k = Math.abs(p);
            if (k == PAWN || k == ROOK || k == QUEEN) return false;
            if (k == KNIGHT || k == BISHOP) small++;
        }
        return small < 2;
    }
}
