package com.ivantrj.glasslauncher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.KeyEvent;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Billard against the TV or between two people, with the remote or with the phones. */
final class BilliardScreen extends SoloScreen {

    private static final int PLACE = 0, AIM = 1, STRIKE = 2, ROLL = 3, THINK = 4, SHOW = 5; // SHOW: the TV turns its cue
    private static final String[] SPINS = {"Au centre", "Coulé", "Rétro"};
    private static final double[] SPIN = {0, 1.2, -1.2};

    private final int level, help; // level -1 for two people
    private final BilliardPainter art;
    private final Random random = new Random();
    private final ExecutorService mind = Executors.newSingleThreadExecutor();
    private BilliardGame game;
    private int state, starter, thought, held; // held: how long a key has been down
    private double aim, target, spin, late;    // late: time the balls still have to live
    private int force = 5, effect, counted;
    private float clock;                       // of the present state, in milliseconds
    private String word = "";

    BilliardScreen(Context context, Look look, Host host, Party party, int level, int help, Runnable settings) {
        super(context, look, host, party, "Billard", settings);
        this.level = level;
        this.help = help;
        art = new BilliardPainter(look);
        starter = level >= 0 ? 0 : random.nextInt(2);
        setHour(4);
        again();
    }

    @Override
    void again() {
        game = new BilliardGame(random, starter);
        starter = 1 - starter; // each breaks in turn
        word = name(game.turn) + (you(game.turn) ? " cassez." : " casse.");
        force = 9;
        restartClock();
        next();
    }

    private boolean bot(int side) { return level >= 0 && side == 1; }

    private boolean you(int side) { return level >= 0 && side == 0; }

    private String name(int side) { return level < 0 ? party.names[side] : side == 0 ? "Vous" : "La télé"; }

    // ---------------------------------------------------------------- a turn

    private void enter(int to) {
        state = to;
        clock = 0;
        invalidate();
    }

    private void next() {
        thought++;
        effect = 0;
        if (!bot(game.turn)) {
            point(0);
            enter(game.inHand ? PLACE : AIM);
            return;
        }
        enter(THINK);
        int now = thought;
        BilliardGame copy = new BilliardGame(game);
        mind.execute(() -> {
            BilliardBot.Shot s = new BilliardBot(level, new Random(), level < 2 ? 500 : 1400).choose(copy);
            post(() -> { if (now == thought) show(s); });
        });
    }

    private void show(BilliardBot.Shot s) {
        if (game.inHand) {
            game.table.x[0] = s.x;
            game.table.y[0] = s.y;
        }
        target = aim + Math.IEEEremainder(s.angle - aim, 2 * Math.PI);
        force = s.force;
        spin = s.spin;
        enter(SHOW);
    }

    /** At the next ball one may hit, starting with the closest. */
    private void point(int skip) {
        BilliardTable t = game.table;
        double least = 1e9, from = aim;
        for (int b = 1; b < BilliardTable.BALLS; b++) {
            if (!game.legal(b)) continue;
            double angle = Math.atan2(t.y[b] - t.y[0], t.x[b] - t.x[0]), turn = (angle - from) % (2 * Math.PI);
            if (turn < .01) turn += 2 * Math.PI;
            double far = skip > 0 ? turn : Math.hypot(t.y[b] - t.y[0], t.x[b] - t.x[0]);
            if (far >= least) continue;
            least = far;
            aim = angle;
        }
    }

    private void settled() {
        int side = game.turn, before = game.group[side];
        boolean opening = game.breaking;
        game.settle();
        if (game.winner >= 0) {
            finish(side);
            return;
        }
        String[] why = {"", "La blanche est tombée.", "Aucune bille touchée.", "Mauvaise bille touchée en premier."};
        boolean same = side == game.turn;
        if (game.foul != BilliardGame.CLEAN) word = why[game.foul] + " " + (you(game.turn) ? "Posez la blanche où vous voulez." : name(game.turn) + " place la blanche.");
        else if (before != game.group[side]) word = name(side) + (you(side) ? " prenez les " : " prend les ") + kind(side) + ".";
        else if (same) word = name(side) + (you(side) ? " continuez." : " continue.");
        else word = opening ? "Table ouverte : la première bille rentrée donne le groupe." : "";
        if (opening) force = 5;
        next();
    }

