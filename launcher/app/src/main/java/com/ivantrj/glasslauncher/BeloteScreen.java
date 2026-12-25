package com.ivantrj.glasslauncher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/** Belote on screen: partners face each other around the cloth, the trump on the left, the points on the right. */
final class BeloteScreen extends CardScreen {

    private static final int THINK_MS = 900, SHOW_MS = 1500, READ_MS = 9000;
    private static final float FELT_X = 640, FELT_Y = 166, FELT_W = 640, FELT_H = 520, SWEEP_MS = 320, PLATE_W = 330;
    /** From the bottom, clockwise: the plates, then the cards of the trick. */
    private static final float[][] PLATES = {{795, 668}, {240, 250}, {795, 44}, {1350, 250}}, SPOTS = {{884, 430}, {700, 306}, {884, 186}, {1068, 306}};

    private static final String[] RANKS = {"as", "", "", "", "", "", "7", "8", "9", "10", "valet", "dame", "roi"};

    private final int target;
    private final BeloteGame game;
    private final int[] spot = new int[4]; // where each player sits
    private final String[] said = {"", "", "", ""};
    private boolean showing, ended;        // a whole trick, or the points of the deal
    private float sweep;

    /** {@code order}: around the table; the first and the third play together. */
    BeloteScreen(Context context, Look look, Host host, Party party, int people, int[] order, int target, Runnable settings) {
        super(context, look, host, party, people, settings);
        this.target = target;
        game = new BeloteGame(order, new Random());
        for (int i = 0; i < 4; i++) spot[order[i]] = i;
        setHour(4);
        deal();
    }

    // ---------------------------------------------------------------- the game

    @Override
    void begin() {
        game.total[0] = game.total[1] = game.held = 0;
        game.deal();
        deal();
    }

    private void deal() {
        ended = showing = false;
        java.util.Arrays.fill(said, "");
        news.clear();
        say(party.names[game.dealer] + " a donné, " + party.names[game.turn] + " parle");
        Sounds.play("card");
        bid();
    }

    private static String suit(int s) { return EightsGame.SUITS[s].toLowerCase(Locale.FRENCH); }

    private void bid() {
        answered();
        if (tv()) {
            after(THINK_MS, () -> {
                int s = game.bid();
                if (s < 0) pass();
                else take(s);
            });
            return;
        }
        List<String> words = new ArrayList<>();
        List<Runnable> acts = new ArrayList<>();
        for (int s = 0; s < 4; s++) if ((s == game.turned / 13) != game.secondRound()) {
            int suit = s;
            words.add(game.secondRound() ? "Atout " + suit(s) : "Prendre");
            acts.add(() -> take(suit));
        }
        words.add("Passer");
        acts.add(this::pass);
        askTurn(game.secondRound() ? "Personne n'a pris : choisissez une autre couleur, ou passez." : "Carte retournée : " + RANKS[game.turned % 13] + " de " + suit(game.turned / 13) + ". Vous prenez ?",
                new ArrayList<>(), words.toArray(new String[0]), acts.toArray(new Runnable[0]));
    }

    private void pass() {
        int player = game.turn;
        answered();
        said[player] = "passe";
        Sounds.play("knock");
        boolean more = game.pass();
        if (more && game.passes == 4) {
            java.util.Arrays.fill(said, "");
            say("Personne n'a pris, second tour");
        }
        if (more) {
            bid();
            return;
        }
        say("Personne ne prend : on redonne");
        after(1800, () -> {
            game.deal();
            deal();
        });
    }

    private void take(int suit) {
        int player = game.turn;
        answered();
        java.util.Arrays.fill(said, "");
        said[player] = "a pris";
        game.take(suit);
        say(party.names[player] + " prend à " + suit(suit));
        Sounds.play("flag");
        after(900, this::ready);
    }

