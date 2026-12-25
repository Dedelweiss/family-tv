package com.ivantrj.glasslauncher;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import static com.ivantrj.glasslauncher.WolfRole.*;

/** Who has which card, who is alive, and what a death sets off. No turns here: that is WolfGame. */
class WolfTable {

    enum Cause { WOLVES, POISON, RUST, LOVE, VOTE, SHOT }

    enum Winner { VILLAGE, WOLVES, LOVERS, WHITE, PIPER, ANGEL, NOBODY }

    static final class Death {
        final int player;
        final Cause cause;       // null when nobody died: somebody was saved, or became a wolf
        final List<Integer> by;  // who did it
        final String scene, when;

        Death(int player, Cause cause, List<Integer> by, String scene, String when) {
            this.player = player;
            this.cause = cause;
            this.by = by;
            this.scene = scene;
            this.when = when;
        }
    }

    static final int NOBODY = -1, WAITING = -9;
    private static final String[] TRIALS = {"pyre", "guillotine", "catapult"};

    final String[] names;
    final WolfRole[] role;
    final List<WolfRole> centre; // the two cards left for the thief
    final boolean[] alive, bitten, charmed; // bitten: became a wolf during the game
    final int[] lovers = {NOBODY, NOBODY};
    int captain = NOBODY, model = NOBODY, sick = NOBODY; // sick: the wolf hurt by the rusty sword
    boolean causesShown;                                 // at night: otherwise wolves, potion and rusty sword look the same
    boolean powersLost, wolfDied, foolShown, angelOpen, angelWon;
    boolean captainGone;                                 // nobody can be captain any more
    int night, day, betrayed = NOBODY;                   // betrayed: by the white wolf
    final List<Death> tale = new ArrayList<>();          // everything that happened, for the end
    List<Death> news = new ArrayList<>();                // what the storyteller has to announce
    final List<Integer> hunters = new ArrayList<>();     // who may still shoot
    int fallenCaptain = NOBODY;

    final int[] votes;                                   // of a group: a player, or WAITING
    int marked = NOBODY;                                 // by the raven
    int[] ballots = {};      // the last vote, for all to see
    int ballotCaptain = NOBODY, ballotMark = NOBODY;

    WolfTable(String[] names, List<WolfRole> dealt) {
        int n = names.length;
        this.names = names;
        role = dealt.subList(0, n).toArray(new WolfRole[0]);
        centre = new ArrayList<>(dealt.subList(n, dealt.size()));
        alive = new boolean[n];
        Arrays.fill(alive, true);
        bitten = new boolean[n];
        votes = new int[n];
        charmed = new boolean[n];
        angelOpen = Arrays.asList(role).contains(ANGEL);
    }

    int size() { return names.length; }

    boolean wolf(int p) { return role[p].wolf() || bitten[p]; }

    int holder(WolfRole r) {
        for (int p = 0; p < size(); p++) if (alive[p] && role[p] == r) return p;
        return NOBODY;
    }

    List<Integer> living() {
        List<Integer> out = new ArrayList<>();
        for (int p = 0; p < size(); p++) if (alive[p]) out.add(p);
        return out;
    }

    List<Integer> wolves() {
        List<Integer> out = living();
        out.removeIf(p -> !wolf(p));
        return out;
    }

    List<Integer> prey() {
        List<Integer> out = living();
        out.removeIf(this::wolf);
        return out;
    }

    /** The next living player that way round the table: 1 is to the left, -1 to the right. */
    int neighbour(int p, int way) {
        int at = p;
        do at = Math.floorMod(at + way, size()); while (!alive[at] && at != p);
        return at;
    }

    boolean lover(int p) { return lovers[1] >= 0 && (p == lovers[0] || p == lovers[1]); } // not while Cupid is choosing

    int beloved(int p) { return p == lovers[0] ? lovers[1] : lovers[0]; }

    private boolean loner(int p) { return role[p].solitary() && !(role[p] == PIPER && bitten[p]); }

    /** A wolf and a villager in love are on nobody's side but their own. */
    boolean forbiddenLove() {
        if (lovers[1] < 0) return false;
        return wolf(lovers[0]) != wolf(lovers[1]) || loner(lovers[0]) || loner(lovers[1]);
    }

    /** The bear growls beside a wolf, and all the time once its master is one. */
    boolean growls() {
        int b = powersLost ? NOBODY : holder(BEAR);
        return b >= 0 && (wolf(b) || wolf(neighbour(b, 1)) || wolf(neighbour(b, -1)));
    }

    // ---------------------------------------------------------------- deaths

    void kill(int p, Cause cause) {
        if (p < 0 || !alive[p]) return;
        alive[p] = false;
        Death d = new Death(p, cause, authors(p, cause), cause == Cause.VOTE ? TRIALS[(day + size()) % TRIALS.length] : cause.name().toLowerCase(Locale.ROOT), when(cause));
        news.add(d);
        tale.add(d);
        if (role[p] == ANGEL && angelOpen && (cause == Cause.VOTE || cause == Cause.WOLVES || cause == Cause.POISON)) angelWon = true;
        if (wolf(p) || role[p] == CHILD) wolfDied = true;
        if (role[p] == HUNTER && !powersLost) hunters.add(p);
        if (role[p] == KNIGHT && cause == Cause.WOLVES && !powersLost) sick = firstWolfFrom(p);
        if (role[p] == ELDER && cause != Cause.WOLVES && cause != Cause.LOVE) powersLost = true;
        if (p == captain) {
            captain = NOBODY;
            fallenCaptain = p;
        }
        if (p == model) {
            int child = holder(CHILD);
            if (child >= 0) {
                bitten[child] = true;
                tale.add(new Death(child, null, Collections.singletonList(p), "child", when(cause)));
            }
        }
        if (lover(p)) kill(beloved(p), Cause.LOVE);
    }

