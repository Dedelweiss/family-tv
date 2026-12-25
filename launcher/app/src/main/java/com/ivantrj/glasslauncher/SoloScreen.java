package com.ivantrj.glasslauncher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.List;

/** The quiet games, played with the remote: a board on the left, the player and the clock on the right. */
abstract class SoloScreen extends GameScreen {

    static final float PANEL = 1420, PANEL_W = 404;

    final Party party;
    private final String title;
    private final Runnable settings;
    Choices choices;
    private boolean paused; // the choices are those of a pause, not of the end
    private long before, since; // the clock stops during a pause
    private final Runnable tick = this::invalidate;

    SoloScreen(Context context, Look look, Host host, Party party, String title, Runnable settings) {
        super(context, look, host);
        this.party = party;
        this.title = title;
        this.settings = settings;
        since = SystemClock.uptimeMillis();
        if (party != null) play(party.room);
    }

    abstract void board(Canvas c, long now, float dt);

    /** Over the board and the panel. */
    void above(Canvas c) {}

    /** Below the clock. */
    abstract void panel(Canvas c, float y);

    /** The keys of this game, on two short lines. */
    abstract String[] help();

    abstract void press(int key, boolean repeat);

    abstract boolean animated();

    /** The same game with a new deal. */
    abstract void again();

    /** Back: true when it only let go of something. */
    boolean letGo() { return false; }

    /** Added to the pause menu; null when there is nothing to undo. */
    Runnable undo() { return null; }

    final int seconds() { return (int) ((before + (since > 0 ? SystemClock.uptimeMillis() - since : 0)) / 1000); }

    final void restartClock() {
        before = 0;
        since = SystemClock.uptimeMillis();
        choices = null;
        paused = false;
        invalidate();
    }

    private void stopClock() {
        if (since > 0) before += SystemClock.uptimeMillis() - since;
        since = 0;
    }

    static String clock(int s) { return s / 60 + ":" + (s % 60 < 10 ? "0" : "") + s % 60; }

    @Override
    final boolean moving() { return choices == null && animated(); }

    @Override
    final void paint(Canvas c, long now, float dt) {
        board(c, now, dt);
        look.block(c, PANEL, 96, PANEL_W, 914, 20, Look.SLAB);
        look.titleFit(c, title, PANEL + 30, 190, 84, PANEL_W - 60, Look.CREAM, Paint.Align.LEFT);
        look.title(c, clock(seconds()), PANEL + 30, 290, 72, Look.PLAYERS[1], Paint.Align.LEFT);
        panel(c, 360);
        String[] keys = help();
        for (int i = 0; i < keys.length; i++) look.say(c, look.cut(keys[i], 26, PANEL_W - 50), PANEL + 30, 984 - (keys.length - 1 - i) * 36, 26, Look.CREAM, Paint.Align.LEFT);
        above(c);
        if (choices != null) choices.draw(look, c);
        removeCallbacks(tick);
        if (choices == null && !animated()) postDelayed(tick, 1000 - (before + now - since) % 1000); // only the clock moves
    }

    /** Text cut into lines; returns the height below it. */
    final float lines(Canvas c, String text, float y, float size, int color) {
        List<String> l = look.wrap(text, size, PANEL_W - 60);
        for (int i = 0; i < l.size(); i++) look.say(c, l.get(i), PANEL + 30, y + i * size * 1.3f, size, color, Paint.Align.LEFT);
        return y + l.size() * size * 1.3f;
    }

    // ---------------------------------------------------------------- the end and the pause

    /** Stops the clock and offers what comes next. */
    final void over(String head, String line, String[] labels, Runnable... actions) {
        stopClock();
        choices = new Choices(head, line, labels, actions).by(0); // the first phone may answer too
        invalidate();
    }

    final void over(String head, String line) {
        over(head, line, new String[] {"Rejouer", "Changer les réglages", "Quitter"}, this::again, settings, host::openMenu);
    }

    @Override
    final void onKey(int key, boolean repeat) {
        if (choices == null) press(key, repeat);
        else if (!repeat) choices.onKey(key);
    }

    @Override
    void pause() { if (choices == null) stop(); }

    private void stopped(String[] labels, Runnable... actions) {
        stopClock();
        choices = paused("Le temps est arrêté.", labels, actions).by(0);
        invalidate();
    }

    private void stop() {
        Runnable undo = undo();
        if (undo == null) stopped(new String[] {"Reprendre", "Recommencer", "Quitter"}, this::resume, this::again, host::openMenu);
        else stopped(new String[] {"Reprendre", "Annuler le dernier coup", "Recommencer", "Quitter"},
                this::resume, () -> { resume(); undo.run(); }, this::again, host::openMenu);
        paused = true;
    }

    final void resume() {
        choices = null;
        paused = false;
        since = SystemClock.uptimeMillis();
        invalidate();
    }

    @Override
    final void onBack() {
        if (choices == null) {
            if (!letGo()) stop();
        } else if (paused) {
            resume();
        } else {
            host.openMenu();
        }
    }

    @Override
    void release() { removeCallbacks(tick); }

    @Override
    JSONObject phoneView(int player) throws JSONException {
        if (choices == null) return playing(player);
        return choices.player == player ? choices.forPhone() : waiting("Regardez la télé", "");
    }

    /** What this phone shows during the game. */
    JSONObject playing(int player) throws JSONException { return waiting("Regardez la télé", "Ce jeu se joue à la télécommande."); }

    @Override
    final void onPhone(int player, JSONObject m) {
        if (choices != null) answer(choices, player, m);
        else tapped(player, m);
    }

    void tapped(int player, JSONObject m) {}
}