    private String kind(int side) { return game.group[side] == BilliardGame.SOLIDS ? "pleines" : "rayées"; }

    private void finish(int side) {
        int w = game.winner;
        enter(AIM);
        String how = w == side ? "La noire est rentrée au bon moment." : "La noire est tombée trop tôt, ou avec une faute.";
        if (level >= 0) {
            Sounds.play(w == 0 ? "win" : "lose");
            over(w == 0 ? "Vous gagnez" : "La télé gagne", how);
            return;
        }
        over(party.names[w] + " gagne", how + host.scores().record("billard", party, w == 0 ? 1 : 0, w == 1 ? 1 : 0));
    }

    // ---------------------------------------------------------------- keys

    @Override
    void press(int key, boolean repeat) {
        held = repeat ? held + 1 : 0;
        if (state == PLACE) place(key, repeat);
        else if (state == AIM) aim(key, repeat);
    }

    private void place(int key, boolean repeat) {
        BilliardTable t = game.table;
        if (key == KeyEvent.KEYCODE_DPAD_CENTER) {
            if (repeat) return;
            point(0);
            enter(AIM);
            return;
        }
        double step = 1 + Math.min(5, held * .5);
        int dx = key == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : key == KeyEvent.KEYCODE_DPAD_RIGHT ? 1 : 0, dy = key == KeyEvent.KEYCODE_DPAD_UP ? -1 : key == KeyEvent.KEYCODE_DPAD_DOWN ? 1 : 0;
        if (dx == 0 && dy == 0) return;
        for (double far = step; far < 40; far += .5) { // jumps over the balls in its way
            double x = t.x[0] + dx * far, y = t.y[0] + dy * far;
            if (!t.free(0, x, y)) continue;
            t.x[0] = x;
            t.y[0] = y;
            return;
        }
    }

    private void aim(int key, boolean repeat) {
        double turn = Math.toRadians(held < 4 ? .25 : Math.min(4, .25 + (held - 3) * .22));
        if (key == KeyEvent.KEYCODE_DPAD_LEFT) aim -= turn;
        else if (key == KeyEvent.KEYCODE_DPAD_RIGHT) aim += turn;
        else if (key == KeyEvent.KEYCODE_DPAD_UP) force = Math.min(10, force + 1);
        else if (key == KeyEvent.KEYCODE_DPAD_DOWN) force = Math.max(1, force - 1);
        else if (repeat) return;
        else if (key == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) point(1);
        else if (key == KeyEvent.KEYCODE_MEDIA_FAST_FORWARD) effect = (effect + 1) % SPINS.length;
        else if (key == KeyEvent.KEYCODE_DPAD_CENTER) strike(SPIN[effect]);
    }

    private void strike(double with) {
        spin = with;
        enter(STRIKE);
    }

    /** Back while aiming a ball in hand: one may still move it. */
    @Override
    boolean letGo() {
        if (state != AIM || !game.inHand) return false;
        enter(PLACE);
        return true;
    }

    @Override
    String[] help() {
        if (state == PLACE) return new String[] {"Flèches : placer la blanche", "OK la pose"};
        return new String[] {"Gauche, droite : viser", "Haut, bas : force", "⏯ bille suivante", "Avance rapide : effet"};
    }

    // ---------------------------------------------------------------- time

    @Override
    boolean animated() { return state > AIM || art.busy(); }

