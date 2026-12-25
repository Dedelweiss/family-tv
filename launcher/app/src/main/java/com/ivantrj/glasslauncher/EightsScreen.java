package com.ivantrj.glasslauncher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/** 8 américain on screen: the stock and the pile in the middle, who holds how many cards above. */
final class EightsScreen extends CardScreen {

    private static final int THINK_MS = 850, READ_MS = 4000;
    private static final float BIG = 1.3f, STOCK_X = 716, PILE_X = 1004, MIDDLE_Y = 366;

    private final int target;
    private final boolean special;
    private final Random random = new Random();
    private EightsGame game;
    private int[] wins;
    private int first;

    EightsScreen(Context context, Look look, Host host, Party party, int people, boolean special, int target, Runnable settings) {
        super(context, look, host, party, people, settings);
        this.special = special;
        this.target = target;
        setHour(4);
        begin();
    }

    // ---------------------------------------------------------------- the game

    @Override
    void begin() {
        wins = new int[party.size()];
        first = random.nextInt(party.size());
        deal();
    }

    private void deal() {
        game = new EightsGame(party.size(), special, first, random);
        news.clear();
        first = (first + 1) % party.size();
        Sounds.play("card");
        ready();
    }

    private void ready() {
        answered();
        if (tv()) {
            after(THINK_MS, this::robot);
            return;
        }
        String word = game.drew ? "Passer" : game.debt > 0 ? "Piocher " + game.debt + " cartes" : "Piocher";
        String line = game.debt > 0 ? "Répondez par un 2, ou piochez " + game.debt + " cartes." : game.drew ? "Vous pouvez poser la carte piochée." : "Il faut du " + suit(game.suit) + rank() + ", ou un 8.";
        askTurn(line, game.playable(), new String[] {word}, () -> { if (game.drew) pass(); else draw(); });
    }

    private static String suit(int s) { return EightsGame.SUITS[s].toLowerCase(Locale.FRENCH); }

    /** ", un roi": what else may be laid. */
    private String rank() {
        int r = game.top() % 13;
        if (r == EightsGame.EIGHT) return "";
        return r == 0 ? ", un as" : r == 11 ? ", une dame" : r == 10 ? ", un valet" : r == 12 ? ", un roi" : ", un " + (r + 1);
    }

    private void robot() {
        int card = game.choose();
        if (card >= 0) put(card, game.favourite(card));
        else if (game.drew) pass();
        else draw();
    }

    /** An 8 first asks for its suit. */
    @Override
    void choose(int card) {
        if (card % 13 != EightsGame.EIGHT || game.hands.get(game.turn).size() == 1) {
            put(card, card / 13);
            return;
        }
        Runnable[] acts = new Runnable[4];
        for (int s = 0; s < 4; s++) {
            int suit = s;
            acts[s] = () -> put(card, suit);
        }
        question("Quelle couleur ?", "Le suivant devra la suivre.", EightsGame.SUITS, acts);
    }

    private void put(int card, int suit) {
        int player = game.turn, rank = card % 13;
        answered();
        boolean won = game.play(card, suit);
        table.fly(card, table.rowX(player) + 30, 200, .5f, PILE_X, MIDDLE_Y, BIG);
        Sounds.play("card");
        String who = party.names[player];
        if (won) {
            wonRound(player);
            return;
        }
        if (rank == EightsGame.EIGHT) say(who + " demande " + suit(suit));
        else if (special && rank == EightsGame.TWO) say(who + " pose un 2 : " + game.debt + " cartes pour " + party.names[game.turn]);
        else if (special && rank == EightsGame.JACK) say(who + " pose un valet et saute un tour");
        else if (special && rank == EightsGame.ACE) say(who + (game.n == 2 ? " pose un as et rejoue" : " pose un as et change le sens"));
        if (game.hands.get(player).size() == 1) say("Plus qu'une carte pour " + who);
        ready();
    }

    private void draw() {
        int player = game.turn, got = game.draw();
        if (got == 0) say("La pioche est vide : " + party.names[player] + " passe");
        else {
            table.fly(-1, STOCK_X, MIDDLE_Y, BIG, table.rowX(player) + 30, 200, .5f);
            Sounds.play("card");
            if (got > 1) say(party.names[player] + " pioche " + got + " cartes");
        }
        ready();
    }

    private void pass() {
        game.pass();
        ready();
    }

    private void wonRound(int player) {
        wins[player]++;
        say(party.names[player] + " n'a plus de cartes");
        if (wins[player] < target) {
            Sounds.play("match");
            after(READ_MS, this::deal);
        } else after(900, () -> finish(party.names[player] + " gagne la partie", target > 1 ? target + " manches gagnées." : "Toutes ses cartes sont posées.", player, "huit", wins));
    }

    // ---------------------------------------------------------------- the screen

    @Override
    int turn() { return game.turn; }

    @Override
    List<Integer> hand(int player) {
        List<Integer> hand = new ArrayList<>(game.hands.get(player));
        Collections.sort(hand);
        return hand;
    }

    @Override
    String score(int player) {
        int held = game.hands.get(player).size();
        return target > 1 ? wins[player] + " sur " + target : held + (held > 1 ? " cartes" : " carte");
    }

    @Override
    void table(Canvas c, float dt) {
        for (int i = 0; i < game.n; i++) {
            int held = game.hands.get(i).size();
            table.inRow(c, i, game.turn, held, target > 1 ? wins[i] + " sur " + target : held == 1 ? "dernière carte" : held == 0 ? "a fini" : "cartes", game.n > 2 ? game.way : 0, dt);
        }
        look.shadow(c, 640, 716, 700, 40);
        look.block(c, 640, 336, 700, 380, 26, CardTable.FELT);
        for (int k = Math.min(3, (game.stock.size() + 11) / 12); k > 0; k--) table.cards.card(c, -1, STOCK_X - 5 * k, MIDDLE_Y + 5 * k, BIG, 1);
        look.say(c, game.stock.size() + " à piocher", STOCK_X + 98, 698, 28, Look.CREAM, Paint.Align.CENTER);
        pile(c);
        asked(c);
        news(c, 380, 740);
    }

    /** The last cards show under the top one, each a little askew. */
    private void pile(Canvas c) {
        int n = game.pile.size() - (table.inFlight() >= 0 ? 1 : 0);
        for (int i = Math.max(0, n - 4); i < n; i++) {
            c.save();
            c.rotate(i == n - 1 ? 0 : i * 47 % 17 - 8, PILE_X + 98, MIDDLE_Y + 138);
            table.cards.card(c, game.pile.get(i), PILE_X, MIDDLE_Y, BIG, 1);
            c.restore();
        }
    }

    /** What the next card must follow: an asked suit, or the cards a 2 makes draw. */
    private void asked(Canvas c) {
        if (game.debt > 0) {
            look.title(c, "+" + game.debt, 1420, 520, 150, 0xFFEF4A26, Paint.Align.LEFT);
            look.say(c, "à piocher, ou un autre 2", 1424, 572, 32, Look.CREAM, Paint.Align.LEFT);
        } else if (game.top() % 13 == EightsGame.EIGHT) {
            table.cards.emblem(c, game.suit, 1420, 392);
            look.title(c, EightsGame.SUITS[game.suit], 1420, 602, 50, Look.CREAM, Paint.Align.LEFT);
            look.say(c, "demandé par le 8", 1420, 644, 30, Look.CREAM, Paint.Align.LEFT);
        }
    }
}
