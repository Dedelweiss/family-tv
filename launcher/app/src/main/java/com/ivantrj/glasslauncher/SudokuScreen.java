package com.ivantrj.glasslauncher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.KeyEvent;

import java.util.Random;

/** Sudoku: OK on a cell opens a pad of nine digits beside it; Play writes small notes. */
final class SudokuScreen extends SoloScreen {

    static final String[] LEVELS = {"Facile", "Moyen", "Difficile", "Expert"};
    private static final int[] BASE = {300, 700, 1300, 2200}, LIMIT = {600, 1200, 2100, 3000};
    private static final float SIDE = 100, LEFT = 262, TOP = 104, KEY = 92, PAD_W = 330, PAD_H = 440;
    private static final int PAPER = 0xFFFFF1D2, MINE = 0xFF1D62B5, WRONG = 0xFFD8402A, ERASE = 9, HINT = 10;

    private final int level;
    private final boolean told; // wrong digits turn red at once
    private SudokuGame game;
    private int at, key;
    private boolean pad;
    private final float[] glow = new float[27]; // a finished row, column or box: 1 to 0
    private float wave = -1;                    // the whole grid at the end

    SudokuScreen(Context context, Look look, Host host, Party party, int level, boolean told, Runnable settings) {
        super(context, look, host, party, "Sudoku", settings);
        this.level = level;
        this.told = told;
        setHour(1);
        again();
    }

    @Override
    void again() {
        game = new SudokuGame(level, new Random());
        at = 40;
        pad = false;
        wave = -1;
        java.util.Arrays.fill(glow, 0);
        restartClock();
    }

    // ---------------------------------------------------------------- keys

    @Override
    void press(int k, boolean repeat) {
        if (wave >= 0) return;
        if (pad) {
            pad(k, repeat);
            return;
        }
        int x = at % 9, y = at / 9;
        if (k == KeyEvent.KEYCODE_DPAD_LEFT) x = (x + 8) % 9;
        else if (k == KeyEvent.KEYCODE_DPAD_RIGHT) x = (x + 1) % 9;
        else if (k == KeyEvent.KEYCODE_DPAD_UP) y = (y + 8) % 9;
        else if (k == KeyEvent.KEYCODE_DPAD_DOWN) y = (y + 1) % 9;
        else if (k == KeyEvent.KEYCODE_DPAD_CENTER && !repeat) {
            if (game.fixed(at)) Sounds.play("miss", .5f, 1);
            else {
                pad = true;
                key = game.cells[at] > 0 ? game.cells[at] - 1 : 4;
                Sounds.play("tick");
            }
        }
        at = y * 9 + x;
    }

    private void pad(int k, boolean repeat) {
        int before = key;
        if (k == KeyEvent.KEYCODE_DPAD_LEFT && (key < ERASE ? key % 3 > 0 : key == HINT)) key--;
        else if (k == KeyEvent.KEYCODE_DPAD_RIGHT && (key < ERASE ? key % 3 < 2 : key == ERASE)) key++;
        else if (k == KeyEvent.KEYCODE_DPAD_UP) key = key >= ERASE ? key == ERASE ? 6 : 8 : key >= 3 ? key - 3 : key;
        else if (k == KeyEvent.KEYCODE_DPAD_DOWN && key < ERASE) key = key < 6 ? key + 3 : key == 8 ? HINT : ERASE;
        else if (k == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE && !repeat && key < ERASE) {
            game.note(at, key + 1);
            Sounds.play("turn");
        } else if (k == KeyEvent.KEYCODE_DPAD_CENTER && !repeat) write();
        if (key != before) Sounds.play("tick");
    }

    private void write() {
        boolean[] was = new boolean[27];
        for (int g = 0; g < 27; g++) was[g] = game.complete(g);
        if (key == HINT) game.hint(at);
        else game.put(at, key == ERASE ? 0 : key + 1);
        pad = false;
        boolean wrong = told && game.cells[at] != 0 && game.cells[at] != game.solution[at], line = false;
        for (int g = 0; g < 27; g++) if (!was[g] && game.complete(g)) {
            glow[g] = 1;
            line = true;
        }
        Sounds.play(wrong ? "miss" : line ? "match" : "wood");
        if (game.won()) wave = 0;
    }

    @Override
    boolean letGo() {
        boolean was = pad;
        pad = false;
        return was;
    }

    @Override
    Runnable undo() { return game.canUndo() && wave < 0 ? game::undo : null; }

    private void won() {
        int t = seconds(), points = Math.max(50, BASE[level] + Math.max(0, LIMIT[level] - t) - 100 * game.hints - (told ? 50 * game.errors : 0));
        String stand = host.scores().record("sudoku", level + 1, party, points);
        over("Grille terminée", "En " + clock(t) + ", " + points + " points." + stand);
    }

    // ---------------------------------------------------------------- drawing

    @Override
    boolean animated() {
        for (float g : glow) if (g > 0) return true;
        return wave >= 0;
    }

    @Override
    void board(Canvas c, long now, float dt) {
        for (int g = 0; g < 27; g++) glow[g] = Math.max(0, glow[g] - dt / 900);
        if (wave >= 0 && choices == null && (wave += dt / 1500) >= 1) won();
        look.shadow(c, LEFT, TOP + 9 * SIDE, 9 * SIDE, 46);
        look.block(c, LEFT - 14, TOP - 14, 9 * SIDE + 28, 9 * SIDE + 28, 20, Look.INK);
        for (int i = 0; i < SudokuGame.SIZE; i++) cell(c, i);
        float x = LEFT + at % 9 * SIDE, y = TOP + at / 9 * SIDE;
        look.frame(c, x + 5, y + 5, SIDE - 10, SIDE - 10, 9, Look.PLAYERS[0]);
        if (pad) pad(c, x, y);
    }

