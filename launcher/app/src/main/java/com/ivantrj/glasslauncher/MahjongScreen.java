package com.ivantrj.glasslauncher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.KeyEvent;

import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Mahjong solitaire on the TV: the cursor only visits the tiles that are free. */
final class MahjongScreen extends SoloScreen {

    static final int CLASSIC = 0, FIGURES = 1, PHOTOS = 2, FEWEST = 6; // photos it takes to play with them

    private final boolean turtle;
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final float w, h, left, top;
    private MahjongTiles faces; // null while the photos load
    private MahjongGame game;
    private MahjongGame.Tile at, held;
    private MahjongGame.Tile[] going, shown; // leaving the board; pointed at by the hint
    private float gone = 1;                  // of the two that leave
    private int hints, shuffles;
    private static int shape = -1; // of the last game

    MahjongScreen(Context context, Look look, Host host, Party party, boolean turtle, int kind, Runnable settings) {
        super(context, look, host, party, "Mahjong", settings);
        this.turtle = turtle;
        w = turtle ? 82 : 122;
        h = turtle ? 106 : 158;
        left = turtle ? 82 : 76;
        top = turtle ? 166 : 170;
        setHour(3);
        if (kind != PHOTOS) {
            faces = new MahjongTiles(look, null, kind == FIGURES);
            again();
            return;
        }
        io.execute(() -> {
            List<android.graphics.Bitmap> photos = MemoryPhotos.load(context, MahjongTiles.FACES, 128);
            post(() -> {
                if (photos.size() < FEWEST) {
                    over("Photos illisibles", "Certaines photos ne s'ouvrent pas.", new String[] {"Changer les réglages", "Quitter"}, settings, host::openMenu);
                    return;
                }
                faces = new MahjongTiles(look, photos, false);
                again();
            });
        });
    }

    @Override
    void again() {
        String[] names = turtle ? MahjongShapes.LARGE_NAMES : MahjongShapes.SMALL_NAMES;
        shape = shape < 0 ? new Random().nextInt(names.length) : (shape + 1 + new Random().nextInt(names.length - 1)) % names.length; // never twice the same
        game = new MahjongGame(turtle, shape, faces.faces(), new Random());
        held = null;
        going = shown = null;
        gone = 1;
        hints = shuffles = 0;
        List<MahjongGame.Tile> free = game.free();
        at = free.get(free.size() / 2);
        restartClock();
    }

    // ---------------------------------------------------------------- keys

    @Override
    void press(int key, boolean repeat) {
        if (game == null) return;
        if (key == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) {
            if (!repeat) hint();
        } else if (key == KeyEvent.KEYCODE_DPAD_CENTER) {
            if (!repeat) choose();
        } else {
            step(key);
        }
    }

    private void hint() {
        shown = game.hint();
        if (shown == null) return;
        hints++;
        at = shown[0];
        held = null;
    }

    private void choose() {
        shown = null;
        Sounds.play("tile");
        if (held == null || held == at || held.face != at.face) {
            held = held == at ? null : at;
            return;
        }
        MahjongGame.Tile a = held, b = at;
        if (!game.take(a, b)) return;
        Sounds.play("match");
        going = new MahjongGame.Tile[] {a, b};
        gone = 0;
        held = null;
        nearest(b);
        if (game.left() == 0) finish();
        else if (game.hint() == null) stuck();
    }

    private void nearest(MahjongGame.Tile from) {
        float best = Float.MAX_VALUE;
        for (MahjongGame.Tile t : game.free()) {
            float d = Math.abs(t.x - from.x) + Math.abs(t.y - from.y) + Math.abs(t.z - from.z) * .5f;
            if (d >= best) continue;
            best = d;
            at = t;
        }
    }

    /** The closest free tile that way; one straight ahead is better than one aside. */
    private void step(int key) {
        int dx = key == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : key == KeyEvent.KEYCODE_DPAD_RIGHT ? 1 : 0, dy = key == KeyEvent.KEYCODE_DPAD_UP ? -1 : key == KeyEvent.KEYCODE_DPAD_DOWN ? 1 : 0;
        MahjongGame.Tile best = null;
        float least = Float.MAX_VALUE;
        for (MahjongGame.Tile t : game.free()) {
            float x = x(t) - x(at), y = y(t) - y(at), ahead = x * dx + y * dy, aside = Math.abs(x * dy) + Math.abs(y * dx);
            if (ahead < 8 || ahead + 2.2f * aside >= least) continue;
            least = ahead + 2.2f * aside;
            best = t;
        }
        if (best != null) at = best;
    }

