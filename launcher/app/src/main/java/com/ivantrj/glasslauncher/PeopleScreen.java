package com.ivantrj.glasslauncher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.KeyEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Who plays with the remote: the family's pawns, in the order they are chosen. */
final class PeopleScreen extends GameScreen {

    private static final int COLUMNS = 6;
    private static final float X = 96, STEP = 292, W = 270, H = 250;

    private final String title;
    private final int min, max;
    private final Consumer<Party> start;
    private final Scores scores;
    private final List<Family.Person> chosen = new ArrayList<>(); // null is a guest
    private int at;
    private NameEntry entry;
    private Runnable back;
    private SideBlock side; // null when there is only one way to join

    PeopleScreen(Context context, Look look, Host host, String title, int min, int max, Consumer<Party> start) {
        super(context, look, host);
        this.title = title;
        this.min = min;
        this.max = max;
        this.start = start;
        scores = host.scores();
        setHour(1);
    }

    /** Where Back leads, instead of the menu. */
    PeopleScreen backTo(Runnable screen) {
        back = screen;
        return this;
    }

    PeopleScreen beside(String name, Runnable go) {
        side = new SideBlock(name, go);
        return this;
    }

    private List<Family.Person> people() { return scores.family.people; }

    /** After the people: a guest, a new name, then Jouer on its own line. */
    private int guest() { return people().size(); }

    private int fresh() { return people().size() + 1; }

    private int go() { return people().size() + 2; }

    private boolean ready() { return chosen.size() >= min; }

    @Override
    boolean moving() { return false; }

    @Override
    void paint(Canvas c, long now, float dt) {
        look.solidTitle(c, title, X, 230, 150, Look.INK, Look.PLAYERS[0]);
        for (int i = 0; i < go(); i++) tile(c, i);
        if (max == 1) look.title(c, "Qui joue ?", X, 1002, 60, Look.CREAM, Paint.Align.LEFT);
        else go(c, at == go());
        if (side != null) side.paint(look, c);
        if (entry != null) entry.draw(look, c);
    }

    private void go(Canvas c, boolean on) {
        look.block(c, X, on ? 930 : 940, 1728, 90, 18, on ? ready() ? Look.PLAYERS[0] : Look.PLAYERS[3] : Look.SLAB);
        String line = ready() ? "Jouer à " + chosen.size() : "Choisissez au moins " + min + (min > 1 ? " joueurs" : " joueur");
        if (min == 1 && ready() && chosen.size() == 1) line = "Jouer en solo";
        look.title(c, line, X + 40, on ? 992 : 1002, 50, Look.CREAM, Paint.Align.LEFT);
    }

    private void tile(Canvas c, int i) {
        float x = X + i % COLUMNS * STEP, y = 330 + i / COLUMNS * 300;
        boolean on = at == i && (side == null || !side.on);
        Family.Person p = i < people().size() ? people().get(i) : null;
        int order = p == null ? -1 : chosen.indexOf(p), face = order >= 0 ? Look.PLAYERS[order] : Look.SLAB;
        if (on) y -= 16;
        look.block(c, x, y, W, H, 18, face);
        if (on) look.frame(c, x, y, W, H, 8, Look.CREAM);
        int ink = Look.readableOn(face);
        if (p != null) {
            look.piece(c, Party.SHAPES[p.shape] + (order >= 0 ? order : 5), x + W / 2, y + 186, 160);
            if (order >= 0) look.title(c, String.valueOf(order + 1), x + W - 20, y + 60, 52, ink, Paint.Align.RIGHT);
            look.titleFit(c, p.name, x + W / 2, y + 230, 42, W - 24, ink, Paint.Align.CENTER);
        } else {
            int guests = 0;
            for (Family.Person q : chosen) if (q == null) guests++;
            look.title(c, i == guest() ? guests > 0 ? "x " + guests : "?" : "+", x + W / 2, y + 156, 130, ink, Paint.Align.CENTER);
            look.titleFit(c, i == guest() ? "Invité" : "Nouveau", x + W / 2, y + 230, 42, W - 24, ink, Paint.Align.CENTER);
        }
    }

    @Override
    void onKey(int key, boolean repeat) {
        if (entry != null) {
            entry.onKey(key);
        } else if (side != null && side.on) {
            if (key == KeyEvent.KEYCODE_DPAD_CENTER && !repeat) side.press();
            else if (key != KeyEvent.KEYCODE_DPAD_CENTER && key != KeyEvent.KEYCODE_DPAD_UP) side.on = false;
        } else if (key == KeyEvent.KEYCODE_DPAD_CENTER) {
            if (!repeat) press();
        } else if (at == go()) {
            if (key == KeyEvent.KEYCODE_DPAD_UP) at = Math.max(0, (go() - 1) / COLUMNS * COLUMNS);
        } else if (key == KeyEvent.KEYCODE_DPAD_LEFT) {
            at = Math.max(0, at - 1);
        } else if (key == KeyEvent.KEYCODE_DPAD_RIGHT) {
            at = Math.min(go() - 1, at + 1);
        } else if (key == KeyEvent.KEYCODE_DPAD_UP) {
            if (at >= COLUMNS) at -= COLUMNS;
            else if (side != null) side.on = true;
        } else if (key == KeyEvent.KEYCODE_DPAD_DOWN) {
            at = at / COLUMNS == (go() - 1) / COLUMNS ? max == 1 ? at : go() : Math.min(go() - 1, at + COLUMNS);
        }
    }

    private void press() {
        if (at == go()) {
            if (ready()) start.accept(Party.of(chosen));
        } else if (at == fresh()) {
            if (people().size() < Family.MAX) entry = new NameEntry("", this::named, () -> entry = null);
        } else if (at == guest()) {
            if (chosen.size() < max) chosen.add(null);
            else while (chosen.remove(null)) { } // full: starts the guests again
        } else {
            Family.Person p = people().get(at);
            if (!chosen.remove(p) && chosen.size() < max) chosen.add(p);
        }
        if (at != go()) alone();
    }

    /** A name is enough for a game played alone. */
    private void alone() { if (max == 1 && ready()) start.accept(Party.of(chosen)); }

    private void named(String name) {
        entry = null;
        Family.Person p = scores.family.add(name, scores.family.freeShape());
        if (p == null) return;
        scores.saveFamily();
        at = people().indexOf(p);
        if (!chosen.contains(p) && chosen.size() < max) chosen.add(p);
        alone();
    }

    @Override
    void onBack() {
        if (entry != null) entry.onBack();
        else if (back != null) back.run();
        else host.openMenu();
    }
}
