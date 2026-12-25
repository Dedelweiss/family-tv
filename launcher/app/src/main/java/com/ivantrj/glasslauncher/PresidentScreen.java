package com.ivantrj.glasslauncher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Président on screen: what was laid last in the middle, the ranks of the last deal on the plates. */
final class PresidentScreen extends CardScreen {

    private static final int THINK_MS = 800, CLOSE_MS = 1100, READ_MS = 7000;
    private static final float SIZE = 1.25f, Y = 372;
    private static final String[] MANY = {"", "une seule", "les deux", "les trois", "les quatre"}, NAMES = {"as", "2", "3", "4", "5", "6", "7", "8", "9", "10", "valet", "dame", "roi"};

    private final int deals;
    private final boolean strict, revolutions;
    private final String[] roles;
    private PresidentGame game;
    private int deal;
    private boolean closing, ended; // closing: the trick stays a moment before it is cleared

    PresidentScreen(Context context, Look look, Host host, Party party, int people, int deals, boolean strict, boolean revolutions, Runnable settings) {
        super(context, look, host, party, people, settings);
        this.deals = deals;
        this.strict = strict;
        this.revolutions = revolutions;
        roles = new String[party.size()];
        setHour(5); // dark enough for the words around the cloth
        begin();
    }

    // ---------------------------------------------------------------- the game

    @Override
    void begin() {
        game = new PresidentGame(party.size(), strict, revolutions, new Random());
        java.util.Arrays.fill(roles, "");
        deal = 1;
        news.clear();
        ended = closing = false;
        Sounds.play("card");
        ready();
    }

    private void again() {
        int last = game.finished.get(game.n - 1), first = game.finished.get(0);
        for (int i = 0; i < game.n; i++) roles[i] = game.role(i);
        game.deal();
        deal++;
        ended = closing = false;
        news.clear();
        say(party.names[last] + " donne ses deux meilleures cartes à " + party.names[first] + " et commence");
        Sounds.play("card");
        ready();
    }

    private void ready() {
        answered();
        if (tv()) {
            after(THINK_MS, this::robot);
            return;
        }
        boolean lead = game.count == 0;
        String line = lead ? "Posez ce que vous voulez." : (game.count == 1 ? "Une carte" : game.count + " cartes pareilles") + (strict ? ", plus fort que " : ", au moins ") + "le " + NAMES[last() % 13] + ".";
        askTurn(line.replace("le as", "l'as").replace("le dame", "la dame"), game.playable(), lead ? new String[0] : new String[] {"Passer"}, this::pass);
    }

    private int last() { return game.pile.get(game.pile.size() - 1).get(0); }

    private void robot() {
        int rank = game.choose();
        if (rank < 0) pass();
        else put(rank, game.count == 0 ? game.held(game.turn, rank) : game.count);
    }

    /** To lead, a pair may be laid whole or not. */
    @Override
    void choose(int card) {
        int rank = card % 13, held = game.held(game.turn, rank);
        if (game.count > 0 || held == 1) {
            put(rank, Math.max(1, game.count));
            return;
        }
        String[] labels = new String[held];
        Runnable[] acts = new Runnable[held];
        for (int i = 0; i < held; i++) {
            int cards = held - i;
            labels[i] = cards == held ? "Poser " + MANY[cards] : cards == 1 ? "Une seule" : "Seulement " + cards;
            acts[i] = () -> put(rank, cards);
        }
        question("Combien ?", "Les autres devront en poser autant.", labels, acts);
    }

    private void put(int rank, int cards) {
        int player = game.turn;
        boolean before = game.upside;
        answered();
        boolean closed = game.play(rank, cards);
        table.fly(last(), table.rowX(player) + 30, 200, .5f, left(cards), Y, SIZE);
        Sounds.play("card");
        String who = party.names[player];
        if (game.upside != before) {
            say(game.upside ? "Révolution de " + who + " : le 3 devient le plus fort !" : who + " remet tout à l'endroit");
            Sounds.play("slam");
        }
        if (game.finished.contains(player)) say(who + " n'a plus de cartes : " + game.role(player));
        if (game.finished.size() == game.n) end();
        else if (closed) clear();
        else ready();
    }

    private void pass() {
        answered();
        say(party.names[game.turn] + " passe");
        if (game.pass()) clear();
        else ready();
    }

