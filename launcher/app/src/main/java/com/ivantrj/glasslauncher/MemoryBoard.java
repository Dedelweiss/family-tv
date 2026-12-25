package com.ivantrj.glasslauncher;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.KeyEvent;

import java.util.List;

/** Draws the cards and the players. Card backs are numbered, so anyone can call one out. */
final class MemoryBoard {

    private static final float LEFT = 520, RIGHT = 1840, TOP = 90, BOTTOM = 1010, GAP = 26;

    private final Look look;
    private final MemoryGame game;
    private final Party party;
    private final List<Bitmap> pictures;
    private final int columns, rows;
    private final float side, x0, y0;
    private final float[] turned;  // 0 back, 1 picture
    private final float[] lift;    // 1 under the remote's focus
    private final float[] playerRise;
    int focus;

    MemoryBoard(Look look, MemoryGame game, List<Bitmap> pictures, Party party) {
        this.party = party;
        this.look = look;
        this.game = game;
        this.pictures = pictures;
        columns = game.cards.length == 12 ? 4 : 6;
        rows = game.cards.length / columns;
        side = Math.min((RIGHT - LEFT - GAP * (columns - 1)) / columns, (BOTTOM - TOP - GAP * (rows - 1)) / rows);
        x0 = LEFT + (RIGHT - LEFT - columns * side - (columns - 1) * GAP) / 2;
        y0 = TOP + (BOTTOM - TOP - rows * side - (rows - 1) * GAP) / 2;
        turned = new float[game.cards.length];
        lift = new float[game.cards.length];
        playerRise = new float[game.scores.length];
    }

    void move(int key) {
        int col = focus % columns, line = focus / columns;
        if (key == KeyEvent.KEYCODE_DPAD_LEFT && col > 0) focus--;
        else if (key == KeyEvent.KEYCODE_DPAD_RIGHT && col < columns - 1) focus++;
        else if (key == KeyEvent.KEYCODE_DPAD_UP && line > 0) focus -= columns;
        else if (key == KeyEvent.KEYCODE_DPAD_DOWN && line < rows - 1) focus += columns;
    }

    boolean moving() {
        for (int i = 0; i < turned.length; i++) {
            if (turned[i] != (game.faceUp(i) ? 1 : 0) || lift[i] != (i == focus ? 1 : 0)) return true;
        }
        for (int i = 0; i < playerRise.length; i++) if (playerRise[i] != (i == game.turn ? 1 : 0)) return true;
        return false;
    }

    void draw(Canvas c, float dt) {
        for (int i = 0; i < turned.length; i++) {
            float to = game.faceUp(i) ? 1 : 0;
            turned[i] = to > turned[i] ? Math.min(1, turned[i] + dt / 320) : Math.max(to, turned[i] - dt / 320);
            lift[i] = GameScreen.ease(lift[i], i == focus ? 1 : 0, dt, 45);
            if (i != focus) card(c, i);
        }
        card(c, focus); // on top of its neighbours
        for (int i = 0; i < playerRise.length; i++) {
            playerRise[i] = GameScreen.ease(playerRise[i], i == game.turn ? 1 : 0, dt, 70);
            player(c, i);
        }
    }

    private void card(Canvas c, int i) {
        float x = x0 + i % columns * (side + GAP), y = y0 + i / columns * (side + GAP) - 10 * lift[i];
        // The card turns around its middle: it narrows, changes face, then widens
        double angle = turned[i] * Math.PI;
        boolean picture = turned[i] > .5f;
        int by = game.foundBy[i];
        c.save();
        c.scale((float) Math.max(.02, Math.abs(Math.cos(angle))), 1, x + side / 2, y);
        look.block(c, x, y, side, side, 10 + 10 * lift[i], by >= 0 ? Look.PLAYERS[by] : 0xFF12392F);
        if (picture) {
            float edge = by >= 0 ? 12 : 6;
            look.picture(c, pictures.get(game.cards[i]), x + edge, y + edge, side - 2 * edge, 1);
        } else {
            look.title(c, String.valueOf(i + 1), x + side / 2, y + side * .64f, side * .42f, Look.CREAM, Paint.Align.CENTER);
        }
        if (i == focus) look.frame(c, x, y, side, side, 9, Look.CREAM);
        c.restore();
    }

    private void player(Canvas c, int i) {
        float slot = 230, floor = BOTTOM - (playerRise.length - 1 - i) * slot, h = 150 + 30 * playerRise[i];
        int color = Look.PLAYERS[i], face = Look.mix(0xFF12392F, color, playerRise[i]), ink = Look.readableOn(face);
        boolean alone = playerRise.length == 1;
        float w = 330;
        look.block(c, 90, floor - h, w, h, 22, face);
        look.rect(c, 90, floor - 10, w, 10, color);
        look.piece(c, party.pawn(i), 160, floor - 12, 116);
        look.titleFit(c, alone ? "Essais" : party.names[i], 112, floor - h + 50, 40, w - 40, ink, Paint.Align.LEFT);
        look.title(c, String.valueOf(alone ? game.tries : game.scores[i]), 90 + w - 28, floor - 38, 100, ink, Paint.Align.RIGHT);
    }
}
