package com.ivantrj.glasslauncher;

import android.content.Context;
import android.graphics.Canvas;
import android.view.KeyEvent;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.Random;

/** Bataille navale: against the TV, or two people whose fleets only show on their own phone. */
final class SeaScreen extends SoloScreen {

    private static final int N = SeaGame.SIZE, FLIGHT = 620, BURST = 620;
    private static final int START = 0, MIX = 1, ON_SEA = 2;

    private final int level; // -1 for two people
    private final boolean again, crates;
    private final PowerShow show;
    private Power crate;    // being opened, until the game goes on
    private final Random random = new Random();
    private final SeaPainter painter;
    private SeaGame game;
    private final boolean[] ready = new boolean[2];
    private int focus, cursor, target, first;   // focus: a button, or the sea
    private int held = -1, heldAt, homeAt;      // the ship in hand, and where it was
    private boolean heldDown, homeDown;
    private int shell = -1, result = -1, round;  // the square a shell flies to, then what it did there
    private float flight;                       // 0 to 1 in the air, 1 to 2 while it bursts
    private String news = "";

    SeaScreen(Context context, Look look, Host host, Party party, int level, boolean again, boolean crates, Runnable settings) {
        super(context, look, host, party, "Bataille navale", settings);
        this.level = level;
        this.again = again;
        this.crates = crates;
        show = new PowerShow(look);
        painter = new SeaPainter(look);
        setHour(1);
        again();
    }

    @Override
    void again() {
        round++;
        game = new SeaGame(again, level >= 0 ? 0 : first++ % 2, random);
        ready[0] = false;
        ready[1] = level >= 0;
        focus = START;
        cursor = 44;
        target = 44;
        held = shell = result = -1;
        news = "";
        crate = null;
        show.clear();
        restartClock();
    }

    private boolean placing() { return !ready[0] || !ready[1]; }

    private boolean bots() { return level >= 0 && game.turn == 1; }

    private String name(int side) { return party != null && side < party.names.length ? party.names[side] : level >= 0 && side == 1 ? "La télé" : "Vous"; }

    // ---------------------------------------------------------------- the game

    private void ready(int side) {
        if (ready[side]) return;
        ready[side] = true;
        if (!placing()) {
            news = "";
            if (crates) for (SeaGame.Fleet f : game.fleets) f.drop(random);
            restartClock();
        }
        invalidate();
    }

    private void aim(int cell) {
        if (placing() || shell >= 0 || crate != null || game.winner >= 0 || game.fleets[1 - game.turn].shot[cell]) return;
        shell = cell;
        Sounds.play("shell");
        flight = 0;
        result = -1;
        invalidate();
    }

    /** The shell flies, falls, and only then does the game know. */
    private void fly(float dt) {
        if (shell < 0 || choices != null) return;
        flight += dt / (flight < 1 ? FLIGHT : BURST);
        if (flight >= 1 && result < 0) land();
        if (flight < 2) return;
        int cell = shell;
        shell = -1;
        if (game.winner < 0 && game.found != null) open(cell);
        else goOn();
    }

    private void goOn() {
        if (game.winner >= 0) finish();
        else if (bots()) think(500);
    }

    /** The left side of the sea of that player. */
    private float sea(int side) { return side == (level >= 0 ? 0 : 1) ? SeaPainter.RIGHT : SeaPainter.LEFT; }

