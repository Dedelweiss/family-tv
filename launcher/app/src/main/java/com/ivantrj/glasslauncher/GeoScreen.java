package com.ivantrj.glasslauncher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.util.Log;
import android.view.KeyEvent;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Où est-ce ?: a photo fills the TV, each phone puts its pawn on a map, then the TV shows how far everyone is. */
final class GeoScreen extends GameScreen {

    private enum Stage { WAITING, PHOTO, ANSWER, END }

    private static final float REST = 20_000; // the next photo comes by itself

    private final Party party;
    private final GeoGame.Ground ground;
    private final int rounds; // 0 for a duel
    private final GeoClock clock;
    private final Runnable settings;
    private final GeoSource photos;
    private final GeoStreet street; // null with photos on the TV
    private GeoLanes lanes;
    private final ExecutorService painter = Executors.newSingleThreadExecutor();
    private final Paint veil = new Paint();
    private final boolean[] pass;
    private GeoGame game;
    private GeoMap map;       // painter only
    private GeoAnswer answer;
    private GeoPhotos.Ready shown;
    private Podium podium;
    private Stage stage = Stage.WAITING;
    private Choices next, choices, pause;
    private boolean trouble;
    private float left, appear; // before the next place comes by itself
    private String first = ""; // who made the others hurry
    private int asked; // counts the photos shown, also those passed: a late tap is not for the next one

    GeoScreen(Context context, Look look, Host host, Party party, GeoGame.Ground ground, List<GeoSpot> spots, int rounds, float time, Walks walks, Runnable settings) {
        super(context, look, host);
        this.party = party;
        this.ground = ground;
        this.rounds = rounds;
        clock = new GeoClock(time);
        this.settings = settings;
        pass = new boolean[party.size()];
        veil.setShader(new LinearGradient(0, 760, 0, 1080, 0x00061512, 0xD8061512, Shader.TileMode.CLAMP));
        boolean world = ground == GeoGame.Ground.WORLD;
        street = walks == null ? null : new GeoStreet(context, walks, spots, world, party.size(), this::onPhoto);
        if (street != null) street.watch(context, party.room.origin());
        photos = street != null ? street : new GeoPhotos(context, spots, world, this::onPhoto);
        painter.execute(() -> {
            try {
                map = new GeoMap(context);
            } catch (IOException | JSONException e) {
                Log.w("GlassGeo", e.getClass().getSimpleName()); // shipped with the app
            }
        });
        setHour(4);
        play(party.room);
        begin();
    }

    private void begin() {
        choices = null;
        podium = null;
        game = new GeoGame(party.size(), ground, rounds);
        if (rounds == 0) game.duel();
        game.team = party.team;
        photos.restart();
        ask();
    }

    /** The next photo, at once if it is already here. */
    private void ask() {
        stage = Stage.WAITING;
        next = null;
        answer = null;
        shown = photos.take();
        java.util.Arrays.fill(pass, false);
        if (shown != null) {
            asked++;
            stage = Stage.PHOTO;
            if (street != null) lanes = new GeoLanes(look, party, game, street);
            clock.restart();
            appear = 0;
            trouble = false;
            Sounds.play("turned");
        }
        invalidate();
    }

    private void onPhoto(boolean none) {
        if (none && street != null && stage == Stage.PHOTO) stage = Stage.WAITING; // Google has just closed the walks
        if (stage != Stage.WAITING) return;
        if (!none) {
            ask();
            return;
        }
        trouble = true;
        choices = new Choices(street != null ? "Pas de balade" : "Pas de photo", street != null ? street.trouble : "Les photos viennent d'internet. Vérifiez le Wi-Fi de la télé.", new String[] {"Réessayer", "Quitter"}, () -> {
            choices = null;
            trouble = false;
            photos.fetch();
        }, host::openMenu).by(0);
        invalidate();
    }

    private void passPhoto() {
        pause = null;
        if (stage != Stage.PHOTO) return;
        photos.refuse(shown.spot);
        game.clear();
        Sounds.play("miss");
        ask();
    }

    private void reveal() {
        stage = Stage.ANSWER;
        game.reveal(shown.spot);
        answer = new GeoAnswer(look, party, game, shown.spot);
        GeoMap.View view = answer.view;
        GeoAnswer mine = answer;
        painter.execute(() -> {
            Bitmap bmp = map == null ? null : map.draw(view);
            post(() -> {
                if (answer == mine) mine.begin(bmp);
                invalidate();
            });
        });
        left = REST;
        next = new Choices("", "", new String[] {game.finished() ? "Le classement" : following()}, this::go).by(game.closest());
    }

