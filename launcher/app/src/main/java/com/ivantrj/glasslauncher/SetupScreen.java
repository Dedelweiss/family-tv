package com.ivantrj.glasslauncher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.KeyEvent;

/** Before a game with few settings: one a line, then Jouer, chosen at first. Up and Down go from one to the next, Left and Right change the value. */
final class SetupScreen extends GameScreen {

    static final class Option {
        final String key, name;
        final String[] values;
        String hint = "";
        int index, usual;
        private String[] briefs;
        private java.util.function.BooleanSupplier useful = () -> true;

        /** {@code key}: where the choice is kept for the next game. */
        Option(String key, String name, int index, String... values) {
            this.key = key;
            this.name = name;
            this.values = values;
            this.index = Math.max(0, Math.min(values.length - 1, index));
        }

        /** Only asked while another setting makes it useful. */
        Option when(java.util.function.BooleanSupplier useful) {
            this.useful = useful;
            return this;
        }

        /** The words of each value in the summary of the settings; an empty one is left out. */
        Option brief(String... words) {
            briefs = words;
            return this;
        }

        String brief() { return briefs == null ? values[index] : briefs[index]; }

        boolean useful() { return useful.getAsBoolean(); }

        Option saying(String text) {
            hint = text + " ";
            return this;
        }
    }

    private static final float X = 96, TOP = 330, ROW = 136, STEP = 160, GO = 846;

    private final String art, title, line;
    private final Option[] options;
    private final Runnable start;
    private int at; // -1: the rules; after the settings: Jouer
    private String go = "Jouer";

    /** {@code art}: the piece that stands by the title. */
    SetupScreen(Context context, Look look, Host host, String art, String title, String line, Runnable start, Option... options) {
        super(context, look, host);
        this.art = art;
        this.title = title;
        this.line = line;
        this.start = start;
        this.options = options;
        at = options.length;
        setHour(1);
    }

    /** Another word on the large button. */
    SetupScreen calling(String word) {
        go = word;
        return this;
    }

    @Override
    boolean moving() { return false; }

    @Override
    void paint(Canvas c, long now, float dt) {
        look.solidTitle(c, title, X, 236, 150, Look.INK, Look.PLAYERS[0]);
        look.footing(c, 1340, 262, 200);
        look.piece(c, art, 1340, 270, 220);
        boolean rules = at < 0, last = at == options.length;
        int face = rules ? Look.CREAM : Look.SLAB;
        look.block(c, 1500, rules ? 88 : 98, 314, 96, 20, face);
        look.titleFit(c, "Les règles", 1530, rules ? 154 : 164, 50, 254, Look.readableOn(face), Paint.Align.LEFT);
        float top = TOP + (3 - options.length) * STEP / 2; // in the middle when there are few
        for (int i = 0; i < options.length; i++) OptionRow.draw(look, c, options[i], top + STEP * i, ROW, at == i);
        look.block(c, X, last ? GO - 8 : GO, 1728, 116, 22, last ? Look.PLAYERS[0] : Look.SLAB);
        look.title(c, go, X + 40, (last ? GO - 8 : GO) + 82, 74, Look.CREAM, Paint.Align.LEFT);
        look.say(c, rules ? "Comment on joue. Aussi avec la touche ☰, à tout moment." : last ? line : "Gauche et droite pour changer. Le choix est gardé pour la prochaine fois.", X, 1040, 34, Look.CREAM, Paint.Align.LEFT);
    }

    @Override
    void onKey(int key, boolean repeat) {
        if (key == KeyEvent.KEYCODE_DPAD_CENTER && repeat) return;
        if (!repeat) Sounds.play(key == KeyEvent.KEYCODE_DPAD_CENTER ? "ok" : "tick");
        if (key == KeyEvent.KEYCODE_DPAD_UP) at = Math.max(-1, at - 1);
        else if (key == KeyEvent.KEYCODE_DPAD_DOWN) at = Math.min(options.length, at + 1);
        else if (at >= 0 && at < options.length) OptionRow.onKey(options[at], key);
        else if (key == KeyEvent.KEYCODE_DPAD_CENTER) {
            if (at < 0) host.rules();
            else start.run();
        }
    }

    @Override
    void onBack() { host.openMenu(); }
}
