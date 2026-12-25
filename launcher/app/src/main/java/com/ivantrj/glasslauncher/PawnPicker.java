package com.ivantrj.glasslauncher;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.KeyEvent;

import java.util.function.IntConsumer;

/** Every pawn side by side: the family first, then the souvenirs. */
final class PawnPicker {

    private static final int COLUMNS = 8;
    private static final float X = 250, Y = 390, STEP = 178, ROW = 184;

    private final String title;
    private final IntConsumer done;
    private final Runnable cancel;
    private int at;

    PawnPicker(String title, int shape, IntConsumer done, Runnable cancel) {
        this.title = title;
        this.done = done;
        this.cancel = cancel;
        for (int i = 0; i < Party.SHAPES.length; i++) if (shape(i) == shape) at = i;
    }

    /** The first six are the souvenirs, known by their number in the saved games. */
    private static int shape(int place) { return (place + 6) % Party.SHAPES.length; }

    void onBack() { cancel.run(); }

    void onKey(int key) {
        int last = Party.SHAPES.length - 1;
        if (key == KeyEvent.KEYCODE_DPAD_LEFT) at = Math.max(0, at - 1);
        else if (key == KeyEvent.KEYCODE_DPAD_RIGHT) at = Math.min(last, at + 1);
        else if (key == KeyEvent.KEYCODE_DPAD_UP && at >= COLUMNS) at -= COLUMNS;
        else if (key == KeyEvent.KEYCODE_DPAD_DOWN && at + COLUMNS <= last) at += COLUMNS;
        else if (key == KeyEvent.KEYCODE_DPAD_CENTER) done.accept(shape(at));
    }

    void draw(Look look, Canvas c) {
        look.rect(c, 0, 0, Look.W, Look.H, Look.alpha(Look.INK, .62f));
        look.block(c, X - 50, 230, 1520, 740, 26, Look.SLAB);
        look.titleFit(c, title, X, 340, 84, 1400, Look.CREAM, Paint.Align.LEFT);
        for (int i = 0; i < Party.SHAPES.length; i++) {
            float x = X + i % COLUMNS * STEP, y = Y + i / COLUMNS * ROW;
            if (i == at) look.rect(c, x, y - 18, STEP - 10, ROW - 6, Look.PLAYERS[1]);
            look.piece(c, Party.SHAPES[shape(i)] + i % 6, x + (STEP - 10) / 2, y + 156, i == at ? 168 : 148);
        }
    }
}