    private void open(int cell) {
        Power power = crate = game.found;
        int by = shooter;
        String other = name(1 - by), line;
        switch (power) {
            case BOMB: line = "Les cases voisines explosent aussi"; break;
            case RADAR: line = "Un morceau de bateau est repéré"; break;
            case CLOVER: line = (level >= 0 && by == 0 ? "Vous tirez" : name(by) + " tire") + " encore une fois"; break;
            default: line = level >= 0 && by == 0 ? "Un obus revient sur votre mer" : "Un obus revient sur la mer de " + name(by);
        }
        float s = SeaPainter.S, x = sea(1 - by) + (cell % N + .5f) * s, y = SeaPainter.TOP + (cell / N + .5f) * s;
        boolean back = power == Power.TWISTER;
        show.start(power, line, x, y, back ? sea(by) + N * s / 2 : x, back ? SeaPainter.TOP + N * s / 2 : y, () -> {
            java.util.List<Integer> touched = game.open(by, cell, power, random);
            boolean hit = false;
            for (int i : touched) hit |= game.fleets[back ? by : 1 - by].ship(i) >= 0;
            if (power == Power.RADAR) news = touched.isEmpty() ? "Radar : plus rien à trouver" : "Radar : un bateau en " + SeaGame.name(touched.get(0));
            else if (power == Power.CLOVER) news = "Trèfle : encore un tir";
            else news = power.title + " : " + (hit ? "touché" : "dans l'eau");
            if (hit && power != Power.RADAR) Sounds.play("boom");
        });
    }

    private int shooter;

    private void land() {
        shooter = game.turn;
        int ship = game.fleets[1 - shooter].ship(shell);
        result = game.fire(shell);
        Sounds.play(result == SeaGame.MISS ? "splash" : result == SeaGame.HIT ? "boom" : "sunk");
        if (result != SeaGame.MISS && result != SeaGame.HIT) Glow.show(Glow.FIRE);
        news = SeaGame.name(shell) + " : " + (result == SeaGame.MISS ? "dans l'eau" : result == SeaGame.HIT ? "touché" : SeaGame.NAMES[ship] + " est coulé");
    }

    private void think(long wait) {
        int now = round;
        postDelayed(() -> {
            if (now != round || !bots() || shell >= 0 || crate != null) return;
            if (choices != null) think(500); // paused
            else aim(new SeaBot(level, random).choose(game.fleets[0]));
        }, wait);
    }

    private void finish() {
        int w = game.winner;
        String how = game.shots[w] + " tirs, dont " + game.hits[w] + " au but.";
        if (level >= 0) Sounds.play(w == 0 ? "win" : "lose");
        if (level >= 0) over(w == 0 ? "Victoire en mer" : "Votre flotte est au fond", w == 0 ? "Vous battez le niveau " + ChessBot.LEVELS[level].toLowerCase(java.util.Locale.FRENCH) + " en " + how : "La télé gagne en " + how);
        else over(name(w) + " gagne", "En " + how + host.scores().record("navale", party, w == 0 ? 1 : 0, w == 1 ? 1 : 0));
    }

    // ---------------------------------------------------------------- the remote

    @Override
    void press(int key, boolean repeat) {
        if (!placing()) shoot(key, repeat);
        else if (level < 0) {
            if (key == KeyEvent.KEYCODE_DPAD_CENTER && !repeat) for (int i = 0; i < 2; i++) if (!party.room.seats.get(i).here()) ready(i); // for a phone that is gone
        } else if (held >= 0) carry(key, repeat);
        else if (focus == ON_SEA) overSea(key, repeat);
        else if (key == KeyEvent.KEYCODE_DPAD_UP) focus = START;
        else if (key == KeyEvent.KEYCODE_DPAD_DOWN) focus = MIX;
        else if (key == KeyEvent.KEYCODE_DPAD_RIGHT) focus = ON_SEA;
        else if (key == KeyEvent.KEYCODE_DPAD_CENTER && !repeat) {
            if (focus == MIX) game.fleets[0].mix(random);
            else ready(0);
        }
    }

    private static int moved(int cell, int key) {
        int x = cell % N, y = cell / N;
        if (key == KeyEvent.KEYCODE_DPAD_LEFT && x > 0) return cell - 1;
        if (key == KeyEvent.KEYCODE_DPAD_RIGHT && x < N - 1) return cell + 1;
        if (key == KeyEvent.KEYCODE_DPAD_UP && y > 0) return cell - N;
        if (key == KeyEvent.KEYCODE_DPAD_DOWN && y < N - 1) return cell + N;
        return cell;
    }

