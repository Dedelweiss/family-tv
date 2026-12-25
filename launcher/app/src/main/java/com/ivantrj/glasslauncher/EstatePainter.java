package com.ivantrj.glasslauncher;

import android.graphics.Canvas;
import android.graphics.Paint;

import java.util.List;

/** Draws Nos villes: the squares around the screen, and the players in the middle. */
final class EstatePainter {

    static final int[] CITY_COLORS = {0xFF86BD68, 0xFFF08A2C, 0xFF2E86D1, 0xFFD94A7A, 0xFF7A5FE0};
    private static final float X = 56, Y = 64, STEP_X = 181, STEP_Y = 167, W = 173, H = 154;

    private final Look look;
    private final Party party;
    private final float[] shown = new float[Room.MAX_SEATS]; // the money counts up and down
    private final float[] rise = new float[Room.MAX_SEATS];
    private boolean fresh = true;

    EstatePainter(Look look, Party party) {
        this.look = look;
        this.party = party;
    }

    /** Clockwise from the top left corner. */
    private static float x(int i) { return X + STEP_X * (i <= 9 ? i : i <= 13 ? 9 : i <= 23 ? 23 - i : 0); }

    private static float y(int i) { return Y + STEP_Y * (i <= 9 ? 0 : i <= 13 ? i - 9 : i <= 23 ? 5 : 28 - i); }

    boolean moving(EstateGame g) {
        for (int p = 0; p < g.money.length; p++) if (shown[p] != g.money[p] || rise[p] != (p == g.turn ? 1 : 0)) return true;
        return false;
    }

    void draw(Canvas c, EstateGame g, Dice dice, Walker walker, int lit, float dt) {
        for (int i = 0; i < EstateBoard.SIZE; i++) square(c, g, i, i == lit);
        for (int p = 0; p < g.money.length; p++) if (p != g.turn && !g.out[p]) pawn(c, g, p, 74);
        if (!g.out[g.turn]) {
            if (walker.walking()) walkingPawn(c, g, walker);
            else pawn(c, g, g.turn, 96);
        }
        players(c, g, dt);
        String round = g.limit > 0 ? "Tour " + Math.min(g.round, g.limit) + " sur " + g.limit : "Tour " + g.round;
        look.title(c, round, 540, 306, 44, g.round > 16 ? Look.CREAM : Look.INK, Paint.Align.LEFT); // night has come
        dice.draw(look, c, 276, 246, 96);
    }

    // ---------------------------------------------------------------- the board

    private void square(Canvas c, EstateGame g, int i, boolean lit) {
        EstateBoard.Square s = EstateBoard.SQUARES[i];
        EstateProperty own = g.property;
        float x = x(i), y = y(i);
        boolean land = s.kind == EstateBoard.Kind.LAND, taken = own.owner[i] != EstateGame.BANK;
        int face = own.mortgaged[i] ? 0xFFB9AE96 : s.buyable() ? Look.CREAM : Look.SLAB, ink = Look.readableOn(face);
        look.block(c, x, y, W, H, 10, face);
        if (land) look.rect(c, x, y, W, 26, CITY_COLORS[s.group]);
        String icon = icon(s, i);
        if (icon != null) look.piece(c, icon, x + W - 50, y + H - (s.price > 0 ? 30 : 8), s.kind == EstateBoard.Kind.LINE ? 88 : s.kind == EstateBoard.Kind.TAX ? 70 : 90);
        List<String> name = look.wrap(s.name, 27, W - 14);
        for (int k = 0; k < name.size(); k++) look.say(c, name.get(k), x + 10, y + 54 + k * 28, 27, ink, Paint.Align.LEFT);
        if (taken) look.rect(c, x, y + H - 34, W, 34, Look.PLAYERS[own.owner[i]]);
        if (s.price > 0) {
            String price = own.mortgaged[i] ? "hypothéqué" : taken ? own.rent(i) + " €" : s.price + " €";
            int color = taken ? Look.readableOn(Look.PLAYERS[own.owner[i]]) : ink;
            look.title(c, price, x + W - 10, y + H - 7, 27, color, Paint.Align.RIGHT);
        }
        buildings(c, own.buildings[i], x, y);
        if (lit) look.frame(c, x, y, W, H, 8, Look.CREAM);
    }