    private void clear() {
        closing = true;
        after(CLOSE_MS, () -> {
            closing = false;
            game.pile.clear();
            ready();
        });
    }

    private void end() {
        closing = ended = true;
        Sounds.play("match");
        after(READ_MS, () -> {
            if (deal < deals) {
                again();
                return;
            }
            int best = game.finished.get(0); // equal points: whoever won the last deal
            for (int i = 0; i < game.n; i++) if (game.points[i] > game.points[best]) best = i;
            finish(party.names[best] + " gagne la partie", "Avec " + game.points[best] + " points en " + deals + (deals > 1 ? " manches." : " manche."), best, "president", game.points);
        });
    }

    @Override
    boolean reading() { return ended; }

    // ---------------------------------------------------------------- the screen

    @Override
    int turn() { return closing ? -1 : game.turn; }

    @Override
    List<Integer> hand(int player) { return new ArrayList<>(game.hands.get(player)); }

    @Override
    String score(int player) { return game.points[player] + (game.points[player] > 1 ? " points" : " point"); }

    @Override
    String waitingTitle(int player) {
        return game.finished.contains(player) ? game.role(player) : closing ? "Regardez la télé" : super.waitingTitle(player);
    }

    private float left(int cards) { return 990 - (190 + (cards - 1) * 118) / 2f; }

    @Override
    void table(Canvas c, float dt) {
        for (int i = 0; i < game.n; i++) {
            String role = game.role(i), note = !role.isEmpty() ? role : game.passed[i] ? "passe" : roles[i].isEmpty() ? score(i) : roles[i];
            table.inRow(c, i, turn(), game.hands.get(i).size(), note, 0, dt);
        }
        look.shadow(c, 640, 716, 700, 40);
        look.block(c, 640, 336, 700, 380, 26, CardTable.FELT);
        if (ended) standings(c);
        else {
            int n = game.pile.size() - (table.inFlight() >= 0 ? 1 : 0);
            for (int k = Math.max(0, n - 2); k < n; k++) group(c, game.pile.get(k), k == n - 1);
            if (game.pile.isEmpty() && turn() >= 0) look.titleFit(c, party.names[turn()] + " ouvre", 990, 548, 60, 640, Look.CREAM, Paint.Align.CENTER);
        }
        look.title(c, "Manche " + deal + " sur " + deals, 1420, 420, 46, Look.CREAM, Paint.Align.LEFT);
        if (game.count > 0 && !ended) look.say(c, game.count == 1 ? "une carte à la fois" : "par " + game.count, 1420, 466, 32, Look.CREAM, Paint.Align.LEFT);
        if (game.upside) {
            look.block(c, 1420, 520, 330, 86, 14, Look.PLAYERS[0]);
            look.title(c, "Révolution", 1585, 580, 50, Look.CREAM, Paint.Align.CENTER);
            look.say(c, "le 3 est le plus fort", 1420, 652, 32, Look.CREAM, Paint.Align.LEFT);
        }
        news(c, 380, 740);
    }

    /** The play before the last one stays behind, higher and in the shade. */
    private void group(Canvas c, List<Integer> cards, boolean top) {
        float x = left(cards.size());
        for (int i = 0; i < cards.size(); i++) table.cards.card(c, cards.get(i), x + i * 118, top ? Y : Y - 26, SIZE, 1);
        if (!top) look.rect(c, x, Y - 26, 190 + (cards.size() - 1) * 118, 26, Look.alpha(Look.INK, .3f));
    }

    private void standings(Canvas c) {
        float h = 340f / game.n;
        for (int k = 0; k < game.n; k++) {
            int p = game.finished.get(k);
            float y = 360 + k * h, base = y + h * .66f, size = Math.min(44, h * .62f);
            look.piece(c, party.pawn(p), 706, y + h * .98f, Math.min(96, h * 1.25f));
            look.titleFit(c, party.names[p], 766, base, size, 230, Look.CREAM, Paint.Align.LEFT);
            look.say(c, game.role(p), 1010, base, Math.min(32, size), k == 0 ? CardTable.GOLD : Look.CREAM, Paint.Align.LEFT);
            look.title(c, String.valueOf(game.points[p]), 1312, base, size, Look.CREAM, Paint.Align.RIGHT);
        }
    }
}