    /** The remote fires against the TV, or for a phone that is gone. */
    private boolean remote() { return level >= 0 ? !bots() : !party.room.seats.get(game.turn).here(); }

    private void shoot(int key, boolean repeat) {
        if (!remote()) return;
        if (key == KeyEvent.KEYCODE_DPAD_CENTER) {
            if (!repeat) aim(target);
        } else target = moved(target, key);
    }

    private void overSea(int key, boolean repeat) {
        if (key == KeyEvent.KEYCODE_DPAD_LEFT && cursor % N == 0) focus = START;
        else if (key == KeyEvent.KEYCODE_DPAD_CENTER && !repeat) {
            SeaGame.Fleet f = game.fleets[0];
            held = f.ship(cursor);
            if (held < 0) return;
            heldAt = homeAt = f.at[held];
            heldDown = homeDown = f.down[held];
            f.at[held] = -1;
        } else cursor = moved(cursor, key);
    }

    private void carry(int key, boolean repeat) {
        if (key == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE && !repeat) {
            heldDown = !heldDown;
            while (!SeaGame.Fleet.inside(held, heldAt, heldDown)) heldAt -= heldDown ? N : 1; // turned near an edge
        } else if (key == KeyEvent.KEYCODE_DPAD_CENTER && !repeat) {
            if (game.fleets[0].place(held, heldAt, heldDown)) {
                cursor = heldAt;
                held = -1;
            }
        } else {
            int to = moved(heldAt, key);
            if (SeaGame.Fleet.inside(held, to, heldDown)) heldAt = to;
        }
    }

    @Override
    boolean letGo() {
        if (held < 0) {
            boolean back = placing() && level >= 0 && focus == ON_SEA; // back to the buttons first
            if (back) focus = START;
            return back;
        }
        game.fleets[0].place(held, homeAt, homeDown);
        held = -1;
        return true;
    }

    @Override
    String[] help() {
        if (!placing()) return new String[] {level < 0 ? "Visez sur le téléphone" : "Flèches : viser, OK : tirer", again ? "Touché : on rejoue" : "Chacun son tour"};
        return level < 0 ? new String[] {"Placez vos bateaux", "sur le téléphone"} : held >= 0 ? new String[] {"⏯ tourne, OK pose", "Retour : comme avant"} : new String[] {"Flèche droite : la mer", "OK soulève un bateau"};
    }

    // ---------------------------------------------------------------- phones

    @Override
    JSONObject playing(int player) throws JSONException {
        SeaGame.Fleet mine = game.fleets[player], theirs = game.fleets[1 - player];
        boolean me = !placing() && game.turn == player && shell < 0 && crate == null;
        JSONArray fleet = new JSONArray(), wrecks = new JSONArray();
        StringBuilder a = new StringBuilder(), b = new StringBuilder();
        for (int k = 0; k < SeaGame.SHIPS; k++) {
            if (mine.at[k] >= 0) fleet.put(new JSONArray().put(k).put(mine.at[k]).put(mine.down[k] ? 1 : 0));
            if (theirs.sunk(k)) wrecks.put(new JSONArray().put(k).put(theirs.at[k]).put(theirs.down[k] ? 1 : 0));
        }
        for (int i = 0; i < SeaGame.CELLS; i++) {
            a.append(mine.seen(i));
            b.append(theirs.seen(i));
        }
        String other = name(1 - player), title = !ready[player] ? "Placez votre flotte" : placing() ? "C'est prêt" : me ? "À vous de tirer" : game.turn == player ? "Feu" : "À " + (level >= 0 ? "la télé" : other);
        String line = !ready[player] ? "Touchez un bateau, puis la case où le mettre." : placing() ? other + " place encore ses bateaux." : news;
        return new JSONObject().put("v", "sea").put("id", round * 2 + (ready[player] ? 1 : 0)).put("stage", ready[player] ? "fire" : "place").put("title", title).put("line", line)
                .put("can", me).put("mine", a.toString()).put("theirs", b.toString()).put("fleet", fleet).put("wrecks", wrecks);
    }

