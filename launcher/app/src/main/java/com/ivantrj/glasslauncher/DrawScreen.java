package com.ivantrj.glasslauncher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Dessin: the strokes of one phone appear on the TV, the other phones send their guesses. */
final class DrawScreen extends GameScreen {

    private static final int W = 800, H = 600, MAX_POINTS = 600; // the phone's sheet
    private static final float X = 96, Y = 130, SCALE = 1.42f;
    private static final int PAPER = 0xFFFFF4E0;
    /** Same order as INKS in pads.js; the last one rubs out. */
    private static final int[] INKS = {0xFF0A211B, 0xFFEF4A26, 0xFFF08A2C, 0xFFFFC765, 0xFF3AA893, 0xFF2E86D1, 0xFF7A5FE0, PAPER};

    private final Party party;
    private final int each;    // drawings for each player
    private final float time;  // ms for one drawing
    private final Runnable settings;
    private final List<String> words = new ArrayList<>();
    private final Bitmap sheet = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
    private final Canvas ink = new Canvas(sheet);
    private final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final String[] said; // the last guess of each player
    private DrawGame game;
    private Choices wordAsk, choices, pause; // the words are for the drawer's phone only
    private float left, lastX = -1, lastY;

    DrawScreen(Context context, Look look, Host host, Party party, int each, float time, Runnable settings) {
        super(context, look, host);
        this.party = party;
        this.each = each;
        this.time = time;
        this.settings = settings;
        said = new String[party.size()];
        play(party.room);
        pen.setStrokeCap(Paint.Cap.ROUND);
        try (BufferedReader r = new BufferedReader(new InputStreamReader(context.getAssets().open("mots.txt"), StandardCharsets.UTF_8))) {
            for (String line; (line = r.readLine()) != null; ) if (!line.trim().isEmpty() && !line.startsWith("#")) words.add(line.trim());
        } catch (IOException e) {
            words.add("maison");
        }
        begin();
    }

    private void begin() {
        game = new DrawGame(party.size(), each, words, new Random());
        game.team = party.team;
        startTurn();
    }

    private void startTurn() {
        choices = null;
        setHour(1 + 4 * game.turn / game.turns);
        sheet.eraseColor(PAPER);
        lastX = -1;
        java.util.Arrays.fill(said, "");
        if (game.over()) {
            finish();
            return;
        }
        String[] w = game.proposed();
        wordAsk = new Choices("Que dessinez-vous ?", "Gardez le secret.", w, () -> start(w[0]), () -> start(w[1]), () -> start(w[2])).by(game.drawer());
        invalidate();
    }

    private void start(String word) {
        wordAsk = null;
        game.word = word;
        left = time;
    }

    private void finish() {
        List<String> names = new ArrayList<>();
        for (int p : game.winners()) names.add(party.names[p]);
        int best = game.winners().get(0);
        if (party.team != null) {
            names.clear();
            for (int p : game.winners()) if (!names.contains(party.side(p))) names.add(party.side(p));
        }
        String stand = host.scores().record("dessin", party, game.scores);
        String title = party.team == null ? String.join(" et ", names) + (names.size() > 1 ? " gagnent" : " gagne") : names.size() == 1 ? party.wins(best) : "Égalité : " + String.join(", ", names);
        choices = ended(title, "Avec " + game.scores[best] + (game.scores[best] > 1 ? " points." : " point.") + stand, this::begin, settings).by(best);
    }

    private void reveal() {
        Sounds.play(game.allFound() ? "match" : "miss");
        int found = 0;
        for (boolean f : game.found) if (f) found++;
        String line = found == 0 ? "Personne n'a trouvé." : game.allFound() ? "Tout le monde a trouvé." : found == 1 ? "Une personne a trouvé." : found + " personnes ont trouvé.";
        if (party.team != null) for (int p = 0; p < game.found.length; p++) if (game.found[p]) line = party.names[p] + " a trouvé : un point pour " + party.side(p) + ".";
        String word = game.word;
        game.word = null;
        choices = new Choices("C'était : " + word, line, new String[] {"Continuer"}, () -> { game.next(); startTurn(); }).by((game.turn + 1) % party.size());
    }

    // ---------------------------------------------------------------- drawing

    @Override
    boolean moving() { return pause == null && choices == null && game.word != null; }

    @Override
    void paint(Canvas c, long now, float dt) {
        if (moving()) {
            left -= dt;
            if (left <= 0 || game.allFound()) reveal();
        }
        String who = game.over() ? "" : party.names[game.drawer()];
        String title = wordAsk != null ? who + " choisit un mot" : game.word != null ? who + " dessine : " + dashes(game.word) : game.over() ? "" : who + " a dessiné";
        look.titleFit(c, title, X, 88, 58, 1100, Look.CREAM, Paint.Align.LEFT);
        look.shadow(c, X, Y + H * SCALE, W * SCALE, 40);
        look.block(c, X, Y, W * SCALE, H * SCALE, 22, PAPER);
        look.sheet(c, sheet, X, Y, W * SCALE, H * SCALE);
        if (game.word != null) {
            look.rect(c, X, Y + H * SCALE - 12, W * SCALE, 12, Look.alpha(Look.INK, .15f));
            look.rect(c, X, Y + H * SCALE - 12, W * SCALE * Math.max(0, left / time), 12, left < 15_000 ? Look.PLAYERS[0] : Look.PLAYERS[2]);
        }
        for (int p = 0; p < party.size(); p++) player(c, p);
        if (pause != null) pause.draw(look, c);
        else if (choices != null) choices.drawInside(look, c, X + 200, game.over() ? 560 : 800, 740);
    }

