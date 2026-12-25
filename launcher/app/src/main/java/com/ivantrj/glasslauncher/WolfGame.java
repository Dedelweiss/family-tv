package com.ivantrj.glasslauncher;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import static com.ivantrj.glasslauncher.WolfRole.*;

/**
 * The storyteller of Loups-garous, after the published rules (Le Pacte): what is asked, to whom, and
 * what comes next. The screen shows step, lets actors() answer until finished(), then calls next().
 */
final class WolfGame extends WolfTable {

    static final int NONE = -1, YES = -2; // answers that are not a player

    private static final WolfStep[] STEPS = WolfStep.values();

    final Random random;
    final boolean withCaptain, mayTurn; // mayTurn: someone could become a wolf during the game
    WolfStep step = WolfStep.DEAL;
    int stage;              // some roles answer twice
    private final boolean[] ready;
    private boolean finished;
    // The night
    int victim = NONE, second = NONE, protege = NONE, lastProtege = NONE, seen = NONE;
    boolean scent;          // what the fox has just smelt
    private int healed = NONE, poisoned = NONE;
    boolean healLeft = true, poisonLeft = true, biteLeft = true, noseLeft = true;
    private int elderLives = 2;
    // The day
    int condemned = NONE;
    boolean tie, spared;
    final boolean[] mayVote; // chosen by the scapegoat for one day
    private boolean goatChooses, byDay;
    WolfGame(String[] names, List<WolfRole> dealt, boolean withCaptain, Random random) {
        super(names, dealt);
        this.withCaptain = withCaptain;
        this.random = random;
        mayTurn = dealt.contains(FATHER) || dealt.contains(CHILD);
        ready = new boolean[size()];
        mayVote = new boolean[size()];
        Arrays.fill(mayVote, true);
        enter(WolfStep.DEAL);
    }

    // ---------------------------------------------------------------- who is asked

    /** Nobody when a role is called for the sake of the secret: its card is on the table, or its power is used. */
    List<Integer> actors() {
        switch (step) {
            case DEAL: return living();
            case WOLVES: return prey().isEmpty() ? Collections.emptyList() : wolves();
            case LOVERS: case CHARMED: case CAPTAIN: return living(); // everyone looks: nobody is given away
            case VOTE: return voters();
            case HUNTER: return hunters.subList(0, 1);
            case HEIR: return Collections.singletonList(fallenCaptain);
            case GOAT: return Collections.singletonList(condemned);
            default:
                int p = step.role == null ? NOBODY : holder(step.role);
                return p < 0 || !able(p) ? Collections.emptyList() : Collections.singletonList(p);
        }
    }

    private List<Integer> voters() {
        List<Integer> out = living();
        out.removeIf(p -> !mayVote[p] || foolShown && role[p] == FOOL);
        return out;
    }

    private boolean able(int p) {
        switch (step) {
            case FOX: return noseLeft || stage == 1;
            case FATHER: return biteLeft && victim >= 0;
            case WHITE: return wolves().size() > 1;
            case BIG_WOLF: return !options(p).isEmpty();
            case WITCH: return poisonLeft || healLeft && !hurt().isEmpty();
            case PIPER: return !bitten[p] && !options(p).isEmpty();
            default: return true;
        }
    }

    boolean waitsFor(int p) { return !finished && !ready[p] && actors().contains(p); }

    /** Every answer this player can give now: players, and NONE when they may do nothing. */
    List<Integer> options(int p) {
        List<Integer> out = living();
        switch (step) {
            case CUPID: if (stage == 1) out.remove((Integer) lovers[0]); return out;
            case THIEF:
                out = new ArrayList<>(Arrays.asList(0, 1)); // the two cards, not players
                if (!centre.get(0).wolf() || !centre.get(1).wolf()) out.add(NONE);
                return out;
            case SEER: return stage == 1 ? yes() : others(p);
            case FOX: return stage == 1 ? yes() : orNone(out);
            case CHILD: case HUNTER: case HEIR: return others(p);
            case RAVEN: return orNone(out);
            case SAVIOUR: out.remove((Integer) lastProtege); return out;
            case WOLVES: return prey();
            case FATHER: return new ArrayList<>(Arrays.asList(YES, NONE));
            case WHITE: out = wolves(); out.remove((Integer) p); return orNone(out);
            case BIG_WOLF: out = prey(); out.remove((Integer) victim); return out;
            case WITCH: return orNone(stage == 0 ? hurt() : others(p));
            case PIPER: out.removeIf(q -> q == p || charmed[q]); return out;
            case CAPTAIN: return out;
            case VOTE: return others(p);
            case GOAT: return new ArrayList<>(out.stream().anyMatch(q -> mayVote[q]) ? orNone(out) : out);
            default: return yes();
        }
    }

    private List<Integer> others(int p) {
        List<Integer> out = living();
        out.remove((Integer) p);
        return out;
    }

