package com.ivantrj.glasslauncher;

/** What seven cards are worth. A card is suit * 13 + rank, the ace being rank 0, as everywhere in the games. */
final class PokerHands {

    static final int HIGH = 0, PAIR = 1, TWO_PAIRS = 2, THREE = 3, STRAIGHT = 4, FLUSH = 5, FULL = 6, FOUR = 7, STRAIGHT_FLUSH = 8;

    private PokerHands() {}

    /** From 2 to 14: the ace is the highest. */
    static int value(int card) { return card % 13 == 0 ? 14 : card % 13 + 1; }

    /** The best five of the first {@code n} cards: the kind of hand, then what separates two of the same kind. */
    static int score(int[] cards, int n) {
        int[] count = new int[15], suits = new int[4];
        int all = 0;
        for (int i = 0; i < n; i++) {
            int v = value(cards[i]);
            count[v]++;
            suits[cards[i] / 13] |= 1 << v;
            all |= 1 << v;
        }
        int flush = 0;
        for (int s : suits) if (Integer.bitCount(s) >= 5) flush = s;
        if (straight(flush) > 0) return pack(STRAIGHT_FLUSH, straight(flush));
        int four = best(count, 4, 0), three = best(count, 3, 0), pair = best(count, 2, three), second = best(count, 2, pair);
        if (four > 0) return pack(FOUR, four, top(all, four, 0));
        if (three > 0 && pair > 0) return pack(FULL, three, pair);
        if (flush > 0) return pack(FLUSH, five(flush));
        if (straight(all) > 0) return pack(STRAIGHT, straight(all));
        if (three > 0) return pack(THREE, three, top(all, three, 0), top(all, three, top(all, three, 0)));
        if (pair > 0 && second > 0) return pack(TWO_PAIRS, pair, second, top(all, pair, second));
        if (pair > 0) {
            int left = all & ~(1 << pair), a = top(left, 0, 0), b = top(left, a, 0);
            return pack(PAIR, pair, a, b, top(left, a, b));
        }
        return pack(HIGH, five(all));
    }

    private static int pack(int kind, int... values) {
        int s = kind;
        for (int i = 0; i < 5; i++) s = s << 4 | (i < values.length ? values[i] : 0);
        return s;
    }

    /** The highest value held at least {@code times}, other than {@code not}. */
    private static int best(int[] count, int times, int not) {
        for (int v = 14; v > 1; v--) if (count[v] >= times && v != not) return v;
        return 0;
    }

    private static int top(int mask, int not, int nor) {
        for (int v = 14; v > 1; v--) if ((mask >> v & 1) == 1 && v != not && v != nor) return v;
        return 0;
    }

    private static int[] five(int mask) {
        int[] out = new int[5];
        for (int v = 14, i = 0; v > 1 && i < 5; v--) if ((mask >> v & 1) == 1) out[i++] = v;
        return out;
    }

    /** The highest card of a straight, or 0; the ace also begins one. */
    private static int straight(int mask) {
        if ((mask >> 14 & 1) == 1) mask |= 2;
        for (int v = 14; v > 4; v--) if ((mask >> v - 4 & 31) == 31) return v;
        return 0;
    }

    /** Which of these cards make the hand. */
    static boolean[] used(int[] cards) {
        int n = cards.length, all = score(cards, n), five[] = new int[5];
        for (int mask = 0; mask < 1 << n; mask++) {
            if (Integer.bitCount(mask) != Math.min(5, n)) continue;
            int k = 0;
            for (int i = 0; i < n; i++) if ((mask >> i & 1) == 1) five[k++] = cards[i];
            if (score(five, k) != all) continue;
            boolean[] used = new boolean[n];
            for (int i = 0; i < n; i++) used[i] = (mask >> i & 1) == 1;
            return used;
        }
        return new boolean[n];
    }

    static int kind(int score) { return score >> 20; }

    static String name(int score) {
        int a = score >> 16 & 15, b = score >> 12 & 15;
        switch (kind(score)) {
            case PAIR: return "paire " + of(a);
            case TWO_PAIRS: return "deux paires, " + many(a) + " et " + many(b);
            case THREE: return "brelan " + of(a);
            case STRAIGHT: return "suite " + upTo(a);
            case FLUSH: return "couleur " + upTo(a);
            case FULL: return "full aux " + many(a) + " par les " + many(b);
            case FOUR: return "carré " + of(a);
            case STRAIGHT_FLUSH: return a == 14 ? "quinte flush royale" : "quinte flush " + upTo(a);
            default: return "carte haute, " + (a == 12 ? "la dame" : a == 14 ? "l'as" : "le " + one(a));
        }
    }

    private static String one(int v) { return v == 14 ? "as" : v == 13 ? "roi" : v == 12 ? "dame" : v == 11 ? "valet" : String.valueOf(v); }

    private static String many(int v) { return v > 10 && v < 14 ? one(v) + "s" : one(v); }

    private static String of(int v) { return v == 14 ? "d'as" : "de " + many(v); }

    private static String upTo(int v) { return v == 14 ? "à l'as" : v == 12 ? "à la dame" : "au " + one(v); }
}
