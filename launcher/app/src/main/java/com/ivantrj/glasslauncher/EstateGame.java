package com.ivantrj.glasslauncher;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;
import java.util.Random;

import static com.ivantrj.glasslauncher.EstateBoard.HOTEL;
import static com.ivantrj.glasslauncher.EstateBoard.JAIL;
import static com.ivantrj.glasslauncher.EstateBoard.SIZE;
import static com.ivantrj.glasslauncher.EstateBoard.SQUARES;

/**
 * The rules of Nos villes, for two to six, without drawing: Hasbro's 2021 leaflet on a board
 * of 28 squares. The screen calls roll(), walks the pawn, then land(). Anything to pay goes
 * through owe(): when the cash is short a {@link Debt} waits, and the player sells buildings
 * and mortgages (EstateProperty) until settle(), or gives up with bankrupt().
 */
final class EstateGame {

    static final int FIRST_MONEY = 1500, SALARY = 200, BAIL = 50, BANK = -1;

    static final class Debt {
        final int from, to, amount;

        Debt(int from, int to, int amount) {
            this.from = from;
            this.to = to;
            this.amount = amount;
        }
    }

    final String[] names;
    final int[] ruined;                   // 1 for the first to go bankrupt, and so on
    final int[] money, pos, jail, passes; // jail: tries left, 0 when free; passes: cards that open the prison
    final boolean[] out;
    final EstateProperty property;
    final int limit;                      // rounds, 0 for none
    int turn, round = 1, doubles;
    boolean again;
    int offer = -1;                       // the square the player may buy now
    int goTo = -1;                        // where the card sends the player
    final Deque<Debt> debts = new ArrayDeque<>();
    final Deque<Integer> toAuction = new ArrayDeque<>(); // what a bankrupt player leaves to the bank
    private final Random random;
    private final List<EstateBoard.Card> deck = new ArrayList<>();

    EstateGame(String[] names, int limit, Random random) {
        int players = names.length;
        this.names = names;
        money = new int[players];
        Arrays.fill(money, FIRST_MONEY);
        pos = new int[players];
        jail = new int[players];
        passes = new int[players];
        ruined = new int[players];
        out = new boolean[players];
        property = new EstateProperty(this);
        this.limit = limit;
        this.random = random;
    }

    // ---------------------------------------------------------------- moving

    /** True when the pawn moves; otherwise the player is, or stays, in prison. */
    boolean roll(int a, int b) {
        offer = goTo = -1;
        again = false;
        if (jail[turn] > 0) {
            if (a == b) jail[turn] = 0; // out, but no second roll
            else if (--jail[turn] > 0) return false;
            else owe(turn, BANK, BAIL);
        } else if (a == b) {
            if (++doubles == 3) {
                arrest();
                return false;
            }
            again = true;
        }
        travel((pos[turn] + a + b) % SIZE);
        return true;
    }

    boolean payBail() {
        if (jail[turn] == 0 || money[turn] < BAIL) return false;
        money[turn] -= BAIL;
        jail[turn] = 0;
        return true;
    }

    boolean usePass() {
        if (jail[turn] == 0 || passes[turn] == 0) return false;
        passes[turn]--;
        jail[turn] = 0;
        return true;
    }

    /** Always forwards: going past the start pays. */
    void travel(int square) {
        if (square <= pos[turn]) money[turn] += SALARY;
        pos[turn] = square;
        goTo = -1;
    }

    private void arrest() {
        pos[turn] = JAIL;
        jail[turn] = 3;
        again = false;
    }

    /** Applies the square; the text says what happened, empty when nothing did. */
    String land() {
        int at = pos[turn];
        EstateBoard.Square s = SQUARES[at];
        switch (s.kind) {
            case LAND:
            case LINE:
                int to = property.owner[at];
                if (to == turn) return "";
                if (to == BANK) {
                    offer = at;
                    return "";
                }
                if (property.mortgaged[at]) return s.name + " est hypothéqué : rien à payer.";
                int rent = property.rent(at);
                owe(turn, to, rent);
                return "Loyer de " + rent + " € pour " + names[to] + ".";
            case TAX:
                owe(turn, BANK, s.price);
                return "Vous payez " + s.price + " €.";
            case POLICE:
                arrest();
                return "Direction la prison, sans passer par le départ.";
            case CARD: return draw();
            default: return "";
        }
    }

