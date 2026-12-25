package com.ivantrj.glasslauncher;

import java.util.Arrays;

/** A place nobody bought at its price goes to the highest bid, from 10 euros. */
final class Auction {

    static final int FIRST = 10;

    final int square;
    final boolean[] in;
    int price, leader = -1, who;
    private final EstateGame game;

    /** {@code first} speaks first; the player who declined to buy can bid like the others. */
    Auction(EstateGame game, int square, int first) {
        this.game = game;
        this.square = square;
        in = new boolean[game.money.length];
        for (int p = 0; p < in.length; p++) in[p] = !game.out[p];
        who = first;
        if (!canBid(who, FIRST)) pass();
    }

    private boolean canBid(int player, int amount) { return in[player] && game.money[player] >= amount; }

    /** The next price with this raise. */
    int with(int raise) { return leader < 0 ? Math.max(FIRST, raise) : price + raise; }

    boolean canRaise(int raise) { return canBid(who, with(raise)); }

    void raise(int by) {
        price = with(by);
        leader = who;
        next();
    }

    void pass() {
        in[who] = false;
        next();
    }

    /** Skips whoever has passed or cannot follow any more. */
    private void next() {
        for (int i = 0; i < in.length; i++) {
            who = (who + 1) % in.length;
            if (who == leader) return;
            if (canBid(who, with(FIRST))) return;
            in[who] = false;
        }
    }

    boolean over() {
        boolean[] others = Arrays.copyOf(in, in.length);
        if (leader >= 0) others[leader] = false;
        for (boolean o : others) if (o) return false;
        return true;
    }

    void close() {
        if (leader < 0) return;
        game.money[leader] -= price;
        game.property.owner[square] = leader;
    }
}