    private void live(float dt) {
        clock += dt;
        if (state == STRIKE && clock > 200) {
            game.shoot(aim, force, spin);
            Sounds.play("cue", .35f + force * .065f, 1);
            counted = 0;
            late = 0;
            word = "";
            enter(ROLL);
        } else if (state == ROLL) {
            roll(Math.min(.05, dt / 1000.0));
        } else if (state == SHOW) {
            aim += (target - aim) * (1 - Math.exp(-dt / 220));
            if (clock < 1500) return;
            aim = target;
            strike(spin);
        }
    }

    private void roll(double seconds) {
        BilliardTable t = game.table;
        art.roll(t, seconds);
        for (late += seconds; late > 0; ) {
            double step = t.step();
            if (step == 0) break;
            late -= step;
        }
        listen(t);
        for (; counted < t.potted.size(); counted++) {
            art.dropped(t.potted.get(counted));
            Sounds.play("pocket");
        }
        if (!t.moving() && !art.busy()) settled();
    }

    /** The harder the hit, the louder and the brighter. */
    private void listen(BilliardTable t) {
        if (t.knock > 2) Sounds.play("ball", loud(t.knock, 330), .88f + .2f * loud(t.knock, 500));
        if (t.wall > 8) Sounds.play("cushion", .8f * loud(t.wall, 380), 1);
        t.knock = t.wall = 0;
    }

    private static float loud(double speed, double most) { return (float) Math.min(1, Math.max(.06, Math.pow(speed / most, .8))); }

    // ---------------------------------------------------------------- phones

    private boolean mine(int player) { return player == game.turn && !bot(player); }

    /** The whole table, for the phone to draw it: the ball, then where it is, in millimetres. */
    @Override
    JSONObject playing(int player) throws JSONException {
        boolean can = mine(player) && (state == PLACE || state == AIM);
        JSONArray balls = new JSONArray();
        BilliardTable t = game.table;
        for (int b = 0; b < BilliardTable.BALLS; b++) if (t.in[b]) balls.put(new JSONArray().put(b).put(Math.round(t.x[b] * 10)).put(Math.round(t.y[b] * 10)));
        int group = game.group[player];
        String line = !word.isEmpty() ? word : group == BilliardGame.OPEN ? "Pleines ou rayées : la première rentrée décide." : game.onBlack(player) ? "Il ne reste que la noire." : "Vous avez les " + kind(player) + ".";
        String title = !can ? mine(player) ? "Ça roule" : level >= 0 ? "La télé joue" : "À " + party.names[1 - player] : state == PLACE ? "Posez la blanche" : "À vous de viser";
        return new JSONObject().put("v", "pool").put("id", thought).put("title", title).put("line", line).put("stage", !can ? "watch" : state == PLACE ? "place" : "aim")
                .put("aim", aim).put("force", force).put("spin", effect).put("hand", game.inHand).put("help", help).put("balls", balls);
    }

    @Override
    int phoneEvery() { return 100; } // the phone slides the balls between two messages

    @Override
    void tapped(int player, JSONObject m) {
        if (!mine(player) || m.optInt("id") != thought) return;
        String t = m.optString("t");
        double a = m.optDouble("a", aim), x = m.optDouble("x", -1), y = m.optDouble("y", -1);
        if (state == PLACE) {
            if (t.equals("place") && game.table.free(0, x, y)) {
                game.table.x[0] = x;
                game.table.y[0] = y;
            } else if (t.equals("put")) {
                point(0);
                enter(AIM);
            }
        } else if (state == AIM) {
            if ((t.equals("aim") || t.equals("shoot")) && !Double.isInfinite(a)) aim = a;
            if (t.equals("force")) force = Math.max(1, Math.min(10, m.optInt("n", force)));
            else if (t.equals("spin")) effect = Math.max(0, Math.min(2, m.optInt("n", effect)));
            else if (t.equals("next")) point(1);
            else if (t.equals("lift") && game.inHand) enter(PLACE);
            else if (t.equals("shoot")) strike(SPIN[effect]);
        }
    }

