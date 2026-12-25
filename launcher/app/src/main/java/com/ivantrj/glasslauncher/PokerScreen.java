package com.ivantrj.glasslauncher;

import android.content.Context;
import android.graphics.Canvas;
import android.view.KeyEvent;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/** Poker on screen. The cards are on the phones; alone with the remote, they are on the TV. */
final class PokerScreen extends GameScreen {

    private static final int CHIPS = 1000, BLIND = 20, THINK_MS = 900, STREET_MS = 1000, READ_MS = 6000;

    private final Party party;
    private final int people, every; // the players after the people are played by the TV
    private final Runnable settings;
    private final Random random = new Random();
    private final PokerBot bot;
    private final PokerPainter painter;
    private PokerGame game;
    private int[] place;             // 1 for the first one out
    private int out, chosen;
    private String[] labels;
    private Choices ask, choices, pause;
    private boolean open;            // nobody may bet any more: the hands are shown
    private float wait;
    private Runnable then;

    PokerScreen(Context context, Look look, Host host, Party party, int people, int level, int every, Runnable settings) {
        super(context, look, host);
        this.party = party;
        this.people = people;
        this.every = every;
        this.settings = settings;
        bot = new PokerBot(level, random);
        painter = new PokerPainter(look, party);
        play(party.room);
        setHour(5);
        begin();
    }

    // ---------------------------------------------------------------- the game

    private void begin() {
        choices = null;
        place = new int[party.size()];
        out = 0;
        game = new PokerGame(party.size(), CHIPS, BLIND, every, random);
        deal();
    }

    private void deal() {
        int before = game.blind;
        game.deal();
        painter.deal();
        for (int i = 0; i < game.n; i++) if (game.folded[i]) painter.said[i] = "plus de jetons";
        painter.news = game.blind > before ? "Les mises forcées doublent" : "Nouvelle donne";
        open = false;
        Sounds.play("card");
        next();
    }

    private void next() {
        ask = null;
        if (game.turn < 0) after(STREET_MS, this::advance);
        else if (game.turn >= people) after(THINK_MS, () -> act(bot.decide(game)));
        else ask();
        invalidate();
    }

    private void after(float ms, Runnable what) {
        wait = ms;
        then = what;
    }

    private void advance() {
        int before = game.shown;
        game.advance();
        if (game.over) {
            share();
            return;
        }
        open = game.turn < 0;
        painter.news = game.shown == 3 ? "Trois cartes sur la table" : game.shown == 4 ? "La quatrième carte" : "La dernière carte";
        for (int i = 0; i < game.n; i++) if (!game.folded[i]) painter.said[i] = game.stack[i] == 0 ? "tapis" : "";
        if (game.shown > before) Sounds.play("card");
        next();
    }

    private void ask() {
        int call = game.toCall(), pot = game.pot() + call;
        List<String> words = new ArrayList<>();
        List<Runnable> acts = new ArrayList<>();
        words.add(call == 0 ? "Parole" : call == game.stack[game.turn] ? "Tapis, " + points(call) : "Suivre, " + points(call));
        acts.add(() -> act(0));
        if (game.canRaise()) {
            int last = 0;
            for (int to : new int[] {game.leastRaise(), game.high + round(pot * .5f), game.high + pot}) {
                if (to <= last || to < game.leastRaise() || to >= game.all()) continue;
                last = to;
                words.add((game.high == 0 ? "Miser " : "Relancer à ") + points(to));
                acts.add(() -> act(to));
            }
            int all = game.all();
            words.add("Tapis, " + points(all));
            acts.add(() -> act(all));
        }
        if (call > 0) {
            words.add("Se coucher");
            acts.add(() -> act(-1));
        }
        labels = words.toArray(new String[0]);
        chosen = 0;
        ask = new Choices("À vous", "", labels, acts.toArray(new Runnable[0])).by(game.turn);
    }

    private int round(float chips) { return Math.max(1, Math.round(chips / game.blind)) * game.blind; }

    private static String points(int chips) { return BlocksPainter.points(chips); }

    /** -1 to fold, 0 to check or call, otherwise what to raise to. */
    private void act(int move) {
        int i = game.turn, call = game.toCall();
        String what;
        if (move < 0) {
            game.fold();
            what = "se couche";
        } else if (move == 0 || !game.canRaise()) {
            game.call();
            what = call == 0 ? "parole" : game.stack[i] == 0 ? "tapis" : "suit";
        } else {
            boolean first = game.high == 0;
            game.raiseTo(move);
            what = game.stack[i] == 0 ? "tapis" : (first ? "mise " : "relance à ") + points(game.bet[i]);
        }
        Sounds.play(move < 0 ? "card" : move == 0 && call == 0 ? "knock" : "coin");
        painter.said[i] = what;
        painter.news = party.names[i] + (what.equals("parole") ? " passe la parole" : what.equals("tapis") ? " met tout au tapis" : " " + what);
        next();
    }