    @Override
    void tapped(int player, JSONObject m) {
        SeaGame.Fleet mine = game.fleets[player];
        int at = m.optInt("at", -1), k = m.optInt("k", -1);
        String what = m.optString("t");
        if (at >= SeaGame.CELLS) return;
        if (ready[player]) {
            if (what.equals("fire") && at >= 0 && game.turn == player) aim(at);
            return;
        }
        letGo(); // the remote had one in hand
        if (what.equals("ship") && k >= 0 && k < SeaGame.SHIPS) mine.place(k, at, m.optInt("down") == 1);
        else if (what.equals("mix")) mine.mix(random);
        else if (what.equals("ready")) ready(player);
        invalidate();
    }

    // ---------------------------------------------------------------- drawing

    @Override
    boolean animated() { return shell >= 0 || crate != null; }

    @Override
    void board(Canvas c, long now, float dt) {
        fly(dt);
        if (choices == null) show.step(dt);
        if (crate != null && !show.on() && choices == null) {
            crate = null;
            goOn();
        }
        boolean over = game.winner >= 0 && shell < 0;
        c.save();
        c.translate(show.shake(), 0);
        seas(c, over);
        c.restore();
    }

    @Override
    void above(Canvas c) { show.draw(c); }

    private void seas(Canvas c, boolean over) {
        for (int side = 0; side < 2; side++) {
            float x = sea(side);
            boolean own = level >= 0 && side == 0;
            if (placing() && level >= 0 && side == 1) {
                painter.buttons(c, focus);
                continue;
            }
            painter.sea(c, x, name(side), pawn(side), game.fleets[side], own || over, placing() ? own ? "Votre flotte" : ready[side] ? "Prêt" : "Place ses bateaux" : null, !placing() && (shell >= 0 && result >= 0 ? shooter : game.turn) != side && !over);
            if (own && placing()) painter.hand(c, x, held, heldAt, heldDown, held >= 0 && game.fleets[0].fits(held, heldAt, heldDown), focus == ON_SEA ? cursor : -1);
        }
        if (placing()) return;
        if (remote() && shell < 0 && crate == null && !over) painter.target(c, level >= 0 || game.turn == 1 ? SeaPainter.LEFT : SeaPainter.RIGHT, target, game.fleets[1 - game.turn].shot[target]);
        if (shell >= 0) shell(c);
    }

    private String pawn(int side) { return party == null || side >= party.shapes.length ? null : Party.SHAPES[party.shapes[side]] + side; }

    private void shell(Canvas c) {
        int from = result < 0 ? game.turn : shooter;
        boolean leftwards = level >= 0 ? from == 0 : from == 1; // the shooter's own sea is on the other side
        painter.shell(c, leftwards ? SeaPainter.RIGHT : SeaPainter.LEFT, leftwards ? SeaPainter.LEFT : SeaPainter.RIGHT, shell, flight, result);
    }

    @Override
    void panel(Canvas c, float y) {
        String who = placing() ? "Avant la bataille" : game.winner >= 0 ? name(game.winner) : bots() ? "La télé vise" : level >= 0 ? "À vous" : "À " + name(game.turn);
        look.titleFit(c, who, PANEL + 30, y + 30, 54, PANEL_W - 60, Look.CREAM, android.graphics.Paint.Align.LEFT);
        float at = y + 84;
        if (level >= 0) at = lines(c, "Niveau " + ChessBot.LEVELS[level].toLowerCase(java.util.Locale.FRENCH), at, 32, Look.CREAM);
        if (!news.isEmpty()) lines(c, news, at + 24, 40, news.endsWith("l'eau") ? Look.CREAM : Look.PLAYERS[1]);
        if (!placing()) for (int i = 0; i < 2; i++) lines(c, name(i) + " : " + game.hits[i] + " au but sur " + game.shots[i], 740 + i * 74, 30, Look.CREAM);
    }

    @Override
    void release() {
        super.release();
        round++;
    }
}