    // ---------------------------------------------------------------- drawing

    @Override
    void board(Canvas c, long now, float dt) {
        if (choices == null) live(dt);
        look.say(c, word, BilliardPainter.X - 48, 146, 36, Look.CREAM, Paint.Align.LEFT);
        art.table(c);
        boolean aiming = state == AIM && choices == null;
        if (aiming) art.aim(c, game, aim, help);
        art.balls(c, game.table, dt);
        if (state == PLACE) art.ring(c, BilliardPainter.x(game.table.x[0]), BilliardPainter.y(game.table.y[0]), Look.PLAYERS[1]);
        float back = 14 + force * 9;
        if (aiming || state == SHOW) art.cue(c, game.table, aim, back);
        else if (state == STRIKE) art.cue(c, game.table, aim, clock < 110 ? back + 20 * clock / 110 : (back + 20) * Math.max(0, 1 - (clock - 110) / 90));
        force(c);
    }

    private void force(Canvas c) {
        float x = BilliardPainter.X - 48, y = 956;
        look.title(c, "Force", x, y + 38, 44, Look.CREAM, Paint.Align.LEFT);
        for (int i = 0; i < 10; i++) {
            float h = 14 + i * 4.4f;
            look.block(c, x + 140 + i * 54, y + 40 - h, 44, h, 7, i >= force ? Look.SLAB : Look.mix(Look.PLAYERS[1], Look.PLAYERS[0], i / 9f));
        }
        float bx = x + 800;
        look.dot(c, bx, y + 16, 34, Look.CREAM); // where the cue hits the white
        look.dot(c, bx, y + 16 - (state == AIM || state == PLACE ? (float) SPIN[effect] : (float) spin) * 17, 8, Look.PLAYERS[0]);
        look.title(c, state == AIM || state == PLACE ? SPINS[effect] : spin > .5 ? SPINS[1] : spin < -.5 ? SPINS[2] : SPINS[0], bx + 54, y + 34, 44, Look.CREAM, Paint.Align.LEFT);
    }

    @Override
    void panel(Canvas c, float y) {
        side(c, 0, 336);
        side(c, 1, 566);
        if (level >= 0) look.say(c, "Niveau " + ChessBot.LEVELS[level].toLowerCase(java.util.Locale.FRENCH), PANEL + 30, 822, 30, Look.CREAM, Paint.Align.LEFT);
    }

    private void side(Canvas c, int side, float y) {
        boolean on = game.turn == side && game.winner < 0;
        if (on) look.rect(c, PANEL, y - 6, PANEL_W, 212, Look.mix(Look.SLAB, Look.PLAYERS[side == 0 ? 0 : 4], .75f));
        look.titleFit(c, name(side), PANEL + 30, y + 50, 50, PANEL_W - 60, Look.CREAM, Paint.Align.LEFT);
        int group = game.group[side];
        if (group == BilliardGame.OPEN) {
            look.say(c, "Pleines ou rayées", PANEL + 30, y + 100, 30, Look.CREAM, Paint.Align.LEFT);
            return;
        }
        boolean black = game.onBlack(side);
        look.say(c, black ? "La noire, enfin" : group == BilliardGame.SOLIDS ? "Les pleines" : "Les rayées", PANEL + 30, y + 96, 30, Look.CREAM, Paint.Align.LEFT);
        for (int i = 0; i < 7; i++) {
            int b = i + (group == BilliardGame.SOLIDS ? 1 : 9);
            art.still(c, b, PANEL + 52 + i * 48, y + 150, 22, game.table.in[b] ? 1 : .16f);
        }
        if (black) art.still(c, BilliardTable.EIGHT, PANEL + 52 + 6 * 48, y + 62, 26, 1);
    }

    @Override
    void release() {
        super.release();
        thought++;
        mind.shutdownNow();
    }
}