    private String following() { return street != null ? "Lieu suivant" : "Photo suivante"; }

    private void go() {
        if (stage != Stage.ANSWER || !answer.settled()) return;
        boolean done = game.finished();
        game.next();
        if (!done) {
            ask();
            return;
        }
        stage = Stage.END;
        next = null;
        shown = null;
        answer = null;
        podium = new Podium(look, party, game.scores);
        int best = podium.first();
        String stand = host.scores().record("lieux", party, game.scores);
        choices = ended(party.wins(best), (rounds > 0 ? "Avec " + BlocksPainter.points(game.scores[best]) + " points." : "Il reste " + BlocksPainter.points(game.life[best]) + " points de vie.") + stand, this::begin, settings).by(best);
    }

    // ---------------------------------------------------------------- drawing

    @Override
    boolean moving() {
        if (pause != null) return false;
        if (stage == Stage.PHOTO) return appear < 1 || clock.runs() || street != null;
        return stage == Stage.WAITING ? choices == null : stage == Stage.ANSWER || podium != null && podium.moving();
    }

    @Override
    void paint(Canvas c, long now, float dt) {
        if (pause == null) step(dt);
        if (street != null && street.watch() != null) street.watch().show(stage == Stage.PHOTO && pause == null);
        if (stage == Stage.WAITING) waiting(c, now);
        else if (stage == Stage.PHOTO) {
            if (street != null) walk(c, pause == null ? dt : 0);
            else photo(c);
            clock.draw(c, look);
        }
        else if (stage == Stage.ANSWER) {
            answer.draw(c, pause == null ? dt : 0);
            if (answer.settled()) look.say(c, "OK : " + (game.finished() ? "le classement" : following().toLowerCase(java.util.Locale.FRANCE)), 96, 1046, 34, Look.CREAM, Paint.Align.LEFT);
        } else {
            look.solidTitle(c, "Où est-ce ?", 96, 210, 150, Look.INK, Look.PLAYERS[0]);
            podium.draw(c, 96, 1000, dt);
            podium.table(c, 3, 1090, 640, 730);
        }
        if (pause != null) pause.draw(look, c);
        else if (stage == Stage.END) choices.drawInside(look, c, 1090, party.size() > 3 ? 340 : 560, 730);
        else if (choices != null) choices.draw(look, c);
    }

    private void step(float dt) {
        if (street != null && stage == Stage.WAITING) street.step(dt);
        if (stage == Stage.PHOTO) {
            appear = Math.min(1, appear + dt / 500);
            if (clock.step(dt) || game.allSure()) reveal();
        } else if (stage == Stage.ANSWER && answer.settled() && (rounds > 0 || game.answered()) && (left -= dt) <= 0) {
            go();
        }
    }

    private void waiting(Canvas c, long now) {
        look.solidTitle(c, "Où est-ce ?", 96, 250, 170, Look.INK, Look.PLAYERS[0]);
        if (choices != null) return;
        look.footing(c, 960, 800, 420);
        look.piece(c, "globe", 960, 800 - 10 * (float) Math.abs(Math.sin(now / 420.0)), 420);
        look.title(c, street != null ? "On cherche une rue…" : "La photo arrive…", 960, 910, 60, Look.CREAM, Paint.Align.CENTER);
    }

    private void photo(Canvas c) {
        Bitmap b = shown.picture;
        c.drawColor(0xFF061512);
        float cover = Math.max(1920f / b.getWidth(), 1080f / b.getHeight()), whole = Math.min(1920f / b.getWidth(), 1080f / b.getHeight());
        float k = cover / whole < 1.22f ? cover : whole, w = b.getWidth() * k, h = b.getHeight() * k; // a little may be cut, not more
        look.sheet(c, b, (1920 - w) / 2, (1080 - h) / 2, w, h);
        if (appear < 1) look.rect(c, 0, 0, Look.W, Look.H, Look.alpha(0xFF061512, 1 - appear));
        c.drawRect(0, 760, Look.W, Look.H, veil);
        count(c, "Photo ", 96);
        look.say(c, shown.spot.credit, Look.W - 96, 1034, 26, Look.CREAM, Paint.Align.RIGHT);
        float step = Math.min(200, 1300f / party.size());
        for (int p = 0; p < party.size(); p++) player(c, p, 96 + p * step, step);
    }

