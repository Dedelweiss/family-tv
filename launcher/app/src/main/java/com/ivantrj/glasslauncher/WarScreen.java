package com.ivantrj.glasslauncher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.KeyEvent;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.List;
import java.util.Random;

/** Bataille on screen: two packs, two cards thrown at one another, and whoever is stronger takes them. */
final class WarScreen extends GameScreen {

    private static final float LAY_MS = 420, TAKE_MS = 420, SIZE = 1.62f, PACK = 1.15f, CARD_Y = 330, PACK_Y = 400, GAP = 62;
    private static final float[] CARD_X = {690, 984}, PACK_X = {110, 1628};

    private final Party party;
    private final int people, limit; // limit: tricks before the bigger pack wins, 0 for none
    private final boolean alone;     // the cards turn by themselves
    private final boolean powers;    // some cards hide a surprise
    private final PowerShow show;
    private final Runnable settings;
    private final CardPainter cards;
    private final boolean[] ready = new boolean[2];
    private final Choices[] asks = new Choices[2];
    private final Power[] marks = new Power[2]; // what happened to the cards on the table
    private WarGame game;
    private Choices choices, pause;
    private int taker = WarGame.TIED, before; // before: cards already laid when the last ones came
    private float laid = 1, taken, share = .5f, shout, wait;
    private String news = "";
    private long over; // when the game ended: an OK meant for the next card must not start another game
    private Runnable then;

    WarScreen(Context context, Look look, Host host, Party party, int people, int limit, boolean alone, boolean powers, Runnable settings) {
        super(context, look, host);
        this.party = party;
        this.people = people;
        this.limit = limit;
        this.alone = alone;
        this.powers = powers;
        show = new PowerShow(look);
        this.settings = settings;
        cards = new CardPainter(look);
        play(party.room);
        setHour(3);
        begin();
    }

    // ---------------------------------------------------------------- the game

    private void begin() {
        choices = null;
        game = new WarGame(new Random());
        if (powers) game.withPowers();
        show.clear();
        news = "26 cartes chacun";
        next();
    }

    private void next() {
        taker = WarGame.TIED;
        marks[0] = marks[1] = null;
        if (alone) after(450, this::flip);
        else for (int p = 0; p < 2; p++) {
            int player = p;
            ready[p] = p >= people;
            asks[p] = p >= people ? null : new Choices("À vous", "", new String[] {"Retourner ma carte"}, () -> turn(player)).by(p);
        }
        invalidate();
    }

    private void turn(int player) {
        ready[player] = true;
        asks[player] = null;
        if (ready[0] && ready[1]) flip();
        invalidate();
    }

    private void after(float ms, Runnable what) {
        wait = ms;
        then = what;
    }

    private void flip() {
        asks[0] = asks[1] = null;
        marks[0] = marks[1] = null;
        before = game.laid.get(0).size();
        game.lay();
        laid = 0;
        Sounds.play("card");
        after(game.sparks.isEmpty() ? 420 : 260, this::compare);
        invalidate();
    }

    /** First the surprises of the cards, one after the other; then the stronger card. */
    private void compare() {
        if (!game.sparks.isEmpty()) {
            surprise(game.sparks.peek());
            return;
        }
        int winner = game.result();
        after(winner == WarGame.TIED ? 60 : 320, () -> {
            if (winner == WarGame.TIED) {
                news = "Égalité : une carte cachée, une carte visible";
                shout = 1;
                Sounds.play("slam");
                after(1500, this::flip);
            } else {
                taker = winner;
                taken = 0;
                int count = game.laid.get(0).size() + game.laid.get(1).size();
                news = game.saved(winner) != WarGame.TIED ? party.names[1 - winner] + " garde ses cartes" : party.names[winner] + " ramasse " + count + " cartes";
                Sounds.play(count > 2 ? "match" : "capture");
                after(TAKE_MS, () -> take(winner));
            }
        });
        invalidate();
    }

    /** In the middle of a sentence. */
    private String said(int player) { return party.names[player].replace("La télé", "la télé"); }

