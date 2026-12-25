package com.ivantrj.glasslauncher;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/** Playing cards in the family's colours, with the chess set as court. */
final class CardPainter {

    static final float W = 152, H = 212;
    private static final int RED = 0xFFD8402A, BLACK = 0xFF14322A, PAPER = 0xFFFFF6E4;
    private static final String[] RANKS = {"A", "2", "3", "4", "5", "6", "7", "8", "9", "10", "V", "D", "R"};
    private static final String[] COURT = {"knight", "queen", "king"};

    private final Look look;
    private final Path[] suits = {spade(), heart(), club(), diamond()};

    CardPainter(Look look) { this.look = look; }

    void face(Canvas c, int card, float x, float y) {
        int suit = card / 13, rank = card % 13, ink = Solitaire.red(card) ? RED : BLACK;
        look.block(c, x, y, W, H, 6, PAPER);
        look.title(c, RANKS[rank], x + 10, y + 46, 48, ink, Paint.Align.LEFT);
        suit(c, suit, x + W - 26, y + 28, 34);
        if (rank > 9) look.piece(c, COURT[rank - 10] + (Solitaire.red(card) ? 1 : 0), x + W / 2, y + H - 12, 142);
        else suit(c, suit, x + W / 2, y + 132, 92);
    }

    void back(Canvas c, float x, float y) {
        look.block(c, x, y, W, H, 6, PAPER);
        look.rect(c, x + 9, y + 9, W - 18, H - 18, 0xFF1F6A57);
        for (int i = 0; i < 4; i++) for (int k = 0; k < 3; k++) suit(c, (i + k) % 4, x + 38 + k * 38, y + 40 + i * 44, 24, 0xFF3AA893);
    }

    /** At another size, half turned over ({@code turn} from 0, its back, to 1); a card of -1 stays on its back. */
    void card(Canvas c, int card, float x, float y, float size, float turn) {
        float wide = Math.max(.04f, Math.abs((float) Math.cos(Math.PI * turn)));
        c.save();
        c.translate(x + W * size / 2, y);
        c.scale(size * wide, size);
        if (card < 0 || turn < .5f) back(c, -W / 2, 0);
        else face(c, card, -W / 2, 0);
        c.restore();
    }

    /** A suit on a small block of its own: the trump, or the suit asked for. */
    void emblem(Canvas c, int suit, float x, float y) {
        look.block(c, x, y, 150, 150, 16, PAPER);
        suit(c, suit, x + 75, y + 75, 104);
    }

    void empty(Canvas c, float x, float y, int suit) {
        look.rect(c, x, y, W, H, Look.alpha(Look.INK, .26f));
        if (suit >= 0) suit(c, suit, x + W / 2, y + H / 2, 84, Look.alpha(Look.CREAM, .4f));
    }

    private void suit(Canvas c, int suit, float x, float y, float size) { suit(c, suit, x, y, size, suit % 2 == 1 ? RED : BLACK); }

    private void suit(Canvas c, int suit, float x, float y, float size, int color) {
        c.save();
        c.translate(x, y);
        c.scale(size, size);
        look.shape(c, suits[suit], color);
        c.restore();
    }

    // Each fits a square of 1 around 0
    private static Path heart() {
        Path p = new Path();
        p.moveTo(0, .48f);
        p.cubicTo(-.2f, .22f, -.5f, .06f, -.5f, -.2f);
        p.cubicTo(-.5f, -.52f, -.1f, -.54f, 0, -.24f);
        p.cubicTo(.1f, -.54f, .5f, -.52f, .5f, -.2f);
        p.cubicTo(.5f, .06f, .2f, .22f, 0, .48f);
        return p;
    }

    private static Path spade() {
        Path p = new Path();
        p.moveTo(0, -.5f);
        p.cubicTo(-.2f, -.24f, -.48f, -.08f, -.48f, .16f);
        p.cubicTo(-.48f, .42f, -.14f, .42f, -.05f, .2f);
        p.lineTo(-.18f, .5f);
        p.lineTo(.18f, .5f);
        p.lineTo(.05f, .2f);
        p.cubicTo(.14f, .42f, .48f, .42f, .48f, .16f);
        p.cubicTo(.48f, -.08f, .2f, -.24f, 0, -.5f);
        return p;
    }

    private static Path club() {
        Path p = new Path();
        p.addCircle(0, -.25f, .235f, Path.Direction.CW);
        p.addCircle(-.25f, .1f, .235f, Path.Direction.CW);
        p.addCircle(.25f, .1f, .235f, Path.Direction.CW);
        p.addCircle(0, 0, .16f, Path.Direction.CW);
        p.moveTo(-.04f, 0);
        p.lineTo(.04f, 0);
        p.lineTo(.18f, .5f);
        p.lineTo(-.18f, .5f);
        p.close();
        return p;
    }

    private static Path diamond() {
        Path p = new Path();
        p.moveTo(0, -.5f);
        p.lineTo(.38f, 0);
        p.lineTo(0, .5f);
        p.lineTo(-.38f, 0);
        p.close();
        return p;
    }
}
