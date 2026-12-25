package com.ivantrj.glasslauncher;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.IntPredicate;

import static com.ivantrj.glasslauncher.EstateBoard.HOTEL;
import static com.ivantrj.glasslauncher.EstateBoard.HOUSE_COST;
import static com.ivantrj.glasslauncher.EstateBoard.SQUARES;

/** The questions of Nos villes: the turn, buying, building, mortgages, exchanges, debts, auctions. */
final class EstateMenus {

    interface Host {
        void ask(Choices c, boolean subMenu, int square);
        void roll();
        void endTurn();
        void settle(Runnable then);
    }

    private static final int CASH_STEP = 10;

    private final EstateGame game;
    private final EstateProperty own;
    private final Host host;

    EstateMenus(EstateGame game, Host host) {
        this.game = game;
        own = game.property;
        this.host = host;
    }

    /** Answers being gathered for one question. */
    private final class Rows {
        final List<String> labels = new ArrayList<>();
        final List<Runnable> actions = new ArrayList<>();
        final int player;

        Rows(int player) { this.player = player; }

        Rows add(boolean when, String label, Runnable action) {
            if (when) {
                labels.add(label);
                actions.add(action);
            }
            return this;
        }

        void ask(String title, String line, boolean subMenu, int square) {
            host.ask(new Choices(title, line, labels.toArray(new String[0]), actions.toArray(new Runnable[0])).by(player), subMenu, square);
        }
    }

    private boolean any(int player, IntPredicate test) {
        for (int i : own.ownedBy(player)) if (test.test(i)) return true;
        return false;
    }

    // ---------------------------------------------------------------- the turn

    void turn() {
        int p = game.turn;
        boolean jailed = game.jail[p] > 0, others = false;
        for (int i = 0; i < EstateBoard.SIZE; i++) others |= own.owner[i] != p && own.canTrade(i);
        new Rows(p).add(true, jailed ? "Tenter un double" : "Lancer les dés", host::roll)
                .add(jailed && game.passes[p] > 0, "Utiliser la carte de sortie", () -> { game.usePass(); turn(); })
                .add(jailed && game.money[p] >= EstateGame.BAIL, "Payer " + EstateGame.BAIL + " € et sortir", () -> { game.payBail(); turn(); })
                .add(any(p, i -> own.canBuild(p, i)), "Construire", () -> build(p))
                .add(others, "Échanger ou acheter à un joueur", this::wanted)
                .add(!own.ownedBy(p).isEmpty(), "Vendre ou hypothéquer", () -> manage(p))
                .ask(game.names[p], jailed ? "En prison : un double vous libère." : "À vous de jouer.", false, game.pos[p]);
    }

    void offer(int at) {
        EstateBoard.Square s = SQUARES[at];
        String detail = s.group < 0 ? "Loyer de 25 à 100 €, selon le nombre de lignes."
                : EstateBoard.CITIES[s.group] + ". Loyer de " + s.rent + " €, " + EstateBoard.rent(at, HOTEL) + " € avec un hôtel.";
        boolean can = game.money[game.turn] >= s.price;
        new Rows(game.turn).add(can, "Acheter pour " + s.price + " €", () -> { Sounds.play("coin"); game.buy(); host.endTurn(); })
                .add(!can && any(game.turn, i -> own.canMortgage(game.turn, i)), "Hypothéquer pour l'acheter", () -> raise(game.turn, () -> offer(at)))
                .add(true, "Mettre aux enchères", () -> { game.offer = -1; auction(at, host::endTurn); })
                .ask(s.name, detail, false, at);
    }

    /** One row for each place that passes the test, then the way back. */
    private void places(int player, String title, String line, IntPredicate test, java.util.function.IntFunction<String> label,
                        IntConsumer action, Runnable back, boolean subMenu) {
        Rows rows = new Rows(player);
        for (int i = 0; i < EstateBoard.SIZE; i++) {
            int at = i;
            rows.add(test.test(i), label.apply(i), () -> action.accept(at));
        }
        rows.add(true, "Retour", back).ask(title, line, subMenu, -1);
    }

    private void build(int p) {
        if (!any(p, i -> own.canBuild(p, i))) {
            turn();
            return;
        }
        places(p, "Construire", "Reste à la banque : " + count(own.housesLeft(), "maison") + ", " + count(own.hotelsLeft(), "hôtel") + ".",
                i -> own.canBuild(p, i),
                i -> SQUARES[i].name + (own.buildings[i] == HOTEL - 1 ? ", hôtel " : ", maison ") + (SQUARES[i].group < 0 ? 0 : HOUSE_COST[SQUARES[i].group]) + " €",
                i -> { Sounds.play("build"); own.build(i); build(p); }, this::turn, true);
    }

    private static String count(int n, String what) { return n + " " + what + (n > 1 ? "s" : ""); }

    private void manage(int p) {
        new Rows(p).add(any(p, i -> own.canMortgage(p, i)), "Hypothéquer", () -> mortgage(p, () -> manage(p)))
                .add(any(p, i -> own.canRedeem(p, i)), "Lever une hypothèque", () -> redeem(p))
                .add(any(p, i -> own.canSellBuilding(p, i)), "Vendre un bâtiment", () -> sell(p, () -> manage(p)))
                .add(true, "Retour", this::turn)
                .ask("Vos biens", "Un lieu hypothéqué ne rapporte plus de loyer.", true, -1);
    }

    private void mortgage(int p, Runnable back) {
        places(p, "Hypothéquer", "La banque avance la moitié du prix.", i -> own.canMortgage(p, i),
                i -> SQUARES[i].name + ", recevoir " + SQUARES[i].price / 2 + " €", i -> { own.mortgage(i); back.run(); }, back, false);
    }