    /** They stand on the coloured edge, and stick out of the board. */
    private void buildings(Canvas c, int n, float x, float y) {
        if (n == EstateBoard.HOTEL) look.piece(c, "hotel", x + W - 44, y + 28, 88);
        else for (int h = 0; h < n; h++) look.piece(c, "house", x + 24 + h * 42, y + 28, 60);
    }

    private static String icon(EstateBoard.Square s, int i) {
        switch (s.kind) {
            case GO: return "start";
            case CARD: return "card";
            case JAIL: return "prison";
            case REST: return "beach";
            case POLICE: return "police";
            case TAX: return i == 16 ? "tax" : "luggage";
            case LINE: return i == 4 ? "train2" : i == 12 ? "train4" : "plane";
            default: return null;
        }
    }

    // ---------------------------------------------------------------- the pawns

    /** Those on the same square share its width. */
    private void pawn(Canvas c, EstateGame g, int player, float size) {
        int at = g.pos[player], rank = 0, count = 0;
        for (int p = 0; p < g.pos.length; p++) {
            if (g.out[p] || g.pos[p] != at) continue;
            if (p < player) rank++;
            count++;
        }
        float room = W - 76, px = x(at) + 40 + (count == 1 ? 0 : Math.min(48, room / (count - 1)) * rank);
        stand(c, party.pawn(player), px, y(at) + H - 22, size);
    }

    private void walkingPawn(Canvas c, EstateGame g, Walker w) {
        float t = w.part(), px = x(w.last()) + (x(w.next()) - x(w.last())) * t, py = y(w.last()) + (y(w.next()) - y(w.last())) * t;
        look.footing(c, px + 40, py + H - 22, 96);
        look.piece(c, party.pawn(g.turn), px + 40, py + H - 22 - (float) Math.sin(t * Math.PI) * 44, 96);
    }

    private void stand(Canvas c, String pawn, float x, float floor, float size) {
        look.footing(c, x, floor, size);
        look.piece(c, pawn, x, floor, size);
    }

    // ---------------------------------------------------------------- the players

    private void players(Canvas c, EstateGame g, float dt) {
        int n = g.money.length;
        float step = n > 4 ? 88 : 112, h = step - 26;
        for (int p = 0; p < n; p++) {
            shown[p] = fresh ? g.money[p] : GameScreen.ease(shown[p], g.money[p], dt, 160);
            if (Math.abs(shown[p] - g.money[p]) < .5f) shown[p] = g.money[p];
            rise[p] = GameScreen.ease(rise[p], p == g.turn ? 1 : 0, dt, 70);
            float top = 372 + p * step, w = 500 + 40 * rise[p];
            int face = Look.mix(Look.SLAB, Look.PLAYERS[p], rise[p]), ink = Look.readableOn(face);
            look.block(c, 276, top, w, h, 14, face);
            look.rect(c, 276, top, 14, h, Look.PLAYERS[p]);
            look.piece(c, party.pawn(p), 340, top + h - 2, h + 24);
            look.titleFit(c, g.names[p], 392, top + h * .5f + 14, 42, 200, ink, Paint.Align.LEFT);
            String money = g.out[p] ? "parti" : BlocksPainter.points(Math.round(shown[p])) + " €";
            look.title(c, money, 276 + w - 20, top + h * .5f + 14, 42, ink, Paint.Align.RIGHT);
            if (g.jail[p] > 0) look.piece(c, "prison", 276 + w - 190, top + h - 4, h);
            float chip = 392;
            for (int i : g.property.ownedBy(p)) {
                int group = EstateBoard.SQUARES[i].group;
                look.rect(c, chip, top + h - 12, 15, 8, group < 0 ? Look.CREAM : CITY_COLORS[group]);
                chip += 19;
            }
        }
        fresh = false;
    }

    void drawChoices(Canvas c, Choices choices) { choices.drawInside(look, c, 880, 542, 740); }
}
