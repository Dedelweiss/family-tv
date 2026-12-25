package com.ivantrj.glasslauncher;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static com.ivantrj.glasslauncher.EstateBoard.HOTEL;
import static com.ivantrj.glasslauncher.EstateBoard.HOUSE_COST;
import static com.ivantrj.glasslauncher.EstateBoard.SIZE;
import static com.ivantrj.glasslauncher.EstateBoard.SQUARES;
import static com.ivantrj.glasslauncher.EstateGame.BANK;

/** Who owns what in Nos villes: rents, houses and hotels, mortgages and exchanges. */
final class EstateProperty {

    final int[] owner = new int[SIZE], buildings = new int[SIZE]; // 5 buildings stand for a hotel
    final boolean[] mortgaged = new boolean[SIZE];
    private final EstateGame game;

    EstateProperty(EstateGame game) {
        this.game = game;
        Arrays.fill(owner, BANK);
    }

    private static boolean sameCity(int a, int b) { return SQUARES[a].group >= 0 && SQUARES[a].group == SQUARES[b].group; }

    boolean ownsCity(int player, int square) {
        for (int i = 0; i < SIZE; i++) if (sameCity(i, square) && owner[i] != player) return false;
        return SQUARES[square].group >= 0;
    }

    int rent(int at) {
        if (SQUARES[at].kind == EstateBoard.Kind.LINE) {
            int lines = 0;
            for (int i = 0; i < SIZE; i++) if (SQUARES[i].kind == EstateBoard.Kind.LINE && owner[i] == owner[at]) lines++;
            return EstateBoard.LINE_RENT[lines - 1];
        }
        int rent = EstateBoard.rent(at, buildings[at]);
        return buildings[at] == 0 && ownsCity(owner[at], at) ? rent * 2 : rent;
    }

    List<Integer> ownedBy(int player) {
        List<Integer> out = new ArrayList<>();
        for (int i = 0; i < SIZE; i++) if (owner[i] == player) out.add(i);
        return out;
    }

    int value(int at) {
        int built = SQUARES[at].group < 0 ? 0 : buildings[at] * HOUSE_COST[SQUARES[at].group];
        return (mortgaged[at] ? SQUARES[at].price / 2 : SQUARES[at].price) + built;
    }

    // ---------------------------------------------------------------- buildings

    int housesLeft() {
        int n = EstateBoard.HOUSES;
        for (int b : buildings) if (b < HOTEL) n -= b;
        return n;
    }

    int hotelsLeft() {
        int n = EstateBoard.HOTELS;
        for (int b : buildings) if (b == HOTEL) n--;
        return n;
    }

    /** The whole city, nothing mortgaged in it, built evenly, and a building left at the bank. */
    boolean canBuild(int player, int at) {
        if (owner[at] != player || !ownsCity(player, at) || buildings[at] == HOTEL) return false;
        if (game.money[player] < HOUSE_COST[SQUARES[at].group]) return false;
        if (buildings[at] == HOTEL - 1 ? hotelsLeft() == 0 : housesLeft() == 0) return false;
        for (int i = 0; i < SIZE; i++) if (sameCity(i, at) && (mortgaged[i] || buildings[i] < buildings[at])) return false;
        return true;
    }

    void build(int at) {
        game.money[owner[at]] -= HOUSE_COST[SQUARES[at].group];
        buildings[at]++;
    }

    /** Evenly too, and a hotel needs four houses at the bank to be exchanged for. */
    boolean canSellBuilding(int player, int at) {
        if (owner[at] != player || buildings[at] == 0) return false;
        for (int i = 0; i < SIZE; i++) if (sameCity(i, at) && buildings[i] > buildings[at]) return false;
        return true;
    }

    void sellBuilding(int at) {
        int left = buildings[at] == HOTEL ? Math.min(HOTEL - 1, housesLeft()) : buildings[at] - 1;
        game.money[owner[at]] += (buildings[at] - left) * HOUSE_COST[SQUARES[at].group] / 2;
        buildings[at] = left;
    }

    void sellAllBuildings(int player) {
        for (int i = 0; i < SIZE; i++) {
            if (owner[i] != player || buildings[i] == 0) continue;
            game.money[player] += buildings[i] * HOUSE_COST[SQUARES[i].group] / 2;
            buildings[i] = 0;
        }
    }

    private boolean cityBuilt(int at) {
        for (int i = 0; i < SIZE; i++) if (sameCity(i, at) && buildings[i] > 0) return true;
        return false;
    }

    // ---------------------------------------------------------------- mortgages

    int interest(int at) { return (SQUARES[at].price / 2 + 9) / 10; }

    int redeemCost(int at) { return SQUARES[at].price / 2 + interest(at); }

    boolean canMortgage(int player, int at) { return owner[at] == player && !mortgaged[at] && !cityBuilt(at); }

    void mortgage(int at) {
        mortgaged[at] = true;
        game.money[owner[at]] += SQUARES[at].price / 2;
    }

    boolean canRedeem(int player, int at) { return owner[at] == player && mortgaged[at] && game.money[player] >= redeemCost(at); }

    void redeem(int at) {
        game.money[owner[at]] -= redeemCost(at);
        mortgaged[at] = false;
    }

    /** One step towards paying a debt, the least painful first; false when nothing is left. */
    boolean raiseCash(int player) {
        int best = -1;
        for (int i = 0; i < SIZE; i++) if (canMortgage(player, i) && !ownsCity(player, i) && (best < 0 || SQUARES[i].price < SQUARES[best].price)) best = i;
        for (int i = 0; i < SIZE && best < 0; i++) if (canMortgage(player, i)) best = i;
        if (best >= 0) {
            mortgage(best);
            return true;
        }
        for (int i = 0; i < SIZE; i++) {
            if (!canSellBuilding(player, i)) continue;
            sellBuilding(i);
            return true;
        }
        return false;
    }

    // ---------------------------------------------------------------- exchanges

    /** Nothing in a city that has buildings can change hands. */
    boolean canTrade(int at) { return owner[at] != BANK && !cityBuilt(at); }

    /**
     * {@code buyer} takes {@code at} and gives {@code swap} (or -1) and cash; negative cash
     * is asked from the other side. Mortgaged places stay so, against 10 % to the bank.
     */
    boolean trade(int buyer, int at, int swap, int cash) {
        int seller = owner[at];
        int buyerPays = cash + (mortgaged[at] ? interest(at) : 0);
        int sellerPays = -cash + (swap >= 0 && mortgaged[swap] ? interest(swap) : 0);
        if (game.money[buyer] < buyerPays || game.money[seller] < sellerPays) return false;
        game.money[buyer] -= buyerPays;
        game.money[seller] -= sellerPays;
        owner[at] = buyer;
        if (swap >= 0) owner[swap] = seller;
        return true;
    }
}