    private void redeem(int p) {
        places(p, "Lever une hypothèque", "La somme avancée, plus 10 %.", i -> own.canRedeem(p, i),
                i -> SQUARES[i].name + ", payer " + own.redeemCost(i) + " €", i -> { own.redeem(i); manage(p); }, () -> manage(p), true);
    }

    private void sell(int p, Runnable back) {
        places(p, "Vendre un bâtiment", "La banque reprend à moitié prix.", i -> own.canSellBuilding(p, i),
                i -> SQUARES[i].name + (own.buildings[i] == HOTEL ? ", l'hôtel" : ", une maison"), i -> { own.sellBuilding(i); back.run(); }, back, false);
    }

    // ---------------------------------------------------------------- debts

    void debt(Runnable then) {
        game.settle();
        if (game.debts.isEmpty()) {
            host.settle(then);
            return;
        }
        EstateGame.Debt d = game.debts.peek();
        int p = d.from;
        Runnable back = () -> debt(then);
        boolean mortgage = any(p, i -> own.canMortgage(p, i)), sell = any(p, i -> own.canSellBuilding(p, i));
        String to = d.to == EstateGame.BANK ? "à la banque" : "à " + game.names[d.to];
        new Rows(p).add(mortgage, "Hypothéquer", () -> mortgage(p, back))
                .add(sell, "Vendre un bâtiment", () -> sell(p, back))
                .add(mortgage || sell, "Choisir pour moi", () -> {
                    while (game.money[p] < d.amount && own.raiseCash(p)) { }
                    debt(then);
                })
                .add(!mortgage && !sell, "Faire faillite", () -> { game.bankrupt(); host.settle(then); })
                .ask(game.names[p] + " doit " + d.amount + " €", "À payer " + to + ". Il manque " + (d.amount - game.money[p]) + " €.", false, -1);
    }

    private void raise(int p, Runnable back) { mortgage(p, back); }

    // ---------------------------------------------------------------- auctions

    void auction(int at, Runnable then) { bid(new Auction(game, at, (game.turn) % game.money.length), then); }

    private void bid(Auction a, Runnable then) {
        String name = SQUARES[a.square].name;
        if (a.over()) {
            a.close();
            String result = a.leader < 0 ? "Personne n'en veut : le lieu reste à la banque." : game.names[a.leader] + " l'emporte pour " + a.price + " €.";
            new Rows(a.leader < 0 ? game.turn : a.leader).add(true, "Continuer", then).ask(name, result, false, a.square);
            return;
        }
        Rows rows = new Rows(a.who);
        for (int raise : new int[] {10, 50, 100}) {
            rows.add(a.canRaise(raise), "Enchérir à " + a.with(raise) + " €", () -> { a.raise(raise); bid(a, then); });
        }
        String line = game.names[a.who] + ", à vous. " + (a.leader < 0 ? "Première mise : 10 €." : game.names[a.leader] + " mène à " + a.price + " €.");
        rows.add(true, "Abandonner", () -> { a.pass(); bid(a, then); }).ask("Enchères : " + name, line, false, a.square);
    }

    // ---------------------------------------------------------------- exchanges

    private void wanted() {
        int p = game.turn;
        places(p, "Que voulez-vous ?", "Une ville où il y a des bâtiments ne s'échange pas.", i -> own.owner[i] != p && own.canTrade(i),
                i -> own.owner[i] < 0 ? "" : SQUARES[i].name + " (" + game.names[own.owner[i]] + ")", this::given, this::turn, true);
    }

    private void given(int at) {
        int p = game.turn;
        Rows rows = new Rows(p).add(true, "Seulement de l'argent", () -> cash(at, -1, SQUARES[at].price));
        for (int i : own.ownedBy(p)) rows.add(own.canTrade(i), SQUARES[i].name, () -> cash(at, i, 0));
        rows.add(true, "Retour", this::wanted).ask(SQUARES[at].name, "Que donnez-vous en échange ?", true, at);
    }

    /** Negative cash is asked from the other player. */
    private void cash(int at, int swap, int asked) {
        int p = game.turn, seller = own.owner[at];
        int cash = Math.max(swap < 0 ? 0 : -game.money[seller], Math.min(game.money[p], asked)) / CASH_STEP * CASH_STEP;
        String label = cash >= 0 ? "Donner " + cash + " €" : "Demander " + -cash + " €";
        Choices c = new Choices(SQUARES[at].name, (swap < 0 ? "" : "Contre " + SQUARES[swap].name + ". ") + "Gauche et droite pour changer la somme.",
                new String[] {label, "Retour"}, () -> propose(at, swap, cash), () -> given(at)).by(p);
        c.sideways = way -> cash(at, swap, cash + way * CASH_STEP);
        host.ask(c, true, at);
    }

    private void propose(int at, int swap, int cash) {
        int p = game.turn, seller = own.owner[at];
        String gives = swap < 0 ? "" : "« " + SQUARES[swap].name + " »";
        if (cash > 0) gives += (gives.isEmpty() ? "" : " et ") + cash + " €";
        String line = game.names[p] + " vous donne " + (gives.isEmpty() ? "rien" : gives) + " contre « " + SQUARES[at].name + " »"
                + (cash < 0 ? " et vous demande " + -cash + " €." : ".");
        new Rows(seller).add(true, "Accepter", () -> { own.trade(p, at, swap, cash); turn(); })
                .add(true, "Refuser", this::turn).ask(game.names[seller] + ", d'accord ?", line, false, at);
    }
}