    /** Whom the wolves really hurt: the saviour stops them, except from the little girl. */
    List<Integer> hurt() {
        List<Integer> out = new ArrayList<>();
        for (int v : new int[] {victim, second}) if (v >= 0 && (v != protege || role[v] == GIRL)) out.add(v);
        return out;
    }

    // ---------------------------------------------------------------- answers

    boolean finished() { return finished; }

    void answer(int p, int v) {
        if (!waitsFor(p) || !options(p).contains(v)) return;
        if (step.group()) {
            votes[p] = v;
            finished = agreed();
        } else if (step == WolfStep.DEAL || step == WolfStep.LOVERS || step == WolfStep.CHARMED) {
            ready[p] = true;
            finished = actors().stream().allMatch(q -> ready[q]);
        } else {
            finished = alone(p, v);
        }
    }

    /** The wolves must all point at the same person; a vote only needs everyone. */
    private boolean agreed() {
        int first = WAITING;
        for (int p : actors()) {
            if (votes[p] == WAITING || step == WolfStep.WOLVES && first != WAITING && votes[p] != first) return false;
            first = votes[p];
        }
        return true;
    }

    /** True when this person has nothing more to say. */
    private boolean alone(int p, int v) {
        switch (step) {
            case THIEF: if (v != NONE) steal(p, v); return true;
            case CUPID: lovers[stage] = v; return ++stage == 2;
            case SEER: if (stage == 0) seen = v; return stage++ == 1;
            case FOX: return sniff(v);
            case CHILD: model = v; return true;
            case RAVEN: marked = v; return true;
            case SAVIOUR: protege = v; return true;
            case FATHER: if (v == YES) infect(); return true;
            case WHITE: betrayed = v; return true;
            case BIG_WOLF: second = v; return true;
            case WITCH: return brew(v);
            case PIPER: charmed[v] = true; return ++stage == 2 || options(p).isEmpty();
            case HUNTER:
                hunters.remove(0);
                news = new ArrayList<>();
                kill(v, Cause.SHOT);
                return true;
            case HEIR: captain = v; return true;
            case GOAT: if (v != NONE) mayVote[v] ^= true; return v == NONE;
            default: return true;
        }
    }

    private void steal(int p, int card) {
        role[p] = centre.get(card);
        if (role[p] == ANGEL) angelOpen = true;
        centre.set(card, WolfRole.THIEF);
    }

    private boolean sniff(int v) {
        if (stage++ == 1 || v == NONE) return true;
        seen = v;
        scent = wolf(v) || wolf(neighbour(v, 1)) || wolf(neighbour(v, -1));
        noseLeft = scent;
        return false;
    }

    /** The elder shakes off the first bite, whatever kind it is. */
    private void infect() {
        biteLeft = false;
        if (role[victim] == ELDER && elderLives > 1) elderLives--;
        else bitten[victim] = true;
        note(victim, bitten[victim] ? "bitten" : "elder", bitten[victim] ? FATHER : ELDER);
        victim = NONE;
    }

    private boolean brew(int v) {
        if (stage == 0) {
            if (v != NONE) {
                healed = v;
                healLeft = false;
            }
            stage = 1;
            return !poisonLeft;
        }
        poisoned = v;
        if (v != NONE) poisonLeft = false;
        return true;
    }

    /** From the remote, when someone has fallen asleep for real: chance or the majority answers. */
    void force() {
        for (int guard = 0; !finished && guard < 200; guard++) {
            if (step == WolfStep.CAPTAIN || step == WolfStep.VOTE) {
                finished = true;
            } else if (step == WolfStep.WOLVES) {
                int most = most(tally(false));
                Arrays.fill(votes, most >= 0 ? most : pick(prey()));
                finished = true;
            } else {
                for (int p : new ArrayList<>(actors())) {
                    if (!waitsFor(p)) continue;
                    List<Integer> o = options(p);
                    answer(p, o.contains(NONE) ? NONE : pick(o));
                }
            }
        }
    }

    private int pick(List<Integer> list) { return list.get(random.nextInt(list.size())); }

    // ---------------------------------------------------------------- votes

    /** One of those with the most voices, or NONE. */
    private int most(int[] voices) {
        List<Integer> top = top(voices);
        return top.isEmpty() ? NONE : pick(top);
    }

    private void judge() {
        ballots = votes.clone();
        ballotCaptain = captain;
        ballotMark = marked >= 0 && alive[marked] ? marked : NOBODY;
        List<Integer> top = top(tally(true));
        int goat = powersLost ? NOBODY : holder(WolfRole.GOAT);
        tie = top.size() > 1;
        spared = false;
        condemned = top.isEmpty() ? NONE : top.get(0);
        if (tie) condemned = goat >= 0 ? goat : captain >= 0 && top.contains(votes[captain]) ? votes[captain] : NONE;
        goatChooses = tie && goat >= 0;
        news = new ArrayList<>();
        Arrays.fill(mayVote, true);
        marked = NONE;
        if (condemned >= 0 && role[condemned] == FOOL && !foolShown && !powersLost) {
            foolShown = spared = true;
            if (captain == condemned) {
                captain = NOBODY;
                captainGone = true;
            }
        } else {
            kill(condemned, Cause.VOTE);
        }
    }