    private String draw() {
        if (deck.isEmpty()) {
            deck.addAll(Arrays.asList(EstateBoard.CARDS));
            int held = 0;
            for (int p : passes) held += p;
            for (int i = 0; i < deck.size() && held > 0; ) { // a pass someone keeps is not in the pile
                if (deck.get(i).pass) {
                    deck.remove(i);
                    held--;
                } else {
                    i++;
                }
            }
        }
        return apply(deck.remove(random.nextInt(deck.size())));
    }

    String apply(EstateBoard.Card card) {
        if (card.money > 0) money[turn] += card.money;
        int due = -Math.min(0, card.money);
        for (int i = 0; i < SIZE; i++) {
            if (property.owner[i] != turn || property.buildings[i] == 0) continue;
            due += property.buildings[i] == HOTEL ? card.perHotel : property.buildings[i] * card.perHouse;
        }
        if (due > 0) owe(turn, BANK, due);
        for (int p = 0; p < money.length && card.each > 0; p++) if (p != turn && !out[p]) owe(p, turn, card.each);
        if (card.goTo >= 0) goTo = card.goTo;
        if (card.jail) arrest();
        if (card.pass) passes[turn]++;
        return card.text;
    }

    void buy() {
        if (offer < 0 || money[turn] < SQUARES[offer].price) return;
        money[turn] -= SQUARES[offer].price;
        property.owner[offer] = turn;
        offer = -1;
    }

    // ---------------------------------------------------------------- paying

    private void owe(int from, int to, int amount) {
        debts.add(new Debt(from, to, amount));
        settle();
    }

    /** Pays whatever can be paid, in order; stops at the first debt that needs more cash. */
    void settle() {
        while (!debts.isEmpty()) {
            Debt d = debts.peek();
            if (out[d.from] || d.to != BANK && out[d.to]) {
                debts.remove();
                continue;
            }
            if (money[d.from] < d.amount) return;
            money[d.from] -= d.amount;
            if (d.to != BANK) money[d.to] += d.amount;
            debts.remove();
        }
    }

    /** Everything goes to the creditor; owed to the bank, the places are auctioned. */
    void bankrupt() {
        Debt d = debts.remove();
        property.sellAllBuildings(d.from);
        out[d.from] = true;
        ruined[d.from] = money.length - alive();
        jail[d.from] = 0;
        if (d.from == turn) {
            again = false;
            offer = goTo = -1;
        }
        if (d.to != BANK) {
            money[d.to] += money[d.from];
            passes[d.to] += passes[d.from];
        }
        money[d.from] = passes[d.from] = 0;
        for (int i = 0; i < SIZE; i++) {
            if (property.owner[i] != d.from) continue;
            property.owner[i] = d.to;
            if (d.to == BANK) {
                property.mortgaged[i] = false;
                if (alive() > 1) toAuction.add(i);
            } else if (property.mortgaged[i]) {
                money[d.to] -= Math.min(money[d.to], property.interest(i));
            }
        }
        settle();
    }

    int worth(int player) {
        int sum = money[player];
        for (int i = 0; i < SIZE; i++) if (property.owner[i] == player) sum += property.value(i);
        return sum;
    }

    // ---------------------------------------------------------------- turns

    void next() {
        if (again && !out[turn]) return;
        doubles = 0;
        again = false;
        if (alive() == 0) return;
        do {
            turn = (turn + 1) % money.length;
            if (turn == 0) round++;
        } while (out[turn]);
    }

    int alive() {
        int n = 0;
        for (boolean o : out) if (!o) n++;
        return n;
    }

    boolean over() { return alive() <= 1 || limit > 0 && round > limit; }

    /** To compare players at the end: fortunes, below them the bankrupt, the last one first. */
    int[] standing() {
        int[] v = new int[money.length];
        for (int p = 0; p < v.length; p++) v[p] = out[p] ? ruined[p] : 100 + worth(p);
        return v;
    }

    int winner() {
        int best = -1;
        for (int p = 0; p < money.length; p++) if (!out[p] && (best < 0 || worth(p) > worth(best))) best = p;
        return best;
    }
}
