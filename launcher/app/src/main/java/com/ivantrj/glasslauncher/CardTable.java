package com.ivantrj.glasslauncher;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

import java.util.List;

/** What the card games share: the players' plates, the hand at the foot of the screen, and a card in flight. */
final class CardTable {

    static final int GOLD = 0xFFFFC765, FELT = 0xFF1F6A57;
    static final float ROW_Y = 56, PLATE_H = 104;
    private static final float HAND_Y = 836, FLIGHT_MS = 340;

    final Look look;
    final CardPainter cards;
    final Party party;
    private final float[] lit;
    private final Path arrow = new Path();
    private float[] flight; // from x, y and size to x, y and size
    private int flying;
    private float flown = 1;

    CardTable(Look look, Party party) {
        this.look = look;
        this.party = party;
        cards = new CardPainter(look);
        lit = new float[party.size()];
    }

    // ---------------------------------------------------------------- the players

    private float step() { return Math.min(360, 1728f / party.size()); }

    /** Everybody side by side at the top. */
    float rowX(int i) { return 960 - step() * party.size() / 2 + i * step(); }

    /** In the row, with the backs of the cards held; an arrow says who comes next, {@code way} 0 for none. */
    void inRow(Canvas c, int i, int turn, int held, String note, int way, float dt) {
        float x = rowX(i), w = step() - 34;
        int backs = Math.min(9, held);
        float gap = Math.min(30, (w - 90) / Math.max(1, backs - 1));
        for (int k = 0; k < backs; k++) cards.card(c, -1, x + 14 + k * gap, ROW_Y + PLATE_H - 22, .5f, 1); // behind the plate
        plate(c, i, x, ROW_Y, w, i == turn, held, note, dt);
        if (i != turn || way == 0) return;
        float ax = way > 0 ? x + w + 2 : x - 6, ay = ROW_Y + PLATE_H / 2, d = 22 * way;
        arrow.rewind();
        arrow.moveTo(ax, ay - 24);
        arrow.lineTo(ax + d, ay);
        arrow.lineTo(ax, ay + 24);
        arrow.close();
        look.shape(c, arrow, GOLD);
    }

    /** {@code number}: what is written large on the right, or -1. */
    void plate(Canvas c, int i, float x, float y, float w, boolean on, int number, String note, float dt) {
        lit[i] = GameScreen.ease(lit[i], on ? 1 : 0, dt, 80);
        int face = Look.mix(Look.SLAB, Look.player(i), lit[i]), ink = Look.readableOn(face);
        look.block(c, x, y, w, PLATE_H, 14, face);
        look.piece(c, party.pawn(i), x + 50, y + 98, 108);
        look.titleFit(c, party.names[i], x + 104, y + 46, 40, w - (number < 0 ? 120 : 182), ink, Paint.Align.LEFT);
        look.say(c, look.cut(note, 25, w - 118), x + 104, y + 84, 25, ink, Paint.Align.LEFT);
        if (number >= 0) look.title(c, String.valueOf(number), x + w - 16, y + 52, 52, number == 1 && lit[i] < .5f ? GOLD : ink, Paint.Align.RIGHT);
    }

    boolean moving(int turn) {
        for (int i = 0; i < lit.length; i++) if (lit[i] != (i == turn ? 1 : 0)) return true;
        return flying();
    }

    // ---------------------------------------------------------------- a card in flight

    void fly(int card, float... way) {
        flying = card;
        flight = way;
        flown = 0;
    }

    boolean flying() { return flown < 1; }

    /** The card on its way, or -1: its place on the pile stays empty until it lands. */
    int inFlight() { return flying() ? flying : -1; }

    void flight(Canvas c, float dt) {
        if (!flying()) return;
        flown = Math.min(1, flown + dt / FLIGHT_MS);
        float t = 1 - (1 - flown) * (1 - flown);
        cards.card(c, flying, mix(0, t), mix(1, t) - 60 * (float) Math.sin(Math.PI * t), mix(2, t), flying < 0 ? 1 : Math.min(1, .3f + t));
    }

    private float mix(int i, float t) { return flight[i] + (flight[i + 3] - flight[i]) * t; }

    // ---------------------------------------------------------------- the hand

    /**
     * The hand of whoever plays with the remote, then its buttons one above the other. {@code can} is null while
     * the others play; {@code chosen} counts the cards, then the buttons.
     */
    void hand(Canvas c, List<Integer> hand, List<Integer> can, int chosen, String[] buttons) {
        float room = 1400, gap = hand.size() < 2 ? 0 : Math.min(CardPainter.W + 14, (room - CardPainter.W) / (hand.size() - 1));
        float wide = CardPainter.W + gap * (hand.size() - 1), x = Math.min(960 - wide / 2, 96 + room - wide); // clear of the buttons
        for (int i = 0; i < hand.size(); i++) {
            boolean may = can != null && can.contains(hand.get(i)), on = i == chosen;
            float y = HAND_Y - (on ? 52 : may ? 20 : 0);
            cards.face(c, hand.get(i), x + i * gap, y);
            if (can != null && !can.isEmpty() && !may) look.rect(c, x + i * gap, y, CardPainter.W, CardPainter.H, Look.alpha(Look.INK, .42f));
            if (on) look.frame(c, x + i * gap, y, CardPainter.W, CardPainter.H, 7, GOLD);
        }
        float h = buttons.length > 2 ? 52 : 84, step = h + 12, top = 930 - step * buttons.length / 2;
        for (int i = 0; i < buttons.length; i++) {
            boolean on = chosen == hand.size() + i;
            int face = on ? GOLD : Look.SLAB;
            look.block(c, 1536, top + i * step, 288, h, 12, face);
            look.titleFit(c, buttons[i], 1680, top + i * step + h * .68f, h * .5f, 256, Look.readableOn(face), Paint.Align.CENTER);
        }
    }
}
