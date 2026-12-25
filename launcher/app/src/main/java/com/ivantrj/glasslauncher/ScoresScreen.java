package com.ivantrj.glasslauncher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.KeyEvent;

import java.util.List;

/**
 * Rankings: every game on a shelf on the left, what it says on the right. OK, or Right from the
 * end of the shelf, goes to the levels of a game or to the pairs of rivals; Left and Back return.
 */
final class ScoresScreen extends GameScreen {

    private static final int ALL = 0, DUELS = 1, FIRST_GAME = 2, SHOWN = 6, COLUMNS = 4;
    private static final float X = 96, Y = 84, W = 146, H = 138, STEP_X = 158, STEP_Y = 154, RIGHT = 752;
    private static final int[] PODIUM = {0xFFFFC765, 0xFF3AA893, 0xFFEF4A26};
    private static final String[] ART = {"goose1", "knight0", "hotel", "goose4", "pong", "pencil", "cards", "blocks", "wolf", "knight1", "hearts", "mahjong", "mine", "billiard", "navy", "horse0", "sudoku", "poker", "eights", "war", "belote", "president", "globe"};

    private final Scores scores;
    private final int count = FIRST_GAME + Results.GAMES.length;
    private final float[] grow = new float[3], rise = new float[count]; // the podium rises when a game opens
    private int tab, row, level = 1;
    private boolean inside; // among the levels or the pairs

    ScoresScreen(Context context, Look look, Host host) {
        super(context, look, host);
        scores = host.scores();
        rise[0] = 1;
        setHour(4);
    }

    private String title(int i) { return i == ALL ? "Général" : i == DUELS ? "Face-à-face" : Results.TITLES[i - FIRST_GAME]; }

    private String game() { return tab < FIRST_GAME ? null : Results.GAMES[tab - FIRST_GAME]; }

    private int levels() { return Results.levels(game()).length; }

    @Override
    boolean moving() {
        for (int i = 0; i < count; i++) if (rise[i] != (i == tab ? 1 : 0)) return true;
        return grow[2] < 1;
    }

    // ---------------------------------------------------------------- drawing

    @Override
    void paint(Canvas c, long now, float dt) {
        for (int i = 0; i < 3; i++) grow[i] = ease(grow[i], 1, dt, 120 + 60 * i);
        for (int i = 0; i < count; i++) {
            rise[i] = ease(rise[i], i == tab ? 1 : 0, dt, 75);
            if (i != tab) tile(c, i);
        }
        tile(c, tab); // over its neighbours
        look.titleFit(c, title(tab), RIGHT, 176, 104, 700, Look.CREAM, Paint.Align.LEFT);
        if (tab == DUELS) duels(c);
        else ranking(c);
        String hint = inside ? "Retour : les jeux" : tab == DUELS && pairs() > 1 ? "OK : choisir deux personnes" : levels() > 0 ? "OK : changer de niveau" : "";
        look.say(c, hint, Look.W - X, 1046, 30, Look.CREAM, Paint.Align.RIGHT);
    }

    private void tile(Canvas c, int i) {
        float up = rise[i], x = X + i % COLUMNS * STEP_X, y = Y + i / COLUMNS * STEP_Y - 10 * up;
        int face = Look.mix(Look.SLAB, inside ? 0xFFC9B27A : Look.PLAYERS[1], up);
        look.block(c, x, y, W, H, 12, face);
        look.piece(c, ART[i], x + W / 2, y + 96, 88 + 12 * up);
        look.titleFit(c, title(i), x + W / 2, y + H - 16, 30, W - 16, Look.readableOn(face), Paint.Align.CENTER);
    }

    private void empty(Canvas c, String title, String line) {
        look.block(c, RIGHT, 400, 1060, 230, 26, Look.SLAB);
        look.title(c, title, RIGHT + 40, 490, 60, Look.CREAM, Paint.Align.LEFT);
        List<String> lines = look.wrap(line, 34, 980);
        for (int i = 0; i < lines.size(); i++) look.say(c, lines.get(i), RIGHT + 40, 546 + i * 44, 34, Look.CREAM, Paint.Align.LEFT);
    }

