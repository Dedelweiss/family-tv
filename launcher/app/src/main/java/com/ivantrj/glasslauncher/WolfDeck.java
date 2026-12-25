package com.ivantrj.glasslauncher;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Random;

import static com.ivantrj.glasslauncher.WolfRole.*;

/** Which cards are in the game: the two usual sets, or one's own; villagers fill what is left. */
final class WolfDeck {

    static final int MIN = 4, MAX = 12;
    private static final WolfRole[] BASE = {SEER, WITCH, HUNTER, CUPID, GIRL};
    private static final WolfRole[] MORE = {SEER, WITCH, SAVIOUR, HUNTER, FOX, ELDER, CUPID, RAVEN, BEAR, FOOL};

    final int players;
    final EnumSet<WolfRole> cards = EnumSet.noneOf(WolfRole.class); // without the plain wolves and villagers
    int wolves; // all of them, the special ones included

    WolfDeck(int players) {
        this.players = players;
        preset(false);
    }

    /** One wolf up to six players, two up to eleven, then three. */
    static int usualWolves(int players) { return players < 7 ? 1 : players < 12 ? 2 : 3; }

    void preset(boolean advanced) {
        cards.clear();
        wolves = usualWolves(players);
        int room = players - wolves - (players < 6 ? 1 : 2); // some plain villagers, or nobody can hide
        for (WolfRole r : advanced ? MORE : BASE) if (room-- > 0) cards.add(r);
        if (advanced && wolves > 1) cards.add(wolves > 2 ? FATHER : BIG_WOLF);
    }

    void toggle(WolfRole r) {
        if (!cards.remove(r)) cards.add(r);
        wolves = Math.max(wolves, Math.max(1, special()));
    }

    void addWolves(int by) { wolves = Math.max(Math.max(1, special()), Math.min((players - 1) / 2, wolves + by)); }

    private int special() {
        int n = 0;
        for (WolfRole r : cards) if (r.wolf()) n++;
        return n;
    }

    int plainWolves() { return wolves - special(); }

    /** Negative when there are more cards than players. */
    int villagers() { return players - plainWolves() - cards.size(); }

    boolean ready() { return villagers() >= 0 && plainWolves() >= 0 && 2 * wolves < players; }

    /** Shuffled: one for each player, then the two that stay on the table for the thief. */
    List<WolfRole> deal(Random random) {
        List<WolfRole> all = new ArrayList<>(cards);
        for (int i = 0; i < plainWolves(); i++) all.add(WOLF);
        for (int i = villagers() + (cards.contains(THIEF) ? 2 : 0); i > 0; i--) all.add(VILLAGER);
        List<WolfRole> dealt = all.subList(0, players);
        // Somebody must be the thief, and at least one wolf must sit at the table
        do Collections.shuffle(all, random); while (cards.contains(THIEF) && !dealt.contains(THIEF) || dealt.stream().noneMatch(WolfRole::wolf));
        return all;
    }

    String write() {
        StringBuilder s = new StringBuilder().append(wolves);
        for (WolfRole r : cards) s.append(' ').append(r.name());
        return s.toString();
    }

    /** The cards of the last game; left as they are when the text makes no sense for this many players. */
    void read(String saved) {
        WolfDeck d = new WolfDeck(players);
        d.cards.clear();
        try {
            String[] p = saved.split(" ");
            for (int i = 1; i < p.length; i++) d.cards.add(WolfRole.valueOf(p[i]));
            d.wolves = Integer.parseInt(p[0]);
        } catch (IllegalArgumentException e) {
            return;
        }
        if (!d.ready() || d.cards.contains(WOLF) || d.cards.contains(VILLAGER)) return;
        cards.clear();
        cards.addAll(d.cards);
        wolves = d.wolves;
    }
}
