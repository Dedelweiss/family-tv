package com.ivantrj.glasslauncher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.KeyEvent;

import java.util.Random;

/** Démineur: OK opens, Play plants a flag. */
final class MinesScreen extends SoloScreen {

    static final String[] LEVELS = {"Facile", "Moyen", "Difficile"};
    private static final int[][] SIZES = {{10, 7, 9}, {15, 9, 22}, {20, 11, 40}};
    private static final int[] BASE = {200, 600, 1500}, LIMIT = {180, 600, 1500};
    private static final int[] NUMBERS = {0, 0xFF1D62B5, 0xFF1F7A5C, 0xFFD8402A, 0xFF5B3FC0, 0xFF9A3B12, 0xFF0F7C86, 0xFF14322A, 0xFF14322A};

    private final int level;
    private final float side, left, top;
    private MinesGame game;
    private int at;
    private float boom; // 0 to 1 after the last step

    MinesScreen(Context context, Look look, Host host, Party party, int level, Runnable settings) {
        super(context, look, host, party, "Démineur", settings);
        this.level = level;
        int[] z = SIZES[level];
        side = Math.min(1270f / z[0], 900f / z[1]);
        left = 96 + (1270 - side * z[0]) / 2;
        top = 100 + (910 - side * z[1]) / 2;
        setHour(4);
        again();
    }

    @Override
    void again() {
        int[] z = SIZES[level];
        game = new MinesGame(z[0], z[1], z[2], new Random());
        at = z[1] / 2 * z[0] + z[0] / 2;
        boom = 0;
        restartClock();
    }

    @Override
    void press(int key, boolean repeat) {
        if (game.lost) return;
        int x = at % game.columns, y = at / game.columns;
        if (key == KeyEvent.KEYCODE_DPAD_LEFT && x > 0) at--;
        else if (key == KeyEvent.KEYCODE_DPAD_RIGHT && x < game.columns - 1) at++;
        else if (key == KeyEvent.KEYCODE_DPAD_UP && y > 0) at -= game.columns;
        else if (key == KeyEvent.KEYCODE_DPAD_DOWN && y < game.rows - 1) at += game.columns;
        else if (key == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE && !repeat) {
            game.flag(at);
            Sounds.play("flag");
        } else if (key == KeyEvent.KEYCODE_DPAD_CENTER && !repeat) step();
    }

    private void step() {
        boolean first = !game.laid;
        game.step(at, 600);
        if (first) restartClock();
        Sounds.play(game.lost ? "boom" : "dig");
        if (!game.won()) return;
        int t = seconds(), points = BASE[level] + Math.max(0, LIMIT[level] - t);
        String stand = host.scores().record("demineur", level + 1, party, points);
        over("Terrain dégagé", "En " + clock(t) + ", " + points + " points." + stand);
    }

    @Override
    String[] help() { return new String[] {"OK creuse, ⏯ drapeau", "OK sur un chiffre : autour"}; }

    @Override
    boolean animated() { return game.lost; }

    @Override
    void board(Canvas c, long now, float dt) {
        if (game.lost && choices == null && (boom += dt / 1800) >= 1) over("Boum", "C'était une mine. Rien n'est perdu, sauf cette partie.");
        look.shadow(c, left, top + side * game.rows, side * game.columns, 50);
        look.block(c, left - 12, top - 12, side * game.columns + 24, side * game.rows + 24, 18, Look.INK);
        for (int i = game.state.length - 1; i >= 0; i--) square(c, i);
        float x = left + at % game.columns * side, y = top + at / game.columns * side;
        look.frame(c, x + 3, y + 3, side - 6, side - 6, 7, Look.PLAYERS[0]);
        if (game.lost && boom < .5f) look.dot(c, x + side / 2, y + side / 2, side * 5 * boom, Look.alpha(Look.PLAYERS[1], .8f - 1.6f * boom));
    }

    private void square(Canvas c, int i) {
        float x = left + i % game.columns * side, y = top + i / game.columns * side, s = side - 4, up = side * .1f;
        boolean even = (i % game.columns + i / game.columns) % 2 == 0, shown = game.lost && game.mine[i];
        if (game.state[i] == MinesGame.OPEN || shown) {
            look.rect(c, x + 2, y + 2, s, s, i == game.blast ? Look.PLAYERS[0] : even ? 0xFFE9DCB4 : 0xFFE0D1A4);
            if (game.mine[i]) look.piece(c, "mine", x + side / 2, y + side * .94f, side * .9f);
            else if (game.near[i] > 0) look.title(c, String.valueOf(game.near[i]), x + side / 2, y + side * .73f, side * .64f, NUMBERS[game.near[i]], Paint.Align.CENTER);
            return;
        }
        look.block(c, x + 2, y + 2 + up, s - up, s - up, up, even ? 0xFF4E8D6C : 0xFF478463);
        if (game.state[i] != MinesGame.FLAG) return;
        look.rect(c, x + side * .36f, y + side * .26f, side * .06f, side * .58f, Look.CREAM);
        for (int k = 0; k < 10; k++) look.rect(c, x + side * .42f, y + side * (.27f + k * .03f), side * .038f * (k < 5 ? k + 1 : 10 - k), side * .031f, Look.PLAYERS[0]);
    }

    @Override
    void panel(Canvas c, float y) {
        look.piece(c, "mine", PANEL + 100, y + 130, 160);
        look.title(c, String.valueOf(game.flagsLeft()), PANEL + 200, y + 100, 110, Look.CREAM, Paint.Align.LEFT);
        look.say(c, "à trouver", PANEL + 200, y + 146, 30, Look.CREAM, Paint.Align.LEFT);
        lines(c, game.laid && game.fair ? "Ce terrain se résout sans deviner." : "La première case est toujours sûre.", y + 230, 30, Look.CREAM);
    }
}