    /** The levels of a game side by side. */
    private void chips(Canvas c) {
        String[] names = Results.levels(game());
        int n = levels();
        float w = Math.min(270, 1072f / Math.max(1, n));
        for (int i = 0; i < n; i++) {
            boolean on = i + 1 == level;
            int face = on ? inside ? Look.PLAYERS[1] : Look.CREAM : Look.SLAB;
            look.block(c, RIGHT + i * w, 216, w - 14, 60, 10, face);
            look.titleFit(c, names[i], RIGHT + i * w + (w - 14) / 2, 258, 32, w - 34, Look.readableOn(face), Paint.Align.CENTER);
        }
    }

    private void ranking(Canvas c) {
        chips(c);
        String game = game();
        List<Results.Row> rows = game == null ? scores.results.ranking(null, scores.ids()) : scores.results.ranking(game, levels() > 0 ? level : 0, scores.ids());
        if (rows.isEmpty()) {
            empty(c, "Pas encore de partie", scores.family.people.isEmpty() ? "Ajoutez d'abord la famille, juste avant les classements." : "Le classement se remplit à la fin de chaque partie, sauf pour les invités.");
            return;
        }
        for (int k : new int[] {1, 2, 0}) { // second on the left, third on the right, first in front
            if (k >= rows.size()) continue;
            float x = RIGHT + (k == 0 ? 178 : k == 1 ? 0 : 356), h = (k == 0 ? 360 : k == 1 ? 260 : 180) * grow[k];
            Family.Person p = scores.family.byId(rows.get(k).id);
            look.shadow(c, x, 1000, 166, 60);
            look.block(c, x, 1000 - h, 166, h, 20, PODIUM[k]);
            look.piece(c, Party.SHAPES[p.shape] + "14253".charAt(k), x + 83, 1000 - h + 4, 190);
            if (h > 110) look.title(c, String.valueOf(k + 1), x + 83, 1000 - h + 130, 124, Look.readableOn(PODIUM[k]), Paint.Align.CENTER);
        }
        table(c, rows, Results.byScore(game));
    }

    private void table(Canvas c, List<Results.Row> rows, boolean points) {
        float x = 1322, right = Look.W - X;
        look.say(c, points ? "Meilleur score" : "Gagnées", right - 108, 332, 28, Look.CREAM, Paint.Align.RIGHT);
        look.say(c, "Jouées", right - 12, 332, 28, Look.CREAM, Paint.Align.RIGHT);
        for (int i = 0; i < Math.min(rows.size(), 7); i++) {
            Results.Row r = rows.get(i);
            float y = 356 + i * 92;
            look.block(c, x, y, right - x, 78, 12, Look.SLAB);
            look.title(c, (i + 1) + "", x + 20, y + 54, 40, Look.PLAYERS[1], Paint.Align.LEFT);
            look.titleFit(c, scores.family.byId(r.id).name, x + 58, y + 54, 40, points ? 170 : 230, Look.CREAM, Paint.Align.LEFT);
            look.title(c, points ? BlocksPainter.points(r.best) : String.valueOf(r.won), right - 108, y + 54, 42, Look.CREAM, Paint.Align.RIGHT);
            look.title(c, String.valueOf(r.played), right - 22, y + 54, 42, Look.CREAM, Paint.Align.RIGHT);
        }
    }

    // ---------------------------------------------------------------- duels

    private int pairs() { return scores.results.duels(scores.ids()).size(); }

    private void duels(Canvas c) {
        List<Results.Duel> all = scores.results.duels(scores.ids());
        if (all.isEmpty()) {
            empty(c, "Pas encore de rivaux", "Jouez une partie à deux ou plus : chacun est comparé à chaque autre.");
            return;
        }
        row = Math.min(row, all.size() - 1);
        int from = Math.max(0, Math.min(row - 2, all.size() - SHOWN));
        for (int i = 0; i < Math.min(SHOWN, all.size()); i++) {
            Results.Duel d = all.get(from + i);
            boolean on = from + i == row;
            float y = 250 + i * 124;
            int face = on ? inside ? Look.PLAYERS[1] : Look.CREAM : Look.SLAB, ink = Look.readableOn(face);
            look.block(c, RIGHT, y, 390, 104, 14, face);
            look.titleFit(c, name(d.a) + " et " + name(d.b), RIGHT + 20, y + 66, 36, 236, ink, Paint.Align.LEFT);
            look.title(c, d.wonA + " – " + d.wonB, RIGHT + 372, y + 67, 40, ink, Paint.Align.RIGHT);
        }
        duel(c, all.get(row));
    }

