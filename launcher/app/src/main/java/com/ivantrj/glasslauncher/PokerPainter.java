package com.ivantrj.glasslauncher;

import android.graphics.Canvas;
import android.graphics.Paint;

/** The poker table: up to six seats around the felt, the board and the pot in the middle. */
final class PokerPainter {

    private static final int WOOD = 0xFF6E3A24, FELT = 0xFF1F6A57, GOLD = 0xFFFFC765;
    /** Seats clockwise from the bottom: which are taken by how many players. */
    private static final int[][] SEATS = {{0, 3}, {0, 2, 4}, {0, 2, 3, 4}, {0, 1, 2, 4, 5}, {0, 1, 2, 3, 4, 5}};
    private static final float[] CENTRE = {960, 330, 330, 960, 1590, 1590};
    private static final float PLATE_W = 380, PLATE_H = 96, TOP = 30, BOTTOM = 950, SMALL = .72f, BIG = .95f, BOARD_X = 532, BOARD_Y = 384, STEP = 176;

    private final Look look;
    private final CardPainter cards;
    private final Party party;
    private final float[] turned = new float[5], lit; // the board being turned over, the seat that speaks
    String news = "";
    String[] said;

    PokerPainter(Look look, Party party) {
        this.look = look;
        this.party = party;
        cards = new CardPainter(look);
        lit = new float[party.size()];
        said = new String[party.size()];
    }

    void deal() {
        java.util.Arrays.fill(turned, 0);
        java.util.Arrays.fill(said, "");
    }

    boolean moving(PokerGame g) {
        for (int i = 0; i < 5; i++) if (i < g.shown && turned[i] < 1) return true;
        for (int i = 0; i < g.n; i++) if (lit[i] != (i == g.turn ? 1 : 0)) return true;
        return false;
    }

    /** {@code seen}: whose cards may be looked at; {@code mine}: who holds the remote, or -1. */
    void draw(Canvas c, PokerGame g, boolean[] seen, int mine, float dt) {
        look.shadow(c, 56, 1000, 1760, 40);
        look.block(c, 56, 92, 1760, 908, 36, WOOD);
        look.rect(c, 80, 116, 1712, 860, FELT);
        look.frame(c, 104, 140, 1664, 812, 3, 0xFF3AA893);
        boolean[][] used = new boolean[g.n][];
        boolean[] onBoard = new boolean[5];
        if (g.over && g.playing() > 1) for (int i = 0; i < g.n; i++) if (g.won[i] > 0) {
            int[] seven = {g.hole[i][0], g.hole[i][1], g.board[0], g.board[1], g.board[2], g.board[3], g.board[4]};
            used[i] = PokerHands.used(seven);
            for (int k = 0; k < 5; k++) onBoard[k] |= used[i][2 + k];
        }
        board(c, g, onBoard, dt);
        for (int i = 0; i < g.n; i++) seat(c, g, i, seen[i], i == mine, used[i], dt);
        look.titleFit(c, news, 960, 354, 46, 720, Look.CREAM, Paint.Align.CENTER);
        look.piece(c, "chips", 214, 560, 150);
        look.title(c, BlocksPainter.points(g.pot()), 300, 508, 70, Look.CREAM, Paint.Align.LEFT);
        look.say(c, g.over ? "étaient au pot" : "au pot", 302, 550, 30, Look.CREAM, Paint.Align.LEFT);
        look.title(c, g.blind / 2 + " et " + g.blind, 1440, 508, 46, Look.CREAM, Paint.Align.LEFT);
        look.say(c, "mises forcées, donne " + g.hands, 1440, 550, 28, Look.CREAM, Paint.Align.LEFT);
    }

    private void board(Canvas c, PokerGame g, boolean[] used, float dt) {
        for (int i = 0; i < 5; i++) {
            float x = BOARD_X + i * STEP;
            if (i >= g.shown) {
                cards.empty(c, x, BOARD_Y, -1);
                continue;
            }
            if (i == 0 || turned[i - 1] > .5f) turned[i] = Math.min(1, turned[i] + dt / 380); // one after the other
            float y = BOARD_Y - (used[i] ? 14 : 0);
            cards.card(c, g.board[i], x, y, 1, turned[i]);
            if (used[i]) look.frame(c, x, y, CardPainter.W, CardPainter.H, 7, GOLD);
        }
    }

    private void seat(Canvas c, PokerGame g, int i, boolean seen, boolean mine, boolean[] used, float dt) {
        int at = SEATS[g.n - 2][i];
        boolean top = at > 1 && at < 5, gone = g.folded[i];
        lit[i] = GameScreen.ease(lit[i], i == g.turn ? 1 : 0, dt, 80);
        float cx = CENTRE[at], x = cx - PLATE_W / 2, y = top ? TOP : BOTTOM, size = mine ? BIG : SMALL;
        float w = CardPainter.W * size, h = CardPainter.H * size, cardY = top ? y + PLATE_H + 18 : y - 28 - h;
        if (!gone) for (int k = 0; k < 2; k++) {
            float cardX = x + k * (w + 10);
            cards.card(c, seen ? g.hole[i][k] : -1, cardX, cardY, size, 1);
            if (used != null && used[k]) look.frame(c, cardX, cardY, w, h, 6, GOLD);
        }
        int gain = g.over ? g.won[i] : 0, bet = g.over ? 0 : g.bet[i];
        float side = x + 2 * w + 34, middle = cardY + h / 2;
        if (gain > 0) look.titleFit(c, "+" + BlocksPainter.points(gain), side, middle + 20, 56, 126, GOLD, Paint.Align.LEFT);
        else if (bet > 0) {
            look.piece(c, "chips", side + 34, middle + 14, 78);
            look.titleFit(c, BlocksPainter.points(bet), side, middle + 58, 42, 150, Look.CREAM, Paint.Align.LEFT);
        }
        int face = Look.mix(gone ? 0xFF0F2C25 : Look.SLAB, Look.player(i), lit[i]), ink = Look.readableOn(face);
        look.block(c, x, y, PLATE_W, PLATE_H, 14, face);
        look.piece(c, party.pawn(i), x + 56, y + 92, 112);
        look.titleFit(c, party.names[i], x + 116, y + 42, 38, 170, gone ? Look.alpha(ink, .55f) : ink, Paint.Align.LEFT);
        look.say(c, look.cut(said[i], 26, 250), x + 116, y + 78, 26, gone ? Look.alpha(ink, .55f) : ink, Paint.Align.LEFT);
        look.title(c, BlocksPainter.points(g.stack[i]), x + PLATE_W - 14, y + 42, 38, ink, Paint.Align.RIGHT);
        if (i == g.dealer) {
            look.dot(c, x + PLATE_W, y + PLATE_H - 6, 23, Look.CREAM);
            look.title(c, "D", x + PLATE_W, y + PLATE_H + 5, 30, Look.INK, Paint.Align.CENTER);
        }
    }

    /** The answers side by side under the board. */
    void buttons(Canvas c, String[] labels, int chosen) {
        float w = Math.min(320, 1640f / labels.length), x = 960 - w * labels.length / 2;
        for (int i = 0; i < labels.length; i++) {
            int face = i == chosen ? GOLD : Look.SLAB;
            look.block(c, x + i * w, 626 - (i == chosen ? 6 : 0), w - 22, 72, 12, face);
            look.titleFit(c, labels[i], x + i * w + (w - 22) / 2, 675 - (i == chosen ? 6 : 0), 38, w - 46, Look.readableOn(face), Paint.Align.CENTER);
        }
    }
}
