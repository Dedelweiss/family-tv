package com.ivantrj.glasslauncher;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.KeyEvent;

/** Every setting of a way to play, one a line, with all its values in sight. */
final class TuneSheet {

    private static final float X = 96, TOP = 206, ROW = 104, STEP = 116, FOOT = 926;

    private final Look look;
    private final Way way;
    private final Runnable close;
    private int at;
    private boolean reset; // on the last line, the block on the left

    TuneSheet(Look look, Way way, Runnable close) {
        this.look = look;
        this.way = way;
        this.close = close;
    }

    void paint(Canvas c) {
        look.solidTitle(c, way.name, X, 150, 110, Look.INK, Look.PLAYERS[0]);
        SetupScreen.Option[] o = way.useful();
        for (int i = 0; i < o.length; i++) OptionRow.draw(look, c, o[i], TOP + STEP * i, ROW, at == i);
        boolean last = at == o.length;
        if (way.changed()) button(c, "Remettre comme au départ", X, 760, last && reset, Look.PLAYERS[1]);
        button(c, "C'est bon", 1324, 500, last && !reset, Look.PLAYERS[0]);
        look.say(c, last ? reset ? "Les réglages prévus pour cette façon de jouer." : "Gardé pour les prochaines parties." : "Gauche et droite pour changer, haut et bas pour passer d'une ligne à l'autre.", X, 1056, 32, Look.CREAM, Paint.Align.LEFT);
    }

    private void button(Canvas c, String name, float x, float w, boolean on, int color) {
        int face = on ? color : Look.SLAB;
        look.block(c, x, on ? FOOT - 6 : FOOT, w, 78, 16, face);
        look.titleFit(c, name, x + 32, (on ? FOOT - 6 : FOOT) + 55, 46, w - 60, Look.readableOn(face), Paint.Align.LEFT);
    }

    void onKey(int key) {
        SetupScreen.Option[] o = way.useful();
        boolean last = at == o.length;
        if (key == KeyEvent.KEYCODE_DPAD_UP) at = Math.max(0, at - 1);
        else if (key == KeyEvent.KEYCODE_DPAD_DOWN) at = Math.min(o.length, at + 1);
        else if (last && key == KeyEvent.KEYCODE_DPAD_CENTER) finish();
        else if (last) reset = key == KeyEvent.KEYCODE_DPAD_LEFT && way.changed();
        else OptionRow.onKey(o[at], key);
        if (at < way.useful().length) reset = false;
    }

    private void finish() {
        if (!reset) {
            close.run();
            return;
        }
        way.reset();
        reset = false;
        at = way.useful().length; // there may be more or fewer lines now
    }
}
