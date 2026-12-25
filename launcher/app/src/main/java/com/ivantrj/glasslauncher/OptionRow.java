package com.ivantrj.glasslauncher;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.KeyEvent;

/** A setting on one line: its name, what it does, and all its values in sight. */
final class OptionRow {

    private static final float X = 96, W = 1728, VALUES = 900;

    private OptionRow() {}

    static void draw(Look look, Canvas c, SetupScreen.Option o, float y, float h, boolean on) {
        int face = on ? Look.PLAYERS[1] : Look.SLAB, ink = Look.readableOn(face);
        float middle = y + h / 2;
        look.block(c, X, y, W, h, 12, face);
        look.titleFit(c, o.name, X + 32, middle + (o.hint.isEmpty() ? 16 : -2), 46, VALUES - X - 60, ink, Paint.Align.LEFT);
        look.say(c, look.cut(o.hint.trim(), 28, VALUES - X - 56), X + 32, middle + 34, 28, ink, Paint.Align.LEFT);
        float w = (X + W - 24 - VALUES) / o.values.length;
        for (int i = 0; i < o.values.length; i++) {
            float x = VALUES + w * i;
            boolean chosen = i == o.index;
            if (chosen) look.rect(c, x, y + 16, w - 8, h - 32, on ? Look.INK : Look.CREAM);
            look.titleFit(c, o.values[i], x + (w - 8) / 2, middle + 14, 40, w - 32, chosen ? on ? Look.CREAM : Look.INK : ink, Paint.Align.CENTER);
        }
    }

    /** Left and Right change the value; OK goes round them. */
    static void onKey(SetupScreen.Option o, int key) {
        int last = o.values.length - 1;
        if (key == KeyEvent.KEYCODE_DPAD_LEFT) o.index = Math.max(0, o.index - 1);
        else if (key == KeyEvent.KEYCODE_DPAD_RIGHT) o.index = Math.min(last, o.index + 1);
        else if (key == KeyEvent.KEYCODE_DPAD_CENTER) o.index = o.index == last ? 0 : o.index + 1;
    }
}
