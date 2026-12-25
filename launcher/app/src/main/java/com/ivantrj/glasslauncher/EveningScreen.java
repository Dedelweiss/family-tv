package com.ivantrj.glasslauncher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.KeyEvent;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.List;
import java.util.function.IntConsumer;

/** The board of the evening: its games in a row, everyone's points, then the podium. */
final class EveningScreen extends GameScreen {

    private static final float X = 96, TILES = 300, TILE_H = 270, FLOOR = 1000;

    private final Evening evening;
    private final Party party;
    private final IntConsumer tune; // opens the settings of a game
    private final IntConsumer play; // the game, as its place in Evening.GAMES
    private final int[] before;     // the points without the game that has just ended
    private final float[] height;
    private final int most;
    private Podium podium;
    private int at = -1;            // a game to change, or -1 for the large button
    private float age;
    private Choices ask, choices;

    EveningScreen(Context context, Look look, Host host, IntConsumer play, IntConsumer tune) {
        super(context, look, host);
        evening = host.evening();
        party = evening.party;
        this.play = play;
        this.tune = tune;
        before = evening.total.clone();
        boolean fresh = evening.settle();
        int top = 5;
        for (int t : evening.total) top = Math.max(top, t);
        most = top;
        height = new float[party.size()];
        for (int i = 0; i < height.length; i++) height[i] = before[i];
        if (evening.over() && evening.at() > 0) {
            podium = new Podium(look, party, evening.total);
            Sounds.play("win");
            Glow.show(Glow.GOLD);
        } else if (fresh) Sounds.play("match");
        setHour(Math.min(5, 2 + evening.at()));
        play(party.room);
        ask();
    }

    private void ask() {
        if (podium != null) ask = new Choices("La soirée est finie", "", new String[] {"Encore une soirée", "Quitter"}, this::again, this::stop).by(podium.first());
        else if (evening.over()) ask = new Choices("Plus de jeux", "", new String[] {"Quitter"}, this::stop).by(0);
        else ask = new Choices(name(evening.at()), evening.at() == 0 ? "Le premier jeu de la soirée." : "Le jeu suivant.", new String[] {"Commencer"}, this::start).by(0);
    }

    private void start() { play.accept(evening.games.get(evening.at())); }

    private void again() { host.begin(new Evening(party, evening.games.size(), evening.lastDoubles, new java.util.Random())); }

    private void stop() { host.begin(null); }

    private String name(int i) { return Evening.GAMES[evening.games.get(i)]; }

    // ---------------------------------------------------------------- drawing

    @Override
    boolean moving() {
        if (podium != null) return podium.moving();
        for (int i = 0; i < height.length; i++) if (height[i] != evening.total[i]) return true;
        return false;
    }

    @Override
    void paint(Canvas c, long now, float dt) {
        age += dt;
        if (age > 500) for (int i = 0; i < height.length; i++) height[i] = ease(height[i], evening.total[i], dt, 260);
        if (podium != null) {
            look.solidTitle(c, "La soirée", X, 210, 150, Look.INK, Look.PLAYERS[0]);
            podium.draw(c, X, FLOOR, dt);
            podium.table(c, 0, 1090, 130, 730);
            button(c, "Encore une soirée", 1090, 780, 730, at == -1);
            button(c, "Quitter", 1090, 900, 730, at != -1);
        } else {
            look.solidTitle(c, "La soirée", X, 190, 150, Look.INK, Look.PLAYERS[0]);
            tiles(c);
            people(c);
            if (!evening.over()) button(c, "Jouer : " + name(evening.at()), 1090, 880, 730, at == -1);
            String line = at >= 0 ? "OK : ses réglages, ou un autre jeu" : evening.lastDoubles && evening.at() == evening.games.size() - 1 ? "Le dernier jeu compte double" : "Premier 5 points, deuxième 3, troisième 2, quatrième 1";
            look.say(c, line, 1090, 1046, 30, Look.CREAM, Paint.Align.LEFT);
        }
        if (choices != null) choices.draw(look, c);
    }

    private void button(Canvas c, String text, float x, float y, float w, boolean on) {
        look.block(c, x, on ? y - 8 : y, w, 100, 20, on ? Look.PLAYERS[0] : Look.SLAB);
        look.titleFit(c, text, x + 34, (on ? y - 8 : y) + 68, 52, w - 68, Look.CREAM, Paint.Align.LEFT);
    }

    private void tiles(Canvas c) {
        int n = evening.games.size();
        float step = 1748f / Math.max(1, n), w = step - 26;
        for (int i = 0; i < n; i++) {
            boolean done = i < evening.at(), now = i == evening.at(), on = i == at;
            float x = X + i * step, y = TILES - (on ? 16 : 0);
            int face = on ? Look.CREAM : now ? Look.PLAYERS[1] : Look.SLAB, ink = Look.readableOn(face);
            look.shadow(c, x, TILES + TILE_H, w, 40);
            look.block(c, x, y, w, TILE_H, 24, face);
            look.piece(c, Evening.ART[evening.games.get(i)], x + w - 104, y + 234, 158);
            look.titleFit(c, name(i), x + 28, y + 68, 48, w - 56, ink, Paint.Align.LEFT);
            String line = done ? winners(evening.gained.get(i)) : now ? "maintenant" : evening.doubled(i) ? "compte double" : "ensuite";
            look.say(c, look.cut(line, 30, w - 206), x + 28, y + 244, 30, ink, Paint.Align.LEFT);
        }
    }

