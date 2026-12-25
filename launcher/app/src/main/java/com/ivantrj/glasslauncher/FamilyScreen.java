package com.ivantrj.glasslauncher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.KeyEvent;

import java.util.List;

/** Who is in the family: add someone, change a pawn, a name or a birthday, take someone away. */
final class FamilyScreen extends GameScreen {

    private static final float X = 96;

    private final Scores scores;
    private int at;
    private Choices choices;
    private NameEntry entry;
    private PawnPicker picker;
    private DateEntry dates;

    FamilyScreen(Context context, Look look, Host host) {
        super(context, look, host);
        scores = host.scores();
        setHour(3);
    }

    @Override
    boolean moving() { return false; }

    @Override
    void paint(Canvas c, long now, float dt) {
        look.solidTitle(c, "Famille", X, 240, 170, Look.INK, Look.PLAYERS[0]);
        people(c);
        if (entry != null) entry.draw(look, c);
        else if (picker != null) picker.draw(look, c);
        else if (dates != null) dates.draw(look, c);
        else if (choices != null) choices.draw(look, c);
    }

    private void people(Canvas c) {
        List<Family.Person> people = scores.family.people;
        for (int i = 0; i <= people.size() && i < Family.MAX; i++) {
            float x = X + i % 5 * 350, y = 340 + i / 5 * 360;
            boolean on = i == at;
            if (on) y -= 16;
            look.block(c, x, y, 326, 310, 20, on ? Look.PLAYERS[1] : Look.SLAB);
            int ink = on ? Look.INK : Look.CREAM;
            if (i < people.size()) look.piece(c, Party.SHAPES[people.get(i).shape] + "041325".charAt(i % 6), x + 163, y + 236, 210);
            else look.title(c, "+", x + 163, y + 200, 190, ink, Paint.Align.CENTER);
            if (i < people.size() && people.get(i).born > 0) look.say(c, Birthdays.brief(people.get(i).born), x + 20, y + 42, 28, ink, Paint.Align.LEFT);
            look.titleFit(c, i < people.size() ? people.get(i).name : "Nouveau", x + 163, y + 288, 46, 290, ink, Paint.Align.CENTER);
        }
    }

    private void edit(int i) {
        List<Family.Person> people = scores.family.people;
        if (i >= people.size()) {
            entry = new NameEntry("", name -> {
                entry = null;
                Family.Person p = scores.family.find(name);
                if (p != null || (p = scores.family.add(name, scores.family.freeShape())) == null) return;
                scores.saveFamily();
                pawn(p);
            }, () -> entry = null);
            return;
        }
        Family.Person p = people.get(i);
        choices = new Choices(p.name, "Ses résultats suivent son prénom.", new String[] {"Changer de pion", "Anniversaire", "Corriger le prénom", "Retirer", "Retour"},
                () -> pawn(p), () -> birthday(p),
                () -> { choices = null; entry = new NameEntry(p.name, name -> rename(p, name), () -> entry = null); },
                () -> confirmRemoval(p), () -> choices = null);
    }

    private void pawn(Family.Person p) {
        choices = null;
        picker = new PawnPicker("Le pion " + of(p), p.shape, shape -> {
            p.shape = shape;
            scores.saveFamily();
            picker = null;
        }, () -> picker = null);
    }

    private static String of(Family.Person p) { return ("AEIOUYÉÈÊÀÂÎÏÔH".indexOf(Character.toUpperCase(p.name.charAt(0))) >= 0 ? "d'" : "de ") + p.name; }

    private void birthday(Family.Person p) {
        choices = null;
        dates = new DateEntry("L'anniversaire " + of(p), p.born, born -> {
            p.born = born;
            scores.saveFamily();
            dates = null;
        }, () -> dates = null);
    }

    private void rename(Family.Person p, String name) {
        entry = null;
        Family.Person other = scores.family.find(name);
        if (other != null && other != p) return; // two people cannot share a name
        p.name = Family.clean(name);
        scores.saveFamily();
    }

    private void confirmRemoval(Family.Person p) {
        choices = new Choices("Retirer " + p.name + " ?", "Ses résultats quittent les classements.", new String[] {"Garder", "Retirer"},
                () -> choices = null, () -> {
                    choices = null;
                    scores.family.people.remove(p);
                    scores.saveFamily();
                });
    }

    // ---------------------------------------------------------------- keys

    @Override
    void onKey(int key, boolean repeat) {
        if (entry != null) entry.onKey(key);
        else if (picker != null) { if (!repeat || key != KeyEvent.KEYCODE_DPAD_CENTER) picker.onKey(key); }
        else if (dates != null) dates.onKey(key, repeat);
        else if (choices != null) { if (!repeat) choices.onKey(key); }
        else familyKey(key, repeat);
    }

    private void familyKey(int key, boolean repeat) {
        int last = Math.min(Family.MAX - 1, scores.family.people.size());
        if (key == KeyEvent.KEYCODE_DPAD_CENTER) { if (!repeat) edit(at); }
        else if (key == KeyEvent.KEYCODE_DPAD_LEFT) at = Math.max(0, at - 1);
        else if (key == KeyEvent.KEYCODE_DPAD_RIGHT) at = Math.min(last, at + 1);
        else if (key == KeyEvent.KEYCODE_DPAD_UP && at >= 5) at -= 5;
        else if (key == KeyEvent.KEYCODE_DPAD_DOWN && at < 5 && last >= 5) at = Math.min(last, at + 5);
    }

    @Override
    void onBack() {
        if (entry != null) entry.onBack();
        else if (picker != null) picker.onBack();
        else if (dates != null) dates.onBack();
        else if (choices != null) choices = null;
        else host.openMenu();
    }
}
