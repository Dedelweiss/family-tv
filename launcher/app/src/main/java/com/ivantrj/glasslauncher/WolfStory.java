package com.ivantrj.glasslauncher;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** What the storyteller says at each moment: names of sentences in assets/conteur.txt. */
final class WolfStory {

    /** Not a sentence: the next death is played before its card is named. */
    static final String SCENE = "*";

    private WolfStory() {}

    private static String name(Enum<?> e) { return e.name().toLowerCase(Locale.ROOT); }

    static List<String> begin(WolfGame g, WolfStep before) {
        List<String> say = new ArrayList<>();
        if (g.step.night() && !before.night()) say.add(g.night == 1 ? "night_first" : "night");
        switch (g.step) {
            case MORNING:
                say.add("morning");
                say.add(g.news.isEmpty() ? "dead_none" : g.news.size() == 1 ? "dead_one" : "dead_many");
                deaths(g, say);
                if (g.mayTurn) say.add("look_again");
                break;
            case DEBATE:
                if (g.day == 0) say.add("angel_first");
                if (before == WolfStep.CAPTAIN) say.add("captain_chosen");
                say.add(g.day < 2 ? "debate_first" : "debate");
                break;
            case VERDICT: verdict(g, say); break;
            case NEWS:
                say.add("shot");
                deaths(g, say);
                break;
            case OVER: say.add("win_" + name(g.winner())); break;
            default: say.add(name(g.step));
        }
        return say;
    }

    private static void verdict(WolfGame g, List<String> say) {
        say.add("verdict");
        if (g.condemned < 0) say.add("tie");
        else if (g.tie) say.add(g.role[g.condemned] == WolfRole.GOAT ? "tie_goat" : "tie_captain");
        if (g.spared) say.add("spared");
        deaths(g, say);
    }

    private static void deaths(WolfGame g, List<String> say) {
        boolean elder = false;
        for (WolfTable.Death d : g.news) {
            if (d.cause == WolfTable.Cause.LOVE) say.add("love");
            say.add(SCENE);
            say.add("was_" + g.role[d.player].art);
            elder |= g.role[d.player] == WolfRole.ELDER;
        }
        if (elder && g.powersLost) say.add("powers_lost");
    }

    /** Eyes close again; null by day. */
    static String end(WolfStep step) { return step.night() ? name(step) + "_end" : null; }
}
