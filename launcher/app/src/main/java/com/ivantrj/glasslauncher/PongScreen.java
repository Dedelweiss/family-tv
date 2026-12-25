package com.ivantrj.glasslauncher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.Random;

/** A match of Pong: rounds until someone has won enough of them. The paddles follow the phones. */
final class PongScreen extends GameScreen {

    private static final float BETWEEN = 3200;

    private final Party party;
    private final PongGame.Rules rules;
    private final int toWin;
    private final Runnable settings;
    private final PongPainter painter;
    private final int[] wins;
    private PongGame game;
    private Choices choices, pause;
    private float between; // ms before the next round
    private int hits;      // in the rounds already played

    PongScreen(Context context, Look look, Host host, Party party, PongGame.Rules rules, int toWin, Runnable settings) {
        super(context, look, host);
        this.party = party;
        this.rules = rules;
        this.toWin = toWin;
        this.settings = settings;
        painter = new PongPainter(look, party);
        wins = new int[party.size()];
        play(party.room);
        begin();
    }

    private void begin() {
        choices = null;
        hits = 0;
        java.util.Arrays.fill(wins, 0);
        setHour(2);
        round();
    }

    private void round() {
        between = 0;
        game = new PongGame(party.size(), rules, new Random(), painter);
        game.team = party.team;
        painter.play(game);
    }

    @Override
    boolean moving() { return pause == null && choices == null; }

    @Override
    void paint(Canvas c, long now, float dt) {
        if (moving()) step(dt);
        painter.draw(c, toWin > 1 ? wins : null, toWin);
        if (choices == null) words(c);
        if (pause != null) pause.draw(look, c);
        else if (choices != null) choices.draw(look, c);
    }

    private void step(float dt) {
        painter.step(dt);
        if (between > 0) {
            between -= dt;
            if (between <= 0) round();
            return;
        }
        game.step(dt);
        setHour(2 + Math.round(3 * done()));
        if (game.over()) roundOver();
    }

    /** From 0 to 1: the day goes down with the match. */
    private float done() {
        if (toWin > 1) {
            int best = 0;
            for (int w : wins) best = Math.max(best, w);
            return best / (float) toWin;
        }
        int left = 0, all = party.size() * rules.lives;
        for (int l : game.lives) left += l;
        return Math.max(0, all - left) / (float) all;
    }

    private void roundOver() {
        int w = game.winner();
        hits += game.hits;
        for (int p : party.mates(w)) wins[p]++;
        if (wins[w] < toWin) {
            between = BETWEEN;
            return;
        }
        int[] rank = new int[wins.length]; // rounds first, then who lasted longest in this one
        for (int i = 0; i < rank.length; i++) rank[i] = 10 * wins[i] + (party.team == null ? game.places[i] : 0);
        choices = ended(party.wins(w), hits + (hits > 1 ? " échanges." : " échange.") + host.scores().record("pong", party, rank), this::begin, settings).by(w);
    }

    private void words(Canvas c) {
        String title = "", line = "";
        if (between > 0) {
            int w = game.winner();
            title = "Manche pour " + party.side(w);
            line = wins[w] == toWin - 1 ? "Encore une et c'est gagné." : "";
        } else if (game.wait > 0 && game.lost >= 0) {
            title = party.names[game.lost] + (game.alive(game.lost) ? " la manque" : " sort du jeu");
            line = game.lives[game.lost] == 1 ? "Dernière vie" : "";
        } else if (game.wait > 0 && party.team != null) {
            title = party.side(0);
            line = "contre " + party.side(1);
        }
        look.titleFit(c, title, Look.W / 2f, 400, 100, 1300, Look.CREAM, Paint.Align.CENTER);
        look.say(c, line, Look.W / 2f, 470, 40, Look.CREAM, Paint.Align.CENTER);
    }

    // ---------------------------------------------------------------- phones and keys

    @Override
    void onPhone(int player, JSONObject m) {
        double v = m.optDouble("v", -1);
        if (player < party.size() && m.optString("t").equals("axis") && v >= 0 && v <= 1) game.wanted[player] = (float) v;
        else if (pause == null) answer(choices, player, m);
    }

    @Override
    JSONObject phoneView(int player) throws JSONException {
        if (pause != null) return waiting("Pause", "La partie reprend depuis la télé.");
        if (choices != null) return choices.player == player ? choices.forPhone() : waiting(party.wins(choices.player), "La revanche se lance sur son téléphone.");
        if (!game.alive(player) && between <= 0) {
            return waiting("Hors jeu", toWin > 1 ? "Vous revenez à la prochaine manche." : "Votre côté est devenu un mur.");
        }
        String[] where = {"à gauche", "à droite", "en haut", "en bas"};
        return new JSONObject().put("v", "paddle").put("axis", PongGame.upright(player) ? "y" : "x").put("title", "Vous êtes " + where[player])
                .put("line", party.team == null ? "Glissez le doigt, les yeux sur la télé." : "Vous jouez " + party.partners(player) + ".").put("score", game.lives[player]);
    }

    @Override
    void onKey(int key, boolean repeat) {
        if (repeat) return;
        if (pause != null) pause.onKey(key);
        else if (choices != null) choices.onKey(key);
    }

    @Override
    void pause() { if (choices == null && pause == null) onBack(); }

    @Override
    void onBack() {
        if (choices != null) host.openMenu();
        else if (pause != null) pause = null;
        else pause = paused("La balle vous attend.", new String[] {"Reprendre", "Changer les réglages", "Quitter"},
                    () -> pause = null, settings, host::openMenu);
    }
}