    private void stuck() {
        over("Plus aucune paire", game.left() + " tuiles restent.", new String[] {"Mélanger ce qui reste", "Annuler la dernière paire", "Rejouer", "Quitter"}, () -> {
            shuffles++;
            resume();
            if (game.shuffle()) nearest(at);
            else over("Rien à faire", "Les dernières tuiles sont l'une sur l'autre.");
        }, () -> { resume(); takeBack(); }, this::again, host::openMenu);
    }

    private void finish() {
        int t = seconds(), points = Math.max(100, (turtle ? 1000 : 500) + Math.max(0, (turtle ? 1500 : 700) - t) - 30 * hints - 150 * shuffles);
        String stand = host.scores().record("mahjong", turtle ? 2 : 1, party, points);
        over("Réussi", "En " + clock(t) + (hints > 0 ? ", avec " + hints + (hints > 1 ? " indices" : " indice") : "") + ". " + points + " points." + stand);
    }

    @Override
    Runnable undo() { return game == null || game.left() == game.tiles.size() ? null : this::takeBack; }

    private void takeBack() {
        game.takeBack();
        held = null;
        going = null;
        nearest(at);
    }

    @Override
    boolean letGo() {
        boolean had = held != null;
        held = null;
        return had;
    }

    @Override
    String[] help() { return new String[] {"OK : choisir deux pareilles", "⏯ montre une paire"}; }

    // ---------------------------------------------------------------- drawing

    @Override
    boolean animated() { return gone < 1; }

    private float x(MahjongGame.Tile t) { return left + t.x * w / 2 + t.z * 9; }

    private float y(MahjongGame.Tile t) { return top + t.y * h / 2 - t.z * 9; }

    @Override
    void board(Canvas c, long now, float dt) {
        if (game == null) {
            look.title(c, "On choisit les photos", left, 560, 100, Look.INK, Paint.Align.LEFT);
            return;
        }
        for (MahjongGame.Tile t : game.tiles) if (!t.gone) tile(c, t);
        if (going != null) {
            gone = Math.min(1, gone + dt / 260);
            for (MahjongGame.Tile t : going) if (gone < 1) {
                float k = 1 - gone, cx = x(t) + w / 2, cy = y(t) + h / 2 - 50 * gone;
                look.block(c, cx - w * k / 2, cy - h * k / 2, w * k, h * k, 9 * k, Look.PLAYERS[1]);
            }
        }
        look.frame(c, x(at), y(at), w - 2, h - 2, 7, Look.PLAYERS[0]);
    }

    private void tile(Canvas c, MahjongGame.Tile t) {
        boolean free = game.free(t), lit = t == held || shown != null && Arrays.asList(shown).contains(t);
        float x = x(t), y = y(t);
        if (t.z > 0) look.rect(c, x - 10, y + 10, w - 2, h - 2, Look.alpha(Look.INK, .32f)); // it stands on others
        look.block(c, x, y, w - 2, h - 2, 9, lit ? Look.PLAYERS[1] : free ? 0xFFFFF6E4 : 0xFFD9CFB4);
        faces.draw(c, t.face, x, y, w - 2, h - 2);
        if (!free) look.rect(c, x, y, w - 2, h - 2, Look.alpha(0xFF5B5A44, .3f)); // cannot be taken yet
    }

    @Override
    void panel(Canvas c, float y) {
        if (game == null) return;
        look.title(c, String.valueOf(game.left()), PANEL + 30, y + 70, 110, Look.CREAM, Paint.Align.LEFT);
        look.say(c, "tuiles. " + (turtle ? MahjongShapes.LARGE_NAMES : MahjongShapes.SMALL_NAMES)[shape], PANEL + 30, y + 116, 32, Look.CREAM, Paint.Align.LEFT);
        MahjongGame.Tile t = held != null ? held : at; // large, for those far from the TV
        look.block(c, PANEL + 102, y + 180, 190, 246, 16, held != null ? Look.PLAYERS[1] : 0xFFFFF6E4);
        faces.draw(c, t.face, PANEL + 102, y + 180, 190, 246);
    }

    @Override
    void release() {
        super.release();
        io.shutdownNow();
    }
}