    private void surprise(int[] spark) {
        int me = spark[0], other = 1 - me, target;
        Power power = Power.values()[spark[1]];
        String line, name = said(me), rival = said(other);
        switch (power) {
            case BOLT: line = "La carte de " + rival + " ne vaut plus rien"; target = other; break;
            case POTION: line = "La carte de " + name + " gagne 5 points de force"; target = me; break;
            case SHEEP: line = "La carte de " + name + " ne vaut plus rien"; target = me; break;
            case SHIELD: line = party.names[me] + " ne peut pas perdre ses cartes"; target = me; break;
            case MAGNET: line = party.names[me] + " attire trois cartes de " + rival; target = other + 2; break;
            case BOMB: line = "Trois cartes de " + name + " partent chez " + rival; target = me + 2; break;
            default: line = "Les deux paquets changent de côté"; target = -1;
        }
        float half = CardPainter.W * SIZE / 2, x = target < 0 ? 960 : target < 2 ? CARD_X[target] + half : PACK_X[target - 2] + CardPainter.W * PACK / 2;
        show.start(power, line, CARD_X[me] + half, CARD_Y + CardPainter.H * SIZE, x, CARD_Y + CardPainter.H * SIZE / 2, () -> {
            game.spark();
            marks[target >= 0 && target < 2 ? target : me] = target < 2 && target >= 0 ? power : null;
            after(420, this::compare);
        });
    }

    private void take(int winner) {
        game.take(winner);
        laid = 1;
        boolean late = limit > 0 && game.tricks >= limit && game.ahead() != WarGame.TIED;
        if (game.winner() == WarGame.TIED && !late) {
            next();
            return;
        }
        int won = late && game.winner() == WarGame.TIED ? game.ahead() : game.winner();
        finish(won, late ? "Après " + game.tricks + " plis, avec " + game.packs.get(won).size() + " cartes sur 52." : "Les 52 cartes sont de son côté.");
    }

    private void finish(int won, String how) {
        String stand = "";
        over = android.os.SystemClock.uptimeMillis();
        if (people == 2) stand = host.scores().record("bataille", party, game.packs.get(0).size(), game.packs.get(1).size());
        else Sounds.play(won < people ? "win" : "lose");
        choices = ended(party.names[won] + " gagne la bataille", how + stand, this::begin, settings).by(won < people ? won : 0);
    }

    // ---------------------------------------------------------------- drawing

    private float part() { return (game.packs.get(0).size() + game.laid.get(0).size()) / 52f; }

    @Override
    boolean moving() { return pause == null && choices == null && (show.on() || then != null || laid < 1 || shout > 0 || share != part()); }

    @Override
    void paint(Canvas c, long now, float dt) {
        if (pause == null && choices == null) {
            laid = Math.min(1, laid + dt / LAY_MS);
            shout = Math.max(0, shout - dt / 1500);
            if (taker != WarGame.TIED) taken = Math.min(1, taken + dt / TAKE_MS);
            show.step(dt);
            if (!show.on() && then != null && laid == 1 && (wait -= dt) <= 0) {
                Runnable next = then;
                then = null;
                next.run();
            }
        }
        c.save();
        c.translate(show.shake(), 0);
        look.titleFit(c, news, 960, 246, 58, 1100, Look.CREAM, Paint.Align.CENTER);
        for (int p = 0; p < 2; p++) side(c, p);
        for (int p = 0; p < 2; p++) thrown(c, p);
        for (int p = 0; p < 2; p++) mark(c, p);
        balance(c, dt);
        c.restore();
        show.draw(c);
        if (shout > 0) look.solidTitle(c, "Bataille !", 960 - look.titleWidth("Bataille !", 190) / 2, 880 - 30 * shout, 190, 0xFFEF4A26, Look.INK);
        if (pause != null) pause.draw(look, c);
        else if (choices != null) choices.draw(look, c);
        else if (asks[0] != null || asks[1] != null) help(c);
    }

    private void help(Canvas c) {
        String who = asks[0] == null ? "À " + party.names[1] + " de retourner sa carte" : asks[1] == null ? "À " + party.names[0] + " de retourner sa carte" : party.names[0] + " et " + party.names[1] + ", retournez vos cartes";
        look.say(c, party.room == null ? "OK pour retourner les cartes" : who, 960, 812, 36, Look.CREAM, Paint.Align.CENTER);
    }

    private void side(Canvas c, int p) {
        int held = game.packs.get(p).size(), color = Look.player(p), ink = Look.readableOn(color);
        float x = PACK_X[p], w = CardPainter.W * PACK, bottom = PACK_Y + CardPainter.H * PACK;
        if (held == 0) cards.empty(c, x, PACK_Y, -1);
        else for (int k = (held + 4) / 5; k > 0; k--) cards.card(c, -1, x, PACK_Y + 5 * k - 5, PACK, 1); // as thick as it is
        float plate = p == 0 ? 60 : Look.W - 60 - 330;
        look.block(c, plate, bottom + 76, 330, 104, 16, color);
        look.piece(c, party.pawn(p), plate + 54, bottom + 174, 116);
        look.titleFit(c, party.names[p], plate + 112, bottom + 144, 44, 128, ink, Paint.Align.LEFT);
        look.title(c, String.valueOf(held), plate + 312, bottom + 150, 62, ink, Paint.Align.RIGHT);
    }