    private void ready() {
        answered();
        if (tv()) after(THINK_MS, () -> put(game.choose()));
        else {
            List<Integer> can = game.legal();
            askTurn(game.laid == 0 ? "Vous ouvrez. Atout : " + suit(game.trump) + "." : "Demandé : " + suit(game.trick[game.leader] / 13) + ". Atout : " + suit(game.trump) + ".", can, new String[0]);
        }
    }

    @Override
    void choose(int card) { put(card); }

    private void put(int card) {
        int player = game.turn, at = spot[player];
        answered();
        String call = game.call(player, card);
        boolean whole = game.play(card);
        table.fly(card, PLATES[at][0] + 100, PLATES[at][1], .5f, SPOTS[at][0], SPOTS[at][1], 1);
        Sounds.play("card");
        if (call != null) {
            say(party.names[player] + " : « " + call + " »");
            Sounds.play("bonus");
        }
        if (!whole) {
            ready();
            return;
        }
        showing = true;
        sweep = 0;
        say(party.names[game.master()] + " ramasse " + worth() + (worth() > 1 ? " points" : " point"));
        after(SHOW_MS, () -> {
            showing = false;
            game.collect();
            if (game.over) end();
            else ready();
        });
    }

    private int worth() {
        int sum = 0;
        for (int c : game.trick) sum += game.worth(c);
        return sum;
    }

    private void end() {
        ended = true;
        Sounds.play(game.outcome == BeloteGame.FAILED ? "lose" : "match");
        after(READ_MS, () -> {
            int won = game.winner(target);
            if (won < 0) {
                game.deal();
                deal();
                return;
            }
            int[] values = new int[4];
            for (int p = 0; p < 4; p++) values[p] = game.total[game.team(p)];
            int one = game.order[won];
            finish(team(won) + " gagnent", game.total[won] + " points à " + game.total[1 - won] + ".", Math.min(one, game.partner(one)), "belote", values);
        });
    }

    @Override
    boolean reading() { return ended; }

    // ---------------------------------------------------------------- the screen

    private String team(int t) { return party.names[game.order[t]] + " et " + party.names[game.order[t + 2]]; }

    @Override
    int turn() { return showing || ended ? -1 : game.turn; }

    /** The trumps first, then the suits, each from its strongest card. */
    @Override
    List<Integer> hand(int player) {
        List<Integer> hand = new ArrayList<>(game.hands.get(player));
        hand.sort((a, b) -> group(a) != group(b) ? group(a) - group(b) : game.strength(b) - game.strength(a));
        return hand;
    }

    private int group(int card) { return card / 13 == game.trump ? -1 : card / 13; }

    @Override
    String score(int player) { return game.total[game.team(player)] + " points"; }

    @Override
    String waitingTitle(int player) { return turn() < 0 ? "Regardez la télé" : super.waitingTitle(player); }

    @Override
    void table(Canvas c, float dt) {
        look.shadow(c, FELT_X, FELT_Y + FELT_H, FELT_W, 40);
        look.block(c, FELT_X, FELT_Y, FELT_W, FELT_H, 26, CardTable.FELT);
        for (int p = 0; p < 4; p++) {
            String note = !said[p].isEmpty() ? said[p] : p == game.dealer && game.bidding ? "a donné" : "avec " + party.names[game.partner(p)];
            table.plate(c, p, PLATES[spot[p]][0], PLATES[spot[p]][1], PLATE_W, p == turn(), -1, note, dt);
        }
        if (ended) result(c);
        else if (game.bidding) {
            table.cards.card(c, game.turned, 960 - 99, 288, 1.3f, 1);
        } else trick(c, dt);
        trump(c);
        points(c);
        if (!news.isEmpty()) news(c, 706, 720);
    }