    private void cell(Canvas c, int i) {
        int row = i / 9, column = i % 9, here = game.cells[at], v = game.cells[i];
        float x = LEFT + column * SIDE, y = TOP + row * SIDE, l = column % 3 == 0 ? 4 : 1.5f, t = row % 3 == 0 ? 4 : 1.5f;
        int paper = (SudokuGame.box(i) & 1) == 0 ? PAPER : 0xFFF3E2B9;
        if (i != at && SudokuGame.linked(i, at)) paper = Look.mix(paper, 0xFF86BD68, .3f);
        if (v != 0 && v == here) paper = 0xFFFFD27C;
        float lit = Math.max(glow[row], Math.max(glow[9 + column], glow[18 + SudokuGame.box(i)]));
        if (wave >= 0) lit = Math.max(0, 1 - Math.abs(wave * 24 - 3 - row - column) / 3);
        look.rect(c, x + l, y + t, SIDE - l - (column % 3 == 2 ? 4 : 1.5f), SIDE - t - (row % 3 == 2 ? 4 : 1.5f), Look.mix(paper, Look.PLAYERS[2], lit));
        if (v == 0) {
            for (int d = 1; d <= 9; d++) {
                if ((game.notes[i] >> d & 1) != 0) look.say(c, String.valueOf(d), x + 22 + (d - 1) % 3 * 28, y + 33 + (d - 1) / 3 * 28, 27, d == here ? WRONG : 0xFF4B5F52, Paint.Align.CENTER);
            }
            return;
        }
        boolean wrong = told ? v != game.solution[i] : game.clash(i) && !game.given[i];
        look.title(c, String.valueOf(v), x + SIDE / 2, y + 75, 72, wrong ? WRONG : game.given[i] ? Look.INK : game.hinted[i] ? 0xFF7A5FE0 : MINE, Paint.Align.CENTER);
        if (wrong) look.rect(c, x + 26, y + 84, SIDE - 52, 6, WRONG);
    }

    /** Beside the cell, never over it. */
    private void pad(Canvas c, float cx, float cy) {
        float x = at % 9 < 5 ? cx + SIDE + 26 : cx - PAD_W - 26, y = Math.max(60, Math.min(TOP + 9 * SIDE - PAD_H, cy + SIDE / 2 - PAD_H / 2));
        look.block(c, x, y, PAD_W, PAD_H, 22, Look.SLAB);
        for (int k = 0; k <= HINT; k++) {
            boolean on = k == key, digit = k < ERASE;
            float w = digit ? KEY : 143, kx = digit ? x + 19 + k % 3 * 100 : x + 19 + (k - ERASE) * 149, ky = digit ? y + 20 + k / 3 * 100 : y + 324;
            int face = on ? Look.PLAYERS[1] : digit ? 0xFF1F5144 : 0xFF17443A;
            look.block(c, kx, ky - (on ? 6 : 0), w, KEY, 8, face);
            if (!digit) {
                look.titleFit(c, k == ERASE ? "Effacer" : "Indice", kx + w / 2, ky + 58 - (on ? 6 : 0), 34, w - 16, Look.readableOn(face), Paint.Align.CENTER);
                continue;
            }
            boolean noted = (game.notes[at] >> k + 1 & 1) != 0, spent = game.count(k + 1) >= 9;
            look.title(c, String.valueOf(k + 1), kx + w / 2, ky + 70 - (on ? 6 : 0), 64, spent ? Look.mix(face, Color.BLACK, .35f) : Look.readableOn(face), Paint.Align.CENTER);
            if (noted) look.dot(c, kx + w - 14, ky + 14, 8, Look.PLAYERS[0]);
        }
    }

    @Override
    String[] help() { return pad ? new String[] {"OK écrit le chiffre", "⏯ le met en petit, en note"} : new String[] {"OK ouvre les chiffres", "Retour : pause et annuler"}; }

    @Override
    void panel(Canvas c, float y) {
        look.title(c, LEVELS[level], PANEL + 30, y + 20, 52, Look.CREAM, Paint.Align.LEFT);
        for (int d = 1; d <= 9; d++) { // what is left of each digit
            int left = Math.max(0, 9 - game.count(d));
            float x = PANEL + 30 + (d - 1) % 3 * 118, top = y + 60 + (d - 1) / 3 * 104;
            look.block(c, x, top, 104, 86, 8, left == 0 ? 0xFF1B4A3D : 0xFF24614F);
            look.title(c, String.valueOf(d), x + 14, top + 62, 56, left == 0 ? 0xFF4D7A6A : Look.CREAM, Paint.Align.LEFT);
            look.title(c, left == 0 ? "ok" : String.valueOf(left), x + 92, top + 60, 32, left == 0 ? 0xFF4D7A6A : Look.PLAYERS[1], Paint.Align.RIGHT);
        }
        String line = told ? game.errors == 0 ? "Aucune erreur" : game.errors + (game.errors > 1 ? " erreurs" : " erreur") : "Erreurs cachées";
        if (!told && game.full() && !game.won()) line = "La grille est pleine, mais il reste des erreurs.";
        if (game.hints > 0) line += ", " + game.hints + (game.hints > 1 ? " indices" : " indice");
        lines(c, line, y + 420, 32, Look.CREAM);
    }
}
