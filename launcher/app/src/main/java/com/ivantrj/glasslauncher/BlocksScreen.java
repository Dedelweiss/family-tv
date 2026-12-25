package com.ivantrj.glasslauncher;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.os.SystemClock;
import android.view.KeyEvent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/** Blocs on screen: the clock that makes pieces fall, the keys, the pause and the records. */
final class BlocksScreen extends GameScreen {

    private static final int CLEAR_MS = 380;

    private final SharedPreferences prefs;
    private final Records records;
    private final BlocksPainter painter;
    private final int firstLevel;
    private final boolean calm;
    private BlocksGame game;
    private Choices choices;  // pause or end; the game is stopped while it shows
    private NameEntry entry;  // asked after a score worth keeping
    private long fellAt, landedAt, clearAt;
    private int waits;

    BlocksScreen(Context context, Look look, Host host, int firstLevel, boolean calm) {
        super(context, look, host);
        this.firstLevel = firstLevel;
        this.calm = calm;
        prefs = context.getSharedPreferences("games", Context.MODE_PRIVATE);
        records = new Records(prefs.getString(key(firstLevel), ""));
        painter = new BlocksPainter(look, records);
        restart();
    }

    /** Each starting level has its own five best scores. */
    private static String key(int level) { return level == 1 ? "blocks" : "blocks" + level; }

    /** The five best of the hardest level somebody has played. */
    static List<Records.Entry> best(SharedPreferences prefs) {
        for (int level = 10; level > 1; level -= 3) {
            List<Records.Entry> found = new Records(prefs.getString(key(level), "")).entries;
            if (!found.isEmpty()) return found;
        }
        return new Records(prefs.getString(key(1), "")).entries;
    }

    private void restart() {
        game = new BlocksGame(new Random(), firstLevel, calm);
        choices = null;
        entry = null;
        clearAt = 0;
        newPiece();
        setHour(0);
        setKeepScreenOn(true);
    }

    private void newPiece() {
        fellAt = SystemClock.uptimeMillis();
        landedAt = 0;
        waits = 0;
        painter.newPiece();
    }

    private boolean playing() { return choices == null && entry == null; }

    @Override
    boolean moving() { return playing(); }

    // ---------------------------------------------------------------- time

    @Override
    void paint(Canvas c, long now, float dt) {
        if (playing()) step(now);
        painter.draw(c, game, dt, clearAt == 0 ? 0 : Math.min(1, (now - clearAt) / (float) CLEAR_MS));
        if (entry != null) entry.draw(look, c);
        else if (choices != null) choices.draw(look, c);
    }

    private void step(long now) {
        if (clearAt > 0) {
            if (now - clearAt < CLEAR_MS) return;
            clearAt = 0;
            game.settle();
            // The day goes by with the rows: morning, noon, sunset, night
            setHour(Math.min(Look.HOURS - 1, game.rows / 10));
            afterLanding(now);
        } else if (game.canFall()) {
            landedAt = 0;
            if (now - fellAt >= game.fallMs()) {
                game.fall();
                painter.fell();
                fellAt = now;
            }
        } else if (landedAt == 0) {
            landedAt = now;
        } else if (now - landedAt >= game.lockMs()) {
            game.lock();
            painter.landed(4);
            Sounds.play("land");
            afterLanding(now);
        }
    }

    private void afterLanding(long now) {
        if (game.over) {
            finish();
        } else if (!game.full.isEmpty()) {
            clearAt = now;
            painter.cleared(game);
            Sounds.play(game.full.size() > 3 ? "four" : "line", 1, Math.min(1.8f, 1 + .1f * Math.max(0, game.combo - 1))); // higher and higher
            if (game.full.size() > 3) Glow.show(Glow.ICE);
        } else {
            if (game.combo == 0) painter.comboOver();
            newPiece();
        }
    }

    // ---------------------------------------------------------------- keys

    @Override
    void onKey(int key, boolean repeat) {
        if (entry != null) entry.onKey(key);
        else if (choices != null) { if (!repeat) choices.onKey(key); }
        else if (key == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) { if (!repeat) pause(); }
        else play(key, repeat);
    }