    /** A broken heart belongs to the moment of the death that broke it. */
    private String when(Cause cause) {
        if (cause == Cause.LOVE && !tale.isEmpty()) return tale.get(tale.size() - 1).when;
        return cause == Cause.VOTE || cause == Cause.SHOT ? "Jour " + Math.max(1, day) : "Nuit " + night;
    }

    private List<Integer> authors(int p, Cause cause) {
        switch (cause) {
            case POISON: return dealt(WITCH);
            case RUST: return dealt(KNIGHT);
            case SHOT: return dealt(HUNTER);
            case LOVE: return Collections.singletonList(beloved(p));
            case WOLVES: if (p == betrayed) return dealt(WHITE); break;
            default: break;
        }
        List<Integer> out = new ArrayList<>();
        for (int q = 0; q < size(); q++) {
            boolean tonight = false;
            for (Death d : news) tonight |= d.player == q; // it still hunted before it died
            if (cause == Cause.VOTE ? q < ballots.length && ballots[q] == p : q != p && wolf(q) && (alive[q] || tonight)) out.add(q);
        }
        return out;
    }

    /** Who had that card, alive or not. */
    private List<Integer> dealt(WolfRole r) {
        for (int p = 0; p < size(); p++) if (role[p] == r) return Collections.singletonList(p);
        return new ArrayList<>();
    }

    /** Something of the night that nobody saw. */
    void note(int p, String scene, WolfRole by) { tale.add(new Death(p, null, dealt(by), scene, "Nuit " + night)); }

    static List<Integer> yes() { return new ArrayList<>(Collections.singletonList(WolfGame.YES)); }

    static List<Integer> orNone(List<Integer> list) {
        list.add(WolfGame.NONE);
        return list;
    }

    /** In the order of the table, each with the heart it breaks: the order of the night would tell who did it. */
    void mixNews() {
        List<List<Death>> told = new ArrayList<>();
        for (Death d : news) {
            if (d.cause != Cause.LOVE || told.isEmpty()) told.add(new ArrayList<>());
            told.get(told.size() - 1).add(d);
        }
        told.sort((a, b) -> a.get(0).player - b.get(0).player);
        news = new ArrayList<>();
        for (List<Death> t : told) news.addAll(t);
    }

    private int firstWolfFrom(int p) {
        for (int i = 1; i < size(); i++) {
            int q = (p + i) % size();
            if (alive[q] && wolf(q)) return q;
        }
        return NOBODY;
    }

    // ---------------------------------------------------------------- votes

    /** Voices against each player. {@code trial}: the captain counts twice, the raven's mark is worth two. */
    int[] tally(boolean trial) {
        int[] out = new int[size()];
        for (int p = 0; p < votes.length; p++) if (votes[p] >= 0) out[votes[p]] += trial && p == captain ? 2 : 1;
        if (trial && marked >= 0 && alive[marked]) out[marked] += 2;
        return out;
    }

    static List<Integer> top(int[] voices) {
        int best = 1;
        List<Integer> out = new ArrayList<>();
        for (int v : voices) best = Math.max(best, v);
        for (int p = 0; p < voices.length; p++) if (voices[p] == best) out.add(p);
        return out;
    }

    // ---------------------------------------------------------------- the end

    /** Null while the game goes on. */
    Winner winner() {
        if (angelWon) return Winner.ANGEL;
        List<Integer> left = living(), wolves = wolves();
        if (left.isEmpty()) return Winner.NOBODY;
        if (left.size() == 2 && forbiddenLove() && lover(left.get(0)) && lover(left.get(1))) return Winner.LOVERS;
        int white = holder(WHITE), piper = holder(PIPER);
        if (white >= 0 && left.size() == 1) return Winner.WHITE;
        if (piper >= 0 && !bitten[piper] && left.stream().allMatch(p -> p == piper || charmed[p])) return Winner.PIPER;
        if (wolves.isEmpty()) return Winner.VILLAGE;
        return wolves.size() == left.size() && white < 0 ? Winner.WOLVES : null;
    }

    /** The living and the dead: a camp wins together. */
    boolean won(int p, Winner w) {
        boolean outlaws = forbiddenLove() && lover(p);
        switch (w) {
            case VILLAGE: return !wolf(p) && !loner(p) && !outlaws;
            case WOLVES: return wolf(p) && role[p] != WHITE && !outlaws;
            case LOVERS: return lover(p);
            case WHITE: return role[p] == WHITE;
            case PIPER: return role[p] == PIPER;
            case ANGEL: return role[p] == ANGEL;
            default: return false;
        }
    }
}
