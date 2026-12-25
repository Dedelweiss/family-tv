package com.ivantrj.glasslauncher;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.KeyEvent;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** The cards of the next game: a ready-made set, then each card in or out. */
final class WolfCardsScreen extends GameScreen {

    private static final int COLUMNS = 7, BASE = 0, MORE = 1, WOLVES = 2, CAPTAIN = 3, DEBATE = 4, NIGHTS = 5, PLAY = 6, TOPS = 7;
    private static final int[] MINUTES = {2, 3, 5, 0};
    private static final float X = 96, STEP = 247, W = 231, TOP = 316, ROW = 212, H = 192;

    private final Party party;
    private final Runnable back;
    private final SharedPreferences prefs;
    private final WolfDeck deck;
    private final List<WolfRole> roles = new ArrayList<>();
    private boolean captain, shown;
    private int minutes, at = PLAY; // the top blocks, then the cards

    WolfCardsScreen(Context context, Look look, Host host, Party party, Runnable back) {
        super(context, look, host);
        this.party = party;
        this.back = back;
        prefs = context.getSharedPreferences("games", Context.MODE_PRIVATE);
        deck = new WolfDeck(party.size());
        deck.read(prefs.getString("wolfDeck" + party.size(), ""));
        captain = prefs.getBoolean("wolfCaptain", party.size() > 6);
        shown = prefs.getBoolean("wolfCauses", false);
        minutes = Math.min(MINUTES.length - 1, prefs.getInt("wolfDebate", 1));
        for (WolfRole r : WolfRole.values()) if (r != WolfRole.WOLF && r != WolfRole.VILLAGER) roles.add(r);
        play(party.room);
        setHour(4);
    }

    // ---------------------------------------------------------------- drawing

    @Override
    boolean moving() { return false; }

    private boolean is(boolean advanced) {
        WolfDeck d = new WolfDeck(deck.players);
        d.preset(advanced);
        return d.write().equals(deck.write());
    }

    @Override
    void paint(Canvas c, long now, float dt) {
        String debate = MINUTES[minutes] == 0 ? "Sans limite" : MINUTES[minutes] + " min";
        String[] names = {"Jeu de base", "Jeu avancé", "Loups", "Capitaine", "Débat", "Morts de la nuit", "Jouer"}, values = {"", "", String.valueOf(deck.wolves), captain ? "Avec" : "Sans", debate, shown ? "Montrées" : "Secrètes", ""};
        for (int i = 0; i < TOPS; i++) top(c, i, names[i], values[i]);
        for (int i = 0; i < roles.size(); i++) card(c, i);
        look.titleFit(c, count(), X, 1000, 44, 1728, deck.ready() ? Look.CREAM : Look.PLAYERS[1], Paint.Align.LEFT);
        look.say(c, look.cut(hint(), 32, 1728), X, 1050, 32, Look.CREAM, Paint.Align.LEFT);
    }

    private void top(Canvas c, int i, String name, String value) {
        boolean on = at == i, set = i == BASE && is(false) || i == MORE && is(true);
        float w = STEP, x = X + i * w, y = on ? 88 : 104;
        int face = on ? i == PLAY ? deck.ready() ? Look.PLAYERS[0] : Look.PLAYERS[3] : Look.PLAYERS[1] : set ? 0xFF2F6F58 : Look.SLAB, ink = Look.readableOn(face);
        look.block(c, x, y, w - 18, 152, 18, face);
        if (value.isEmpty()) {
            look.titleFit(c, name, x + (w - 18) / 2, y + 96, i == PLAY ? 72 : 50, w - 50, ink, Paint.Align.CENTER);
            return;
        }
        look.say(c, look.cut(name, 28, w - 40), x + 20, y + 46, 28, ink, Paint.Align.LEFT);
        look.titleFit(c, value, x + 20, y + 122, 60, w - (on ? 104 : 56), ink, Paint.Align.LEFT);
        if (on) look.say(c, "OK", x + w - 38, y + 118, 32, ink, Paint.Align.RIGHT);
    }

    private void card(Canvas c, int i) {
        WolfRole r = roles.get(i);
        boolean on = at == TOPS + i, in = deck.cards.contains(r);
        float x = X + i % COLUMNS * STEP, y = TOP + i / COLUMNS * ROW - (on ? 10 : 0);
        int face = on ? Look.PLAYERS[1] : in ? 0xFF2F6F58 : Look.SLAB, ink = Look.readableOn(face);
        look.block(c, x, y, W, H, 14, face);
        look.piece(c, r.art, x + W / 2, y + 138, 132);
        if (!in) look.rect(c, x + 2, y + 2, W - 4, 138, Look.alpha(face, .62f)); // asleep
        look.titleFit(c, r.title.split(" à | des ")[0], x + W / 2, y + 176, 32, W - 24, in ? ink : Look.alpha(ink, .7f), Paint.Align.CENTER);
        if (in) check(c, x + W - 34, y + 34, ink);
    }