    private void play(int key, boolean repeat) {
        boolean moved = false;
        switch (key) {
            case KeyEvent.KEYCODE_DPAD_LEFT: moved = slide(-1); break;
            case KeyEvent.KEYCODE_DPAD_RIGHT: moved = slide(1); break;
            case KeyEvent.KEYCODE_DPAD_DOWN:
                if (game.fall()) {
                    game.score++;
                    painter.fell();
                    fellAt = SystemClock.uptimeMillis();
                }
                break;
            case KeyEvent.KEYCODE_MEDIA_FAST_FORWARD:
                if (repeat || clearAt > 0) return;
                game.drop();
                painter.landed(14);
                Sounds.play("slam");
                afterLanding(SystemClock.uptimeMillis());
                break;
            default: // OK or Up
                moved = !repeat && game.rotate();
                if (moved) Sounds.play("turn");
                break;
        }
        // A piece that just landed can still be adjusted, but not for ever
        if (moved && landedAt > 0 && waits++ < game.waits()) landedAt = SystemClock.uptimeMillis();
    }

    private boolean slide(int dx) {
        if (!game.move(dx)) return false;
        painter.slid(dx);
        return true;
    }

    @Override
    void onBack() {
        if (entry != null) entry.onBack();
        else if (choices == null) pause();
        else if (game.over) host.openMenu();
        else resume();
    }

    // ---------------------------------------------------------------- pause and end

    @Override
    void pause() {
        if (!playing()) return;
        setKeepScreenOn(false);
        choices = paused("La partie vous attend.", new String[] {"Reprendre", "Recommencer", "Quitter"},
                this::resume, this::restart, host::openMenu);
        invalidate();
    }

    private void resume() {
        choices = null;
        long now = SystemClock.uptimeMillis();
        fellAt = now;
        if (landedAt > 0) landedAt = now;
        if (clearAt > 0) clearAt = now;
        setKeepScreenOn(true);
    }

    private void finish() {
        Sounds.play("lose");
        setKeepScreenOn(false);
        int place = calm ? -1 : records.place(game.score);
        String title = place == 0 ? "Record battu" : place > 0 ? "Dans les cinq meilleurs" : "Terminé";
        if (game.score == 0 || calm) askAgain(title);
        else askWho(title);
    }

    /** The family signs, the last one to have played first. */
    private void askWho(String title) {
        Scores all = host.scores();
        List<Family.Person> people = new ArrayList<>(all.family.people);
        Family.Person last = all.family.byId(prefs.getInt("blocksPlayer", 0));
        if (people.remove(last)) people.add(0, last);
        List<String> labels = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();
        for (Family.Person p : people) {
            labels.add(p.name);
            actions.add(() -> sign(p, title));
        }
        if (people.size() < Family.MAX) {
            labels.add("Nouveau prénom");
            actions.add(() -> entry = new NameEntry("", name -> {
                entry = null;
                Family.Person p = all.family.add(name, all.family.freeShape());
                if (p == null) return;
                all.saveFamily();
                sign(p, title);
            }, () -> entry = null));
        }
        labels.add("Ne pas l'enregistrer");
        actions.add(() -> askAgain(title));
        choices = new Choices(title, BlocksPainter.points(game.score) + " points. Qui a joué ?", labels.toArray(new String[0]), actions.toArray(new Runnable[0]));
    }

    private void sign(Family.Person p, String title) {
        records.add(p.name, game.score);
        prefs.edit().putString(key(firstLevel), records.save()).putInt("blocksPlayer", p.id).apply();
        host.scores().record("blocs", (firstLevel + 2) / 3, Party.of(Collections.singletonList(p)), game.score);
        askAgain(title);
    }

    private void askAgain(String title) {
        choices = new Choices(title, BlocksPainter.points(game.score) + " points, niveau " + game.level(),
                new String[] {"Rejouer", "Quitter"}, this::restart, host::openMenu);
    }
}
