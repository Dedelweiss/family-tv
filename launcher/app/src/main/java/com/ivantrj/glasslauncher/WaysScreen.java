package com.ivantrj.glasslauncher;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.KeyEvent;

import java.util.List;

/** Before a game with many settings: two or three ways to play as large cards. OK plays; the settings wait behind Ajuster. */
final class WaysScreen extends GameScreen {

    private static final float X = 96, W = 1728, GAP = 36, TOP = 338, H = 474, BAR = 878;
    private static final int RULES = 0, CARDS = 1, TUNE = 2;

    private final String title, key;
    private final SharedPreferences prefs;
    private final Way[] ways;
    private final float[] rise;
    private int at, row = CARDS;
    private TuneSheet sheet;

    /** {@code key}: where the last way chosen is kept. */
    WaysScreen(Context context, Look look, Host host, SharedPreferences prefs, String title, String key, int usual, Way... ways) {
        super(context, look, host);
        this.title = title;
        this.key = key;
        this.prefs = prefs;
        this.ways = ways;
        at = Math.min(ways.length - 1, prefs.getInt(key, usual));
        rise = new float[ways.length];
        rise[at] = 1;
        setHour(1);
    }

    private Way way() { return ways[at]; }

    private boolean tunable() { return way().useful().length > 0; }

    @Override
    boolean moving() {
        for (int i = 0; i < rise.length; i++) if (rise[i] != (i == at ? 1 : 0)) return true;
        return false;
    }

    @Override
    void paint(Canvas c, long now, float dt) {
        if (sheet != null) {
            sheet.paint(c);
            return;
        }
        look.solidTitle(c, title, X, 236, 150, Look.INK, Look.PLAYERS[0]);
        rules(c, row == RULES);
        float w = (W - GAP * (ways.length - 1)) / ways.length;
        for (int i = 0; i < ways.length; i++) {
            rise[i] = ease(rise[i], i == at ? 1 : 0, dt, 70);
            card(c, i, X + (w + GAP) * i, w);
        }
        bar(c, row == TUNE);
        look.say(c, hint(), X, 1040, 34, Look.CREAM, Paint.Align.LEFT);
    }

    private String hint() {
        if (row == RULES) return "Comment on joue. Aussi avec la touche ☰, à tout moment.";
        if (way().closed != null) return way().closed;
        return row == TUNE ? "OK pour changer ces réglages." : tunable() ? "OK pour jouer. Bas pour ajuster les réglages." : "OK pour jouer.";
    }

    private void rules(Canvas c, boolean on) {
        int face = on ? Look.CREAM : Look.SLAB;
        look.block(c, 1500, on ? 88 : 98, 314, 96, 20, face);
        look.titleFit(c, "Les règles", 1530, on ? 154 : 164, 50, 254, Look.readableOn(face), Paint.Align.LEFT);
    }

    private void card(Canvas c, int i, float x, float w) {
        Way way = ways[i];
        float up = rise[i], y = TOP - 24 * up, h = H + 24 * up;
        int face = Look.mix(Look.SLAB, way.closed != null ? 0xFF4A625A : row == CARDS ? Look.PLAYERS[0] : Look.mix(Look.SLAB, Look.PLAYERS[0], .55f), up);
        look.shadow(c, x, TOP + H, w, 50);
        look.block(c, x, y, w, h, 24, face);
        boolean wide = ways.length < 3; // then the picture stands larger, beside the words
        float art = wide ? 1.12f : 1;
        c.save();
        c.translate(x + w / 2, y + (wide ? 312 : 288));
        c.scale(art, art);
        way.art.draw(look, c, 0, 0);
        c.restore();
        look.titleFit(c, way.name, x + 34, y + (wide ? 394 : 368), 70, w - 68, Look.CREAM, Paint.Align.LEFT);
        List<String> lines = look.wrap(way.line, 32, w - 68);
        for (int l = 0; l < lines.size(); l++) look.say(c, lines.get(l), x + 34, y + (wide ? 440 : 412) + 38 * l, 32, Look.CREAM, Paint.Align.LEFT);
    }

    private void bar(Canvas c, boolean on) {
        int face = on ? Look.CREAM : Look.SLAB, ink = Look.readableOn(face);
        look.block(c, X, on ? BAR - 6 : BAR, W, 92, 16, face);
        float base = (on ? BAR - 6 : BAR) + 62;
        look.say(c, look.cut(tunable() ? way().summary() : "Rien à régler", 36, 1330), X + 34, base - 2, 36, ink, Paint.Align.LEFT);
        if (tunable()) look.title(c, "Ajuster", X + W - 34, base, 50, ink, Paint.Align.RIGHT);
    }

    @Override
    void onKey(int k, boolean repeat) {
        if (k == KeyEvent.KEYCODE_DPAD_CENTER && repeat) return;
        if (!repeat) Sounds.play(k == KeyEvent.KEYCODE_DPAD_CENTER ? "ok" : "tick");
        if (sheet != null) sheet.onKey(k);
        else if (k == KeyEvent.KEYCODE_DPAD_UP) row = Math.max(RULES, row - 1);
        else if (k == KeyEvent.KEYCODE_DPAD_DOWN) row = Math.min(tunable() ? TUNE : CARDS, row + 1);
        else if (k == KeyEvent.KEYCODE_DPAD_CENTER) press();
        else if (row == RULES) row = CARDS;
        else if (k == KeyEvent.KEYCODE_DPAD_LEFT) at = Math.max(0, at - 1);
        else if (k == KeyEvent.KEYCODE_DPAD_RIGHT) at = Math.min(ways.length - 1, at + 1);
        if (row == TUNE && !tunable()) row = CARDS; // nothing to set for this one
    }

    private void press() {
        if (row == RULES) host.rules();
        else if (row == TUNE) sheet = new TuneSheet(look, way(), this::shut);
        else if (way().closed == null) {
            save();
            way().play.run();
        }
    }

    private void shut() {
        save();
        sheet = null;
        row = CARDS;
    }

    private void save() {
        SharedPreferences.Editor e = prefs.edit().putInt(key, at);
        for (Way w : ways) for (SetupScreen.Option o : w.options) e.putInt(o.key, o.index);
        e.apply();
    }

    @Override
    void onBack() {
        if (sheet != null) shut();
        else host.openMenu();
    }
}