    private String winners(int[] points) {
        StringBuilder out = new StringBuilder();
        int top = 0;
        for (int p : points) top = Math.max(top, p);
        for (int i = 0; i < points.length; i++) if (points[i] == top) out.append(out.length() == 0 ? "" : " et ").append(party.names[i]);
        return out + (out.indexOf(" et ") < 0 ? " gagne" : " à égalité");
    }

    /** Each one stands on their points. */
    private void people(Canvas c) {
        int n = party.size();
        float step = 960f / n, w = Math.min(220, step - 18);
        for (int i = 0; i < n; i++) {
            float x = X + i * step, h = 74 + 128 * height[i] / most;
            look.shadow(c, x, FLOOR, w, 40);
            look.block(c, x, FLOOR - h, w, h, 18, Look.player(i));
            look.piece(c, party.pawn(i), x + w / 2, FLOOR - h + 4, Math.min(170, w));
            int ink = Look.readableOn(Look.player(i));
            look.titleFit(c, party.names[i], x + 16, FLOOR - 24, 36, w - 90, ink, Paint.Align.LEFT);
            look.title(c, String.valueOf(Math.round(height[i])), x + w - 14, FLOOR - 22, 50, ink, Paint.Align.RIGHT);
            int plus = evening.total[i] - before[i];
            if (plus > 0 && height[i] < evening.total[i] - .01f) look.title(c, "+ " + plus, x + w / 2, FLOOR - h - Math.min(170, w) - 6, 54, Look.CREAM, Paint.Align.CENTER);
        }
    }

    // ---------------------------------------------------------------- phones and keys

    @Override
    JSONObject phoneView(int player) throws JSONException {
        if (ask.player == player && choices == null) return ask.forPhone().put("score", evening.total[player]);
        int n = Podium.places(evening.total)[player], points = evening.total[player];
        String title = evening.at() == 0 ? "La soirée va commencer" : podium != null && n == 1 ? "Vous gagnez la soirée" : n == 1 ? "Vous êtes en tête" : (podium != null ? "Vous finissez " : "Vous êtes ") + n + "e";
        return waiting(title, points + (points > 1 ? " points" : " point")).put("score", points);
    }

    @Override
    void onPhone(int player, JSONObject m) { if (choices == null) answer(ask, player, m); }

    @Override
    void onKey(int key, boolean repeat) {
        if (repeat) return;
        if (choices != null) {
            choices.onKey(key);
            return;
        }
        Sounds.play(key == KeyEvent.KEYCODE_DPAD_CENTER ? "ok" : "tick");
        if (podium != null) {
            if (key == KeyEvent.KEYCODE_DPAD_DOWN) at = 0;
            else if (key == KeyEvent.KEYCODE_DPAD_UP) at = -1;
            else if (key == KeyEvent.KEYCODE_DPAD_CENTER) ask.pick(at == -1 ? 0 : 1);
        } else if (key == KeyEvent.KEYCODE_DPAD_CENTER) {
            if (at < 0) ask.pick(0);
            else {
                offer(at);
            }
        } else if (key == KeyEvent.KEYCODE_DPAD_DOWN) at = -1;
        else if (key == KeyEvent.KEYCODE_DPAD_UP && at < 0 && !evening.over()) at = evening.at();
        else if (key == KeyEvent.KEYCODE_DPAD_LEFT && at > evening.at()) at--;
        else if (key == KeyEvent.KEYCODE_DPAD_RIGHT && at >= 0 && at < evening.games.size() - 1) at++;
    }

    /** Its settings, or one of the games that are not in the evening. */
    private void offer(int i) {
        List<Integer> spare = evening.spare();
        String[] labels = new String[spare.size() + 2];
        Runnable[] actions = new Runnable[labels.length];
        labels[0] = "Ses réglages";
        actions[0] = () -> tune.accept(evening.games.get(i));
        for (int k = 0; k < spare.size(); k++) {
            int other = spare.get(k);
            labels[k + 1] = "Mettre " + Evening.GAMES[other] + " à la place";
            actions[k + 1] = () -> {
                evening.change(i, other);
                choices = null;
                ask();
            };
        }
        labels[labels.length - 1] = "Retour";
        actions[labels.length - 1] = () -> choices = null;
        choices = new Choices(name(i), spare.isEmpty() ? "Tous les jeux possibles à " + party.size() + " sont déjà là." : "Les jeux possibles à " + party.size() + ".", labels, actions);
    }

    @Override
    void onBack() {
        if (choices != null) choices = null;
        else if (podium != null || evening.over()) stop();
        else choices = new Choices("Arrêter la soirée ?", "Les résultats des jeux terminés restent dans les classements.", new String[] {"Continuer", "Sauter ce jeu", "Arrêter"}, () -> choices = null, () -> {
                evening.skip();
                host.openMenu();
            }, this::stop);
    }
}
