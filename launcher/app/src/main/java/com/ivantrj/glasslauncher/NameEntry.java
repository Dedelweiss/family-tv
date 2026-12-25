package com.ivantrj.glasslauncher;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.KeyEvent;

import java.util.Locale;
import java.util.function.Consumer;

/** A name typed with the arrows: the letters in order, then three large keys. */
final class NameEntry {

    private static final String KEYS = "ABCDEFGHIJKLMNOPQRSTUVWXYZÉÈÇ-";
    private static final String[] WIDE = {"Espace", "Effacer", "Valider"};
    private static final int COLUMNS = 10, LETTER_ROWS = 3;

    private final Consumer<String> done;
    private final Runnable cancel;
    private final String title;
    private final int longest;
    private String name;
    private int row, col;

    NameEntry(String name, Consumer<String> done, Runnable cancel) { this("Prénom", Family.NAME, name, done, cancel); }

    NameEntry(String title, int longest, String name, Consumer<String> done, Runnable cancel) {
        this.title = title;
        this.longest = longest;
        this.name = name;
        this.done = done;
        this.cancel = cancel;
    }

    void onBack() { cancel.run(); }

    void onKey(int key) {
        int columns = row == LETTER_ROWS ? WIDE.length : COLUMNS;
        if (key == KeyEvent.KEYCODE_DPAD_LEFT) col = Math.max(0, col - 1);
        else if (key == KeyEvent.KEYCODE_DPAD_RIGHT) col = Math.min(columns - 1, col + 1);
        else if (key == KeyEvent.KEYCODE_DPAD_UP && row > 0) {
            if (row == LETTER_ROWS) col = col * 4;
            row--;
        } else if (key == KeyEvent.KEYCODE_DPAD_DOWN && row < LETTER_ROWS) {
            if (++row == LETTER_ROWS) col = Math.min(2, col * 3 / COLUMNS);
        } else if (key == KeyEvent.KEYCODE_DPAD_CENTER) press();
    }

    private void press() {
        if (row < LETTER_ROWS) add(KEYS.charAt(row * COLUMNS + col));
        else if (col == 0) add(' ');
        else if (col == 1) name = name.isEmpty() ? "" : name.substring(0, name.length() - 1);
        else if (!name.trim().isEmpty()) done.accept(name.trim());
    }

    /** A capital at the start of each word only. */
    private void add(char letter) {
        if (name.length() >= longest) return;
        boolean start = name.isEmpty() || !Character.isLetter(name.charAt(name.length() - 1));
        if (start && !Character.isLetter(letter)) return;
        name += start ? String.valueOf(letter) : String.valueOf(letter).toLowerCase(Locale.FRENCH);
    }

    void draw(Look look, Canvas c) {
        float x = 370, y = 120, w = 1180, key = 106;
        look.rect(c, 0, 0, Look.W, Look.H, Look.alpha(Look.INK, .62f));
        look.block(c, x, y, w, 850, 26, Look.SLAB);
        look.say(c, title, x + 60, y + 72, 34, Look.CREAM, Paint.Align.LEFT);
        look.titleFit(c, name + "_", x + 60, y + 196, 116, w - 120, Look.PLAYERS[1], Paint.Align.LEFT);
        for (int i = 0; i < KEYS.length(); i++) {
            key(look, c, String.valueOf(KEYS.charAt(i)), x + 60 + i % COLUMNS * key, y + 270 + i / COLUMNS * 126f, 92, row == i / COLUMNS && col == i % COLUMNS);
        }
        for (int i = 0; i < WIDE.length; i++) key(look, c, WIDE[i], x + 60 + i * 352, y + 270 + LETTER_ROWS * 126f, 340, row == LETTER_ROWS && col == i);
    }

    private static void key(Look look, Canvas c, String label, float x, float y, float w, boolean on) {
        look.block(c, x, on ? y - 8 : y, w, 100, 12, on ? Look.PLAYERS[1] : Look.INK);
        look.titleFit(c, label, x + w / 2, y + (on ? 60 : 68), 52, w - 16, on ? Look.INK : Look.CREAM, Paint.Align.CENTER);
    }
}
