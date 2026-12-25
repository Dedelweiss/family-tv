package com.ivantrj.glasslauncher;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/** Klondike solitaire. A card is suit * 13 + rank; suits 1 and 3 are red. Seven columns, then the waste, then the four homes. */
final class Solitaire {

    static final int COLUMNS = 7, WASTE = 7, HOME = 8, DRAW = -1;

    final List<Integer> stock = new ArrayList<>(), waste = new ArrayList<>(); // the top card is the last one
    final List<List<Integer>> columns = new ArrayList<>();
    final int[] hidden = new int[COLUMNS]; // face down, at the back of each column
    final int[] home = new int[4];         // how many cards of each suit are home
    final int each;                        // cards drawn at once
    int moves;

    Solitaire(Random random, int each) {
        this.each = each;
        for (int c = 0; c < 52; c++) stock.add(c);
        Collections.shuffle(stock, random);
        for (int i = 0; i < COLUMNS; i++) {
            List<Integer> col = new ArrayList<>();
            for (int k = 0; k <= i; k++) col.add(stock.remove(stock.size() - 1));
            columns.add(col);
            hidden[i] = i;
        }
    }

    Solitaire(Solitaire o) {
        each = o.each;
        moves = o.moves;
        stock.addAll(o.stock);
        waste.addAll(o.waste);
        for (List<Integer> c : o.columns) columns.add(new ArrayList<>(c));
        System.arraycopy(o.hidden, 0, hidden, 0, COLUMNS);
        System.arraycopy(o.home, 0, home, 0, 4);
    }

    static boolean red(int card) { return card / 13 % 2 == 1; }

    int homeCount() { return home[0] + home[1] + home[2] + home[3]; }

    boolean won() { return homeCount() == 52; }

    /** Nothing left to discover: the rest goes home by itself. */
    boolean open() {
        for (int h : hidden) if (h > 0) return false;
        return stock.isEmpty() && waste.isEmpty();
    }

    // ---------------------------------------------------------------- moves

    /** The n cards on top of a pile, or an empty list when they cannot be taken together. */
    List<Integer> taken(int from, int n) {
        if (from >= HOME) {
            int suit = from - HOME;
            return n == 1 && home[suit] > 0 ? Collections.singletonList(suit * 13 + home[suit] - 1) : Collections.emptyList();
        }
        List<Integer> pile = from == WASTE ? waste : columns.get(from);
        int most = from == WASTE ? Math.min(1, pile.size()) : pile.size() - hidden[from];
        return n < 1 || n > most ? Collections.emptyList() : pile.subList(pile.size() - n, pile.size());
    }

    boolean can(int from, int n, int to) {
        List<Integer> cards = taken(from, n);
        if (cards.isEmpty() || from == to || to == WASTE) return false;
        int card = cards.get(0);
        if (to >= HOME) return n == 1 && from < HOME && card / 13 == to - HOME && home[to - HOME] == card % 13;
        List<Integer> col = columns.get(to);
        if (col.isEmpty()) return card % 13 == 12;
        int last = col.get(col.size() - 1);
        return red(last) != red(card) && last % 13 == card % 13 + 1;
    }

    void move(int from, int n, int to) {
        List<Integer> cards = new ArrayList<>(taken(from, n));
        if (from >= HOME) {
            home[from - HOME]--;
        } else {
            List<Integer> pile = from == WASTE ? waste : columns.get(from);
            pile.subList(pile.size() - n, pile.size()).clear();
            if (from < COLUMNS && hidden[from] == pile.size() && hidden[from] > 0) hidden[from]--;
        }
        if (to >= HOME) home[to - HOME]++;
        else columns.get(to).addAll(cards);
        moves++;
    }

    /** From the stock to the waste, or the waste turned over. */
    boolean draw() {
        if (stock.isEmpty() && waste.isEmpty()) return false;
        if (stock.isEmpty()) {
            Collections.reverse(waste);
            stock.addAll(waste);
            waste.clear();
        } else {
            for (int i = 0; i < each && !stock.isEmpty(); i++) waste.add(stock.remove(stock.size() - 1));
        }
        moves++;
        return true;
    }

    /** Where these cards may go, homes first. */
    List<Integer> places(int from, int n) {
        List<Integer> out = new ArrayList<>();
        for (int to = HOME; to < HOME + 4; to++) if (can(from, n, to)) out.add(to);
        boolean empty = false;
        for (int to = 0; to < COLUMNS; to++) {
            if (!can(from, n, to)) continue;
            boolean free = columns.get(to).isEmpty();
            if (free && (empty || from < COLUMNS && n == columns.get(from).size())) continue; // from one empty place to another
            empty |= free;
            out.add(to);
        }
        return out;
    }
}