    private void check(Canvas c, float x, float y, int ink) {
        for (int i = 0; i < 9; i++) look.rect(c, x - 14 + i, y - 1 + i, 5, 6, ink);
        for (int i = 0; i < 17; i++) look.rect(c, x - 6 + i, y + 8 - i, 5, 6, ink);
    }

    private String count() {
        if (deck.villagers() < 0) return "Trop de cartes pour " + deck.players + " joueurs : retirez-en " + -deck.villagers();
        if (2 * deck.wolves >= deck.players) return "Trop de loups pour " + deck.players + " joueurs";
        int v = deck.villagers();
        return deck.players + " joueurs : " + deck.wolves + (deck.wolves > 1 ? " loups, " : " loup, ") + v + (v > 1 ? " simples villageois" : " simple villageois")
                + (deck.cards.contains(WolfRole.THIEF) ? ", et deux cartes pour le voleur" : "");
    }

    private String hint() {
        if (at >= TOPS) return roles.get(at - TOPS).power;
        switch (at) {
            case BASE: return "Les cartes d'origine, choisies pour votre nombre de joueurs.";
            case MORE: return "Avec les cartes des extensions, choisies pour votre nombre de joueurs.";
            case WOLVES: return "OK pour en ajouter. Les loups spéciaux sont compris.";
            case CAPTAIN: return "Élu le premier matin, sa voix compte double.";
            case DEBATE: return "Le temps de parole avant chaque vote. OK sur la télécommande l'abrège.";
            case NIGHTS: return shown ? "La scène dit qui a frappé : loups, potion ou épée. Plus facile pour le village." : "Le matin, la même scène pour tous : à vous de deviner qui a frappé.";
            default: return deck.players < 8 ? "Bas pour choisir les cartes une par une. Le jeu est meilleur à partir de huit." : "Bas pour choisir les cartes une par une.";
        }
    }

    // ---------------------------------------------------------------- keys

    @Override
    void onKey(int key, boolean repeat) {
        if (key == KeyEvent.KEYCODE_DPAD_CENTER) {
            if (!repeat) press();
        } else if (key == KeyEvent.KEYCODE_DPAD_LEFT || key == KeyEvent.KEYCODE_DPAD_RIGHT) {
            int to = at + (key == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : 1);
            if (row(to) == row(at) && to < TOPS + roles.size()) at = to;
        } else if (at < TOPS) {
            if (key == KeyEvent.KEYCODE_DPAD_DOWN) at = TOPS + at;
        } else {
            int to = at - TOPS + (key == KeyEvent.KEYCODE_DPAD_UP ? -COLUMNS : COLUMNS);
            if (to < 0) at -= TOPS;
            else if (to < roles.size()) at = TOPS + to;
        }
    }

    private static int row(int i) { return i < 0 ? -1 : i < TOPS ? 0 : 1 + (i - TOPS) / COLUMNS; }

    private void press() {
        if (at >= TOPS) deck.toggle(roles.get(at - TOPS));
        else if (at == BASE || at == MORE) deck.preset(at == MORE);
        else if (at == WOLVES) moreWolves();
        else if (at == CAPTAIN) captain = !captain;
        else if (at == DEBATE) minutes = (minutes + 1) % MINUTES.length;
        else if (at == NIGHTS) shown = !shown;
        else if (deck.ready()) start();
    }

    /** Round again after the most this table can take. */
    private void moreWolves() {
        int before = deck.wolves;
        deck.addWolves(1);
        if (deck.wolves <= before) deck.addWolves(-before);
    }

    private void start() {
        prefs.edit().putString("wolfDeck" + deck.players, deck.write()).putBoolean("wolfCaptain", captain).putInt("wolfDebate", minutes).putBoolean("wolfCauses", shown).apply();
        host.open(new WolfScreen(getContext(), look, host, party, this::deal, MINUTES[minutes], back));
    }

    private WolfGame deal() {
        WolfGame g = new WolfGame(party.names, deck.deal(new Random()), captain, new Random());
        g.causesShown = shown;
        return g;
    }

    @Override
    JSONObject phoneView(int player) throws JSONException { return waiting("Vous êtes à table", "Les cartes se choisissent sur la télé."); }

    @Override
    void onBack() { host.openMenu(); }
}