    private String name(int id) { return scores.family.byId(id).name; }

    private void duel(Canvas c, Results.Duel d) {
        float left = 1184, total = Math.max(1, d.wonA + d.wonB);
        int[] ids = {d.a, d.b}, won = {d.wonA, d.wonB}, colors = {Look.PLAYERS[0], Look.PLAYERS[4]};
        for (int i = 0; i < 2; i++) {
            float x = left + i * 322, h = (150 + 150 * won[i] / total) * grow[i];
            Family.Person p = scores.family.byId(ids[i]);
            look.shadow(c, x, 640, 306, 50);
            look.block(c, x, 640 - h, 306, h, 20, colors[i]);
            look.piece(c, Party.SHAPES[p.shape] + (i == 0 ? 0 : 4), x + 214, 640 - h + 4, 176);
            look.title(c, String.valueOf(won[i]), x + 22, 584, 110, Look.CREAM, Paint.Align.LEFT);
            look.titleFit(c, p.name, x + 22, 626, 40, 264, Look.CREAM, Paint.Align.LEFT);
        }
        int n = 0, met = 0;
        for (String g : Results.GAMES) if (scores.results.duel(d.a, d.b, g).played() > 0) met++;
        float step = met > 15 ? 48 : 66, h = step - 12; // eight rows at most
        for (int g = 0; g < Results.GAMES.length; g++) {
            Results.Duel one = scores.results.duel(d.a, d.b, Results.GAMES[g]);
            if (one.played() == 0) continue;
            float x = left + n % 3 * 214, y = 690 + n / 3 * step;
            look.block(c, x, y, 202, h, 8, Look.SLAB);
            look.titleFit(c, Results.TITLES[g], x + 12, y + h * .5f + 10, 26, 106, Look.CREAM, Paint.Align.LEFT);
            look.title(c, one.wonA + " – " + one.wonB, x + 192, y + h * .5f + 11, 28, Look.CREAM, Paint.Align.RIGHT);
            n++;
        }
    }

    // ---------------------------------------------------------------- keys

    @Override
    void onKey(int key, boolean repeat) {
        Sounds.play("tick");
        if (inside) within(key);
        else if (key == KeyEvent.KEYCODE_DPAD_CENTER || key == KeyEvent.KEYCODE_DPAD_RIGHT && (tab % COLUMNS == COLUMNS - 1 || tab == count - 1)) inside = tab == DUELS ? pairs() > 1 : levels() > 1;
        else if (key == KeyEvent.KEYCODE_DPAD_LEFT && tab % COLUMNS > 0) open(tab - 1);
        else if (key == KeyEvent.KEYCODE_DPAD_RIGHT) open(tab + 1);
        else if (key == KeyEvent.KEYCODE_DPAD_UP) open(tab - COLUMNS);
        else if (key == KeyEvent.KEYCODE_DPAD_DOWN) open(tab + COLUMNS);
    }

    private void within(int key) {
        if (tab == DUELS) {
            if (key == KeyEvent.KEYCODE_DPAD_LEFT) inside = false;
            else if (key == KeyEvent.KEYCODE_DPAD_UP && row > 0) pick(row - 1);
            else if (key == KeyEvent.KEYCODE_DPAD_DOWN && row + 1 < pairs()) pick(row + 1);
        } else if (key == KeyEvent.KEYCODE_DPAD_LEFT) {
            if (level > 1) level(level - 1);
            else inside = false;
        } else if (key == KeyEvent.KEYCODE_DPAD_RIGHT && level < levels()) {
            level(level + 1);
        } else if (key == KeyEvent.KEYCODE_DPAD_CENTER) {
            level(level % levels() + 1);
        }
    }

    private void level(int to) {
        level = to;
        java.util.Arrays.fill(grow, 0);
    }

    private void pick(int to) {
        row = to;
        java.util.Arrays.fill(grow, .5f);
    }

    private void open(int to) {
        if (to < 0 || to >= count) return;
        tab = to;
        row = 0;
        level(1);
    }

    @Override
    void onBack() {
        if (inside) inside = false;
        else host.openMenu();
    }
}