    private void walk(Canvas c, float dt) {
        lanes.draw(c, dt);
        count(c, "Lieu ", 0);
    }

    /** Which one this is; on the right, beside the clock, when {@code x} is 0. */
    private void count(Canvas c, String what, float x) {
        String count = what + (game.round + 1) + (rounds > 0 ? " sur " + rounds : force(", dégâts x "));
        float wide = look.titleWidth(count, 44) + 48;
        if (x == 0) x = Look.W - 96 - wide - (clock.runs() ? GeoClock.WIDE + 24 : 0);
        look.block(c, x, 66, wide, 76, 12, Look.SLAB);
        look.title(c, count, x + 24, 120, 44, Look.CREAM, Paint.Align.LEFT);
    }

    private String force(String before) { return game.force() == 1 ? "" : before + String.valueOf(game.force()).replace(".0", "").replace('.', ','); }

    /** The pawn stands up once it is placed. */
    private void player(Canvas c, int p, float x, float step) {
        boolean ready = game.sure[p];
        if (game.out(p)) {
            look.say(c, look.cut(party.names[p] + ", à terre", 25, step - 14), x, 1023, 25, Look.alpha(Look.CREAM, .6f), Paint.Align.LEFT);
            return;
        }
        if (game.life != null) {
            look.rect(c, x, 1040, step - 14, 10, Look.alpha(Look.INK, .8f));
            look.rect(c, x, 1040, (step - 14) * game.life[p] / GeoGame.LIFE, 10, Look.player(p));
        }
        float size = Math.min(130, step * .78f), room = step - 14;
        look.block(c, x, ready ? 972 : 996, room, ready ? 60 : 36, 10, ready ? Look.player(p) : Look.alpha(Look.SLAB, .85f));
        look.piece(c, party.pawn(p), x + room / 2, ready ? 974 : 998, ready ? size : size * .72f);
        look.titleFit(c, party.names[p], x + room / 2, ready ? 1014 : 1023, ready ? 32 : 25, room - 16, ready ? Look.readableOn(Look.player(p)) : Look.CREAM, Paint.Align.CENTER);
    }

    // ---------------------------------------------------------------- phones

    @Override
    void onPhone(int player, JSONObject m) {
        if (street != null && street.onPhone(player, m) || pause != null) return;
        String type = m.optString("t");
        if (stage == Stage.PHOTO && m.optInt("id") == asked) {
            if (type.equals("spot")) {
                boolean was = game.sure[player];
                game.place(player, m.optDouble("lat", 999), m.optDouble("lon", 999), m.optBoolean("sure") || was);
                if (!was && game.sure[player]) {
                    Sounds.play("land");
                    if (game.life != null && !game.allSure()) hurry(player);
                }
            } else if (type.equals("pass") && !game.out(player)) {
                pass[player] = !pass[player];
                if (passes() * 2 >= standing()) passPhoto();
            }
        } else {
            answer(next != null ? next : choices, player, m);
        }
    }

    /** In a duel, the first to decide leaves little time to the others. */
    private void hurry(int player) {
        if (clock.rushed()) return;
        clock.rush();
        first = party.names[player];
    }

    private int standing() {
        int n = 0;
        for (int p = 0; p < party.size(); p++) if (!game.out(p)) n++;
        return n;
    }

    private int passes() {
        int n = 0;
        for (boolean p : pass) if (p) n++;
        return n;
    }

    @Override
    JSONObject phoneView(int player) throws JSONException {
        if (pause != null) return waiting("Pause", "La partie reprend depuis la télé.");
        JSONObject v;
        if (stage == Stage.PHOTO && game.out(player)) v = waiting("À terre", "Les autres finissent le duel.");
        else if (stage == Stage.PHOTO) v = placing(player);
        else if (stage == Stage.ANSWER && answer.settled()) v = told(player);
        else if (choices != null) v = choices.player == player ? choices.forPhone() : podium == null ? waiting("Regardez la télé", "") : place(player);
        else v = waiting(stage == Stage.WAITING ? street != null ? "On cherche une rue" : "La photo arrive" : "Regardez la télé", "");
        if (street != null && (stage == Stage.WAITING || stage == Stage.PHOTO && !game.out(player))) v.put("street", street.view(stage == Stage.PHOTO));
        return v.put("score", BlocksPainter.points(rounds > 0 ? game.scores[player] : game.life[player]));
    }