    /** The cards of the trick; the older ones of a battle lie outwards, every second one face down. */
    private void thrown(Canvas c, int p) {
        List<Integer> all = game.laid.get(p);
        int n = all.size();
        for (int k = 0; k < n; k++) {
            float restX = CARD_X[p] + (p == 0 ? -1 : 1) * (n - 1 - k) * Math.min(GAP, 330f / Math.max(1, n - 1)), x = restX, y = CARD_Y, size = SIZE, turn = k % 2 == 0 || k == n - 1 ? 1 : 0;
            if (k >= before && laid < 1) {
                float t = 1 - (1 - laid) * (1 - laid);
                x = PACK_X[p] + (restX - PACK_X[p]) * t;
                y = PACK_Y + (CARD_Y - PACK_Y) * t;
                size = PACK + (SIZE - PACK) * t;
                turn *= t;
            }
            if (taker != WarGame.TIED) {
                float t = taken * taken;
                x += (PACK_X[game.saved(taker) == p ? p : taker] - x) * t;
                y += (PACK_Y - y) * t;
                size += (PACK - size) * t;
                turn *= 1 - t;
            }
            cards.card(c, turn == 0 ? -1 : all.get(k), x, y, size, turn == 0 ? 1 : turn);
        }
    }

    /** What a surprise did to the card, and its force now. */
    private void mark(Canvas c, int p) {
        if (marks[p] == null || taker != WarGame.TIED || laid < 1) return;
        float x = CARD_X[p] + CardPainter.W * SIZE / 2, floor = CARD_Y + CardPainter.H * SIZE;
        look.piece(c, marks[p].piece(), x + (p == 0 ? -96 : 96), floor + 26, 150);
        if (marks[p] == Power.SHIELD) return;
        look.block(c, x - 56, floor - 46, 112, 76, 12, marks[p] == Power.POTION ? marks[p].color : Look.SLAB);
        look.title(c, String.valueOf(game.force[p]), x, floor + 14, 62, Look.CREAM, Paint.Align.CENTER);
    }

    /** Who holds how much of the pack, as one bar. */
    private void balance(Canvas c, float dt) {
        share = ease(share, part(), dt, 160);
        float w = 1728 * share;
        look.block(c, 96, 966, 1728, 40, 14, Look.player(1));
        if (w > 1) look.rect(c, 96, 966, w, 40, Look.player(0));
        look.say(c, limit > 0 ? "Pli " + (game.tricks + 1) + " sur " + Math.max(limit, game.tricks + 1) : "Pli " + (game.tricks + 1), 96, 940, 30, Look.CREAM, Paint.Align.LEFT);
    }

    // ---------------------------------------------------------------- keys and phones

    @Override
    void onKey(int key, boolean repeat) {
        if (pause != null || choices != null) {
            if (!repeat && (pause != null || android.os.SystemClock.uptimeMillis() - over > 1500)) (pause != null ? pause : choices).onKey(key);
        } else if (key == KeyEvent.KEYCODE_DPAD_CENTER && (asks[0] != null || asks[1] != null)) flip(); // held down, the cards follow one another
    }

    @Override
    void onPhone(int player, JSONObject m) { answer(pause != null ? null : choices != null ? choices : player < 2 ? asks[player] : null, player, m); }

    @Override
    JSONObject phoneView(int player) throws JSONException {
        int held = game.packs.get(player).size();
        Choices c = choices != null ? choices : asks[player];
        JSONObject v = pause == null && c != null && c.player == player ? c.forPhone() : waiting(shout > 0 ? "Bataille !" : choices != null ? "La partie est finie" : "Regardez la télé", "");
        return v.put("score", held + (held > 1 ? " cartes" : " carte"));
    }

    @Override
    void onBack() {
        if (pause != null) pause = null;
        else if (choices != null) host.openMenu();
        else pause = paused("Les cartes restent en place.", new String[] {"Reprendre", "Quitter"}, () -> pause = null, host::openMenu);
    }
}