    private static String dashes(String word) { return word.replaceAll("[\\p{L}\\p{N}]", "_ ").trim(); }

    private void player(Canvas c, int p) {
        boolean draws = !game.over() && p == game.drawer(), ok = game.found[p];
        float x = 1300, y = 140 + p * 142;
        int face = draws || ok ? Look.PLAYERS[p] : Look.SLAB, color = Look.readableOn(face);
        look.block(c, x, y, 500, 118, 16, face);
        look.rect(c, x, y, 14, 118, Look.PLAYERS[p]);
        look.piece(c, party.pawn(p), x + 74, y + 114, 124);
        look.titleFit(c, party.names[p], x + 144, y + 52, 42, 250, color, Paint.Align.LEFT);
        look.titleFit(c, draws ? "dessine" : ok ? "a trouvé" : said[p].isEmpty() ? party.partners(p) : said[p], x + 144, y + 96, 30, 250, Look.alpha(color, .85f), Paint.Align.LEFT);
        look.title(c, String.valueOf(game.scores[p]), x + 476, y + 78, 60, color, Paint.Align.RIGHT);
    }

    // ---------------------------------------------------------------- phones

    @Override
    void onPhone(int player, JSONObject m) {
        if (pause != null) return;
        String type = m.optString("t");
        boolean draws = game.word != null && player == game.drawer();
        if (draws && type.equals("ink")) {
            stroke(m);
        } else if (draws && type.equals("wipe")) {
            sheet.eraseColor(PAPER);
        } else if (game.word != null && type.equals("word") && !game.found[player]) {
            String text = m.optString("s").trim();
            DrawGame.Guess g = game.guess(player, text);
            // A near miss shown on the TV would give the word away
            said[player] = g == DrawGame.Guess.RIGHT ? "" : g == DrawGame.Guess.CLOSE ? "tout près" : text.substring(0, Math.min(24, text.length()));
        } else {
            answer(wordAsk != null ? wordAsk : choices, player, m);
        }
    }

    private void stroke(JSONObject m) {
        JSONArray p = m.optJSONArray("p");
        int color = m.optInt("c", -1);
        if (p == null || p.length() > MAX_POINTS || color < 0 || color >= INKS.length) return;
        pen.setColor(INKS[color]);
        pen.setStrokeWidth(color == INKS.length - 1 ? 44 : 12);
        if (m.optBoolean("n")) lastX = -1;
        for (int i = 0; i + 1 < p.length(); i += 2) {
            float x = Math.max(0, Math.min(W, p.optInt(i))), y = Math.max(0, Math.min(H, p.optInt(i + 1)));
            ink.drawLine(lastX < 0 ? x : lastX, lastX < 0 ? y : lastY, x + .1f, y, pen);
            lastX = x;
            lastY = y;
        }
    }

    @Override
    JSONObject phoneView(int player) throws JSONException {
        Choices ask = wordAsk != null ? wordAsk : choices;
        JSONObject v;
        if (pause != null) v = waiting("Pause", "La partie reprend depuis la télé.");
        else if (ask != null) v = ask.player == player ? ask.forPhone() : waiting(wordAsk != null ? party.names[game.drawer()] + " choisit un mot" : "Regardez la télé", "");
        else if (player == game.drawer()) v = new JSONObject().put("v", "draw").put("id", game.turn).put("title", game.word).put("line", "Sans lettres ni chiffres.");
        else if (game.found[player]) v = waiting("Trouvé !", "C'était bien « " + game.word + " ».");
        else v = new JSONObject().put("v", "guess").put("id", game.turn).put("title", "Que dessine " + party.names[game.drawer()] + " ?")
                    .put("line", said[player].isEmpty() ? party.team == null ? "Autant d'essais que vous voulez." : "Vous jouez " + party.partners(player) + ". Le premier qui trouve marque." : said[player].equals("tout près") ? "Tout près : vérifiez l'orthographe." : "« " + said[player] + " », non.");
        return v.put("score", game.scores[player]);
    }

    // ---------------------------------------------------------------- keys

    @Override
    void onKey(int key, boolean repeat) {
        if (repeat) return;
        if (pause != null) pause.onKey(key);
        else if (choices != null) choices.onKey(key);
        else if (wordAsk != null && !party.room.seats.get(game.drawer()).here() && key == android.view.KeyEvent.KEYCODE_DPAD_CENTER) {
            game.next(); // the drawer has left: on to the next one
            startTurn();
        }
    }

    @Override
    void pause() { if (pause == null && choices == null) onBack(); }

    @Override
    void onBack() {
        if (pause != null) pause = null;
        else pause = paused("Le temps est arrêté.", new String[] {"Reprendre", "Quitter"}, () -> pause = null, host::openMenu);
    }

    @Override
    void release() { ink.setBitmap(null); }
}