    private JSONObject place(int player) throws JSONException {
        int n = podium.place(player);
        String said = party.team == null ? n == 1 ? "Premier de la partie" : "Vous finissez " + n + "e" : n == 1 ? "Votre équipe gagne" : "Votre équipe finit " + n + "e";
        return waiting(said, rounds > 0 ? BlocksPainter.points(game.scores[player]) + " points" : "");
    }

    private JSONObject placing(int player) throws JSONException {
        double[] g = game.guess[player];
        boolean sure = game.sure[player];
        boolean late = clock.hurry() && !sure;
        String line = late ? clock.rushed() ? first + " a posé son pion : dépêchez-vous !" : "Encore " + clock.seconds() + " s" : sure ? "Placé. Vous pouvez encore changer." : g != null ? "Validez, ou touchez un autre endroit." : street != null ? "Promenez-vous, puis ouvrez la carte." : "Regardez la télé, puis touchez la carte.";
        JSONObject v = new JSONObject().put("v", "geo").put("id", asked).put("ground", ground.name()).put("title", "Où est-ce ?").put("line", line).put("sure", sure).put("pass", pass[player]);
        if (clock.runs()) v.put("clock", clock.text()).put("hurry", clock.hurry()).put("rush", clock.rushed() && !sure);
        if (party.size() > 2) v.put("passes", passes());
        if (party.team != null) {
            JSONArray mates = new JSONArray();
            for (int p : party.mates(player)) if (p != player && game.guess[p] != null) mates.put(new JSONArray().put(game.guess[p][0]).put(game.guess[p][1]).put(party.pawn(p)));
            v.put("mates", mates);
            if (g == null && !late) v.put("line", "Vous jouez " + party.partners(player) + " : le pion le plus près compte.");
        }
        return g == null ? v : v.put("mine", new JSONArray().put(g[0]).put(g[1]));
    }

    private JSONObject told(int player) throws JSONException {
        GeoSpot s = shown.spot;
        String line = game.km[player] < 0 ? "Vous n'avez pas répondu à temps." : "À " + GeoGame.far(game.km[player]) + " : " + BlocksPainter.points(game.gained[player]) + (game.gained[player] == 1 ? " point." : " points.") + (game.best(player) == player ? party.team == null ? "" : " C'est lui qui compte." : " Celui de " + party.names[game.best(player)] + " compte.");
        if (game.life != null) line += game.hurt[player] > 0 ? " Vous perdez " + BlocksPainter.points(game.hurt[player]) + " points de vie." : " Aucun dégât.";
        JSONObject v = new JSONObject().put("v", "geo").put("id", asked).put("ground", ground.name()).put("title", s.name(ground == GeoGame.Ground.WORLD)).put("line", line).put("target", new JSONArray().put(s.lat).put(s.lon));
        if (game.guess[player] != null) v.put("mine", new JSONArray().put(game.guess[player][0]).put(game.guess[player][1]));
        if (next.player == player) v.put("next", next.id).put("nextText", game.finished() ? "Voir le classement" : following());
        return v;
    }

    // ---------------------------------------------------------------- keys

    @Override
    void onKey(int key, boolean repeat) {
        if (repeat) return;
        if (pause != null) pause.onKey(key);
        else if (choices != null) choices.onKey(key);
        else if (key == KeyEvent.KEYCODE_DPAD_CENTER && stage == Stage.ANSWER) go();
        else if (key == KeyEvent.KEYCODE_DPAD_CENTER) onBack();
    }

    @Override
    void pause() { if (pause == null && choices == null) onBack(); }

    @Override
    void onBack() {
        if (pause != null) pause = null;
        else if (choices != null) host.openMenu();
        else if (stage == Stage.PHOTO) pause = paused("Le temps est arrêté.", new String[] {"Reprendre", street != null ? "Passer ce lieu" : "Passer cette photo", "Quitter"}, () -> pause = null, this::passPhoto, host::openMenu);
        else pause = paused("Le temps est arrêté.", new String[] {"Reprendre", "Quitter"}, () -> pause = null, host::openMenu);
    }

    @Override
    void release() {
        photos.close();
        painter.shutdownNow();
    }
}