    // ---------------------------------------------------------------- what comes next

    private void enter(WolfStep s) {
        step = s;
        stage = s == WolfStep.WITCH && (!healLeft || hurt().isEmpty()) ? 1 : 0;
        Arrays.fill(ready, false);
        Arrays.fill(votes, WAITING);
        finished = s.silent() || actors().isEmpty();
        if (s == WolfStep.GOAT) Arrays.fill(mayVote, false);
    }

    void next() {
        if (step == WolfStep.OVER) return;
        if (step == WolfStep.DEAL) {
            if (angelOpen) dawn(WolfStep.BEAR); // with the angel, the village votes before the first night
            else dusk();
        } else if (step.night()) {
            if (step == WolfStep.WOLVES) for (int v : votes) if (v >= 0) victim = v;
            nightAfter(step);
        } else if (step == WolfStep.HUNTER) {
            enter(WolfStep.NEWS);
        } else if (step == WolfStep.VOTE) {
            judge();
            enter(WolfStep.VERDICT);
        } else if (step == WolfStep.MORNING || step == WolfStep.VERDICT || step == WolfStep.NEWS || step == WolfStep.HEIR || step == WolfStep.GOAT) {
            settle();
        } else {
            if (step == WolfStep.CAPTAIN) captain = most(tally(false));
            dawn(step);
        }
    }

    private void dusk() {
        night++;
        byDay = false;
        lastProtege = protege;
        victim = second = protege = seen = healed = poisoned = betrayed = marked = NONE;
        news = new ArrayList<>();
        nightAfter(WolfStep.DEAL);
    }

    private void nightAfter(WolfStep last) {
        for (int i = last.ordinal() + 1; STEPS[i].night(); i++) {
            if (called(STEPS[i])) {
                enter(STEPS[i]);
                return;
            }
        }
        sunrise();
    }

    /** A dead role is known to all, so it is not called; one that may be asleep on the table is. */
    private boolean called(WolfStep s) {
        if (s.firstNightOnly() && night > 1) return false;
        switch (s) {
            case LOVERS: return lovers[0] >= 0;
            case WOLVES: return true;
            case CHARMED:
                for (int p : living()) if (charmed[p]) return true;
                return false;
            case WHITE: if (night % 2 == 1) return false; break;
            case BIG_WOLF: if (wolfDied) return false; break;
            default: break;
        }
        boolean villagers = !s.role.wolf() && s != WolfStep.PIPER && s != WolfStep.THIEF && s != WolfStep.CHILD;
        return !(villagers && powersLost) && (holder(s.role) >= 0 || centre.contains(s.role));
    }

    private void sunrise() {
        int ill = sick;
        sick = NOBODY;
        List<Integer> hurt = hurt();
        kill(ill, Cause.RUST);
        for (int v : new int[] {victim, second}) if (v >= 0 && !hurt.contains(v)) note(v, "shield", SAVIOUR);
        for (int v : hurt) {
            if (v == healed) note(v, "saved", WITCH);
            else if (role[v] == ELDER && --elderLives > 0) note(v, "elder", ELDER);
            else kill(v, Cause.WOLVES);
        }
        kill(betrayed, Cause.WOLVES);
        kill(poisoned, Cause.POISON);
        mixNews();
        angelOpen = false;
        day++;
        enter(WolfStep.MORNING);
    }

    /** After deaths: the hunter shoots, someone may have won, the captain leaves the badge. */
    private void settle() {
        if (!hunters.isEmpty() && living().size() > 0) {
            enter(WolfStep.HUNTER);
        } else if (winner() != null) {
            enter(WolfStep.OVER);
        } else if (fallenCaptain >= 0 && step != WolfStep.HEIR) {
            enter(WolfStep.HEIR);
        } else if (goatChooses) {
            fallenCaptain = NOBODY;
            goatChooses = false;
            enter(WolfStep.GOAT);
        } else {
            fallenCaptain = NOBODY;
            if (byDay) dusk();
            else dawn(WolfStep.MORNING);
        }
    }

    private void dawn(WolfStep last) {
        for (int i = last.ordinal() + 1; i <= WolfStep.VOTE.ordinal(); i++) {
            WolfStep s = STEPS[i];
            if (s == WolfStep.BEAR && !growls()) continue;
            if (s == WolfStep.CAPTAIN && (!withCaptain || captain >= 0 || captainGone)) continue;
            if (s == WolfStep.VOTE) {
                byDay = true;
                if (voters().isEmpty()) {
                    Arrays.fill(mayVote, true); // the scapegoat's chosen ones died in the night
                    break;
                }
            }
            enter(s);
            return;
        }
        dusk();
    }
}