    private void share() {
        List<String> winners = new ArrayList<>();
        int best = 0;
        for (int i = 0; i < game.n; i++) {
            if (game.folded[i]) continue;
            if (game.playing() > 1) painter.said[i] = PokerHands.name(game.score(i));
            // a part given back to whoever bet more than the others is not a win
            if (game.won[i] == 0 || game.playing() > 1 && game.score(i) < best) continue;
            int score = game.playing() > 1 ? game.score(i) : 0;
            if (score > best) winners.clear();
            best = score;
            winners.add(party.names[i]);
        }
        open = game.playing() > 1;
        painter.news = String.join(" et ", winners) + (winners.size() > 1 ? " partagent" : " gagne") + (open ? " : " + PokerHands.name(best) : " le pot, les autres sont couchés");
        Sounds.play("match");
        int leaving = 0;
        for (int i = 0; i < game.n; i++) if (game.stack[i] == 0 && place[i] == 0) {
            place[i] = out + 1;
            leaving++;
        }
        out += leaving;
        ask = null;
        boolean anyone = false;
        for (int i = 0; i < people; i++) anyone |= game.stack[i] > 0;
        after(READ_MS, game.rich() == 1 || !anyone ? this::finish : this::deal);
    }

    /** The richest wins, at the end or when the table decides to stop. */
    private void finish() {
        pause = null;
        then = null;
        ask = null;
        int best = 0;
        int[] values = new int[game.n];
        for (int i = 0; i < game.n; i++) {
            values[i] = game.stack[i] > 0 ? game.n + game.stack[i] : place[i];
            if (values[i] > values[best]) best = i;
        }
        String stand = "";
        if (people == game.n) stand = host.scores().record("poker", party, values);
        else Sounds.play(best < people ? "win" : "lose");
        choices = new Choices(party.names[best] + " gagne la partie", (game.rich() == 1 ? "Tous les jetons sont de son côté." : "Avec " + points(game.stack[best]) + " jetons.") + stand,
                new String[] {"Rejouer", "Changer les réglages", "Quitter"}, this::begin, settings, host::openMenu).by(best < people ? best : 0);
        invalidate();
    }

    /** The chips already bet go back first: nobody loses them by stopping. */
    private void stop() {
        if (!game.over) for (int i = 0; i < game.n; i++) game.stack[i] += game.put[i];
        finish();
    }

    // ---------------------------------------------------------------- drawing

    @Override
    boolean moving() { return pause == null && choices == null && (then != null || painter.moving(game)); }

    @Override
    void paint(Canvas c, long now, float dt) {
        if (pause == null && choices == null && then != null && (wait -= dt) <= 0) {
            Runnable next = then;
            then = null;
            next.run();
        }
        boolean[] seen = new boolean[game.n];
        for (int i = 0; i < game.n; i++) seen[i] = open && !game.folded[i] || party.room == null && i == 0;
        painter.draw(c, game, seen, party.room == null ? 0 : -1, dt);
        if (ask != null && byRemote()) painter.buttons(c, labels, chosen);
        else if (party.room == null && !game.folded[0] && !game.over && game.shown > 0) painter.said[0] = PokerHands.name(game.score(0));
        if (pause != null) pause.draw(look, c);
        else if (choices != null) choices.draw(look, c);
    }

    /** The remote plays for the person alone, or for a phone that is gone. */
    private boolean byRemote() { return party.room == null || !party.room.seats.get(game.turn).here(); }

    // ---------------------------------------------------------------- keys and phones

    @Override
    void onKey(int key, boolean repeat) {
        if (repeat) return;
        if (pause != null) pause.onKey(key);
        else if (choices != null) choices.onKey(key);
        else if (ask != null && byRemote()) {
            int d = key == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : key == KeyEvent.KEYCODE_DPAD_RIGHT ? 1 : 0;
            if (key == KeyEvent.KEYCODE_DPAD_CENTER) ask.pick(chosen);
            else if (d != 0) {
                chosen = Math.max(0, Math.min(labels.length - 1, chosen + d));
                Sounds.play("tick");
            }
        } else if (game.over && key == KeyEvent.KEYCODE_DPAD_CENTER && wait < READ_MS - 1500) wait = 0; // read already
    }

    @Override
    void onPhone(int player, JSONObject m) { answer(pause != null ? null : choices != null ? choices : ask, player, m); }

    @Override
    JSONObject phoneView(int player) throws JSONException {
        String score = points(game.stack[player]) + (game.stack[player] > 1 ? " jetons" : " jeton");
        if (choices != null) return (choices.player == player ? choices.forPhone() : waiting("La partie est finie", "")).put("score", score);
        if (game.hole[player] == null) return waiting("Plus de jetons", "Regardez la suite sur la télé.").put("score", score);
        boolean mine = ask != null && game.turn == player && pause == null;
        String title = mine ? "À vous" : game.over ? painter.news : game.folded[player] ? "Vous êtes hors de cette donne" : game.turn >= 0 ? "Au tour de " + party.names[game.turn] : "Regardez la télé";
        JSONObject v = new JSONObject().put("v", "hand").put("title", title).put("cards", new JSONArray(Arrays.asList(game.hole[player][0], game.hole[player][1]))).put("flip", true)
                .put("line", game.folded[player] ? "" : "Vous avez : " + PokerHands.name(game.score(player)) + ".").put("score", score);
        return mine ? v.put("id", ask.id).put("labels", new JSONArray(Arrays.asList(labels))) : v;
    }

    @Override
    void onBack() {
        if (pause != null) pause = null;
        else if (choices != null) host.openMenu();
        else pause = paused("S'arrêter ici : le plus riche gagne.", new String[] {"Reprendre", "S'arrêter ici", "Quitter sans finir"}, () -> pause = null, this::stop, host::openMenu);
    }
}