    /** The whole trick stays, its winner framed, then slides to them. */
    private void trick(Canvas c, float dt) {
        int best = showing ? game.master() : -1;
        if (showing && !table.flying()) sweep = Math.min(SHOW_MS, sweep + dt);
        float t = Math.max(0, (sweep - SHOW_MS + SWEEP_MS) / SWEEP_MS);
        for (int k = 0, p = game.leader; k < game.laid; k++, p = game.next(p)) {
            if (game.trick[p] == table.inFlight()) continue;
            float x = SPOTS[spot[p]][0], y = SPOTS[spot[p]][1], size = 1;
            if (showing) {
                float[] to = PLATES[spot[best]];
                x += (to[0] + 100 - x) * t * t;
                y += (to[1] - y) * t * t;
                size -= .5f * t * t;
            }
            table.cards.card(c, game.trick[p], x, y, size, 1);
            if (p == best && t == 0 && !table.flying()) look.frame(c, x, y, CardPainter.W, CardPainter.H, 7, CardTable.GOLD);
        }
    }

    private void trump(Canvas c) {
        if (game.trump < 0) {
            look.title(c, game.secondRound() ? "Second tour" : "Qui prend ?", 96, 470, 54, Look.CREAM, Paint.Align.LEFT);
            look.say(c, game.secondRound() ? "une autre couleur que le " + suit(game.turned / 13) : "atout " + suit(game.turned / 13) + ", ou passer", 96, 516, 32, Look.CREAM, Paint.Align.LEFT);
            return;
        }
        table.cards.emblem(c, game.trump, 96, 428);
        look.say(c, "Atout", 276, 470, 32, Look.CREAM, Paint.Align.LEFT);
        look.title(c, EightsGame.SUITS[game.trump], 276, 524, 56, Look.CREAM, Paint.Align.LEFT);
        look.say(c, look.cut("pris par " + party.names[game.taker], 32, 320), 276, 568, 32, Look.CREAM, Paint.Align.LEFT);
    }

    private void points(Canvas c) {
        look.say(c, target > 0 ? "Partie en " + target : "En une donne", 1350, 442, 30, Look.CREAM, Paint.Align.LEFT);
        for (int t = 0; t < 2; t++) {
            float y = 462 + t * 104;
            look.block(c, 1350, y, 474, 88, 12, Look.SLAB);
            look.titleFit(c, team(t), 1372, y + 40, 34, 300, Look.CREAM, Paint.Align.LEFT);
            look.say(c, game.points[t] + " dans la donne", 1372, y + 74, 25, Look.CREAM, Paint.Align.LEFT);
            look.title(c, String.valueOf(game.total[t]), 1806, y + 62, 54, CardTable.GOLD, Paint.Align.RIGHT);
        }
        if (game.held > 0) look.say(c, game.held + " points en jeu pour la donne suivante", 1350, 700, 28, Look.CREAM, Paint.Align.LEFT);
    }

    private void result(Canvas c) {
        int mine = game.team(game.taker);
        boolean capot = game.tricks[0] == 8 || game.tricks[1] == 8;
        String title = capot ? "Capot !" : game.outcome == BeloteGame.MADE ? "Contrat réussi" : game.outcome == BeloteGame.FAILED ? "Dedans !" : "Litige";
        String how = game.outcome == BeloteGame.MADE ? team(mine) + " avaient pris." : game.outcome == BeloteGame.FAILED ? team(mine) + " avaient pris et font moins que l'autre équipe." : "Égalité : les points de " + team(mine) + " iront à la prochaine donne.";
        look.titleFit(c, title, 960, 286, 78, 580, Look.CREAM, Paint.Align.CENTER);
        float y = 338;
        for (String l : look.wrap(how, 30, 560)) {
            look.say(c, l, 960, y, 30, Look.CREAM, Paint.Align.CENTER);
            y += 38;
        }
        for (int t = 0; t < 2; t++) {
            look.titleFit(c, team(t), 680, 480 + t * 74, 44, 400, Look.CREAM, Paint.Align.LEFT);
            look.title(c, "+" + game.gained[t], 1240, 484 + t * 74, 58, CardTable.GOLD, Paint.Align.RIGHT);
        }
        if (game.belote >= 0) look.say(c, "Belote et rebelote de " + party.names[game.belote] + " : 20", 960, 626, 28, Look.CREAM, Paint.Align.CENTER);
    }
}
