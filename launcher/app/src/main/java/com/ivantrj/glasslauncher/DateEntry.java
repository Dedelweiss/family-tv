package com.ivantrj.glasslauncher;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.KeyEvent;

import java.time.Month;
import java.util.function.IntConsumer;

/** A day and a month chosen with the arrows. The year is nobody's business. */
final class DateEntry {

    private static final int DAY = 0, MONTH = 1, SAVE = 2, NONE = 3;

    private final String title;
    private final IntConsumer done; // month x 100 + day, 0 for no date
    private final Runnable cancel;
    private final boolean known;
    private int day, month, at;

    DateEntry(String title, int born, IntConsumer done, Runnable cancel) {
        this.title = title;
        this.done = done;
        this.cancel = cancel;
        known = born > 0;
        day = known ? born % 100 : 1;
        month = known ? born / 100 : 1;
    }

    private int longest() { return Month.of(month).maxLength(); }

    void onBack() { cancel.run(); }

    /** Holding the key goes through the days. */
    void onKey(int key, boolean repeat) {
        int turn = key == KeyEvent.KEYCODE_DPAD_UP ? 1 : key == KeyEvent.KEYCODE_DPAD_DOWN ? -1 : 0;
        if (key == KeyEvent.KEYCODE_DPAD_LEFT) at = Math.max(DAY, at - 1);
        else if (key == KeyEvent.KEYCODE_DPAD_RIGHT) at = Math.min(known ? NONE : SAVE, at + 1);
        else if (turn != 0 && at == DAY) day = Math.floorMod(day - 1 + turn, longest()) + 1;
        else if (turn != 0 && at == MONTH) {
            month = Math.floorMod(month - 1 + turn, 12) + 1;
            day = Math.min(day, longest());
        } else if (key == KeyEvent.KEYCODE_DPAD_CENTER && !repeat) {
            if (at < SAVE) at++;
            else done.accept(at == NONE ? 0 : month * 100 + day);
        }
    }

    void draw(Look look, Canvas c) {
        look.rect(c, 0, 0, Look.W, Look.H, Look.alpha(Look.INK, .88f));
        look.titleFit(c, title, 960, 250, 90, 1500, Look.CREAM, Paint.Align.CENTER);
        wheel(look, c, 420, 300, day == 1 ? "1er" : String.valueOf(day), at == DAY);
        wheel(look, c, 750, 750, Birthdays.MONTHS[month - 1], at == MONTH);
        button(look, c, known ? 420 : 600, "Enregistrer", at == SAVE);
        if (known) button(look, c, 990, "Retirer la date", at == NONE);
        look.say(c, "Haut et bas pour changer, gauche et droite pour passer au suivant.", 960, 960, 34, Look.CREAM, Paint.Align.CENTER);
    }

    private void wheel(Look look, Canvas c, float x, float w, String value, boolean on) {
        int face = on ? Look.PLAYERS[1] : Look.SLAB, ink = Look.readableOn(face);
        look.block(c, x, 340, w, 330, 26, face);
        look.titleFit(c, value, x + w / 2, 560, 140, w - 60, ink, Paint.Align.CENTER);
        if (!on) return;
        for (int i = 0; i < 26; i++) for (int way = -1; way <= 1; way += 2) look.rect(c, x + w / 2 - 1.15f * (26 - i), (way < 0 ? 400 : 622) + way * i, 2.3f * (26 - i), 1.5f, ink);
    }

    private void button(Look look, Canvas c, float x, String text, boolean on) {
        float w = known ? 510 : 720;
        look.block(c, x, 750, w, 110, 22, on ? Look.PLAYERS[0] : Look.SLAB);
        look.titleFit(c, text, x + w / 2, 824, 54, w - 50, Look.CREAM, Paint.Align.CENTER);
    }
}
