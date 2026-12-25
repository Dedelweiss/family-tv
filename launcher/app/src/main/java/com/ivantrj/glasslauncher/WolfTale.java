package com.ivantrj.glasslauncher;

import java.util.ArrayList;
import java.util.List;

/** The game told again once it is over: who did what to whom, in the order it happened. */
final class WolfTale {

    private WolfTale() {}

    /** What the storyteller says from that moment on; one SCENE for each moment. */
    static List<String> tell(WolfGame g, int from) {
        List<String> say = new ArrayList<>();
        if (from == 0) say.add("tale_begin");
        for (int i = from; i < g.tale.size(); i++) {
            WolfTable.Death d = g.tale.get(i);
            say.add("tale_" + opening(g, i));
            say.add(WolfStory.SCENE);
            if (d.cause == WolfTable.Cause.VOTE) say.add(g.wolf(d.player) ? "tale_right" : "tale_wrong");
        }
        say.add("tale_end");
        return say;
    }

    private static String opening(WolfGame g, int i) {
        WolfTable.Death d = g.tale.get(i);
        if (!d.scene.equals("wolves")) return d.scene;
        if (lone(g, d)) return "white";
        int before = 0;
        for (int k = 0; k < i; k++) if (g.tale.get(k).scene.equals("wolves") && !lone(g, g.tale.get(k))) before++;
        return "wolves" + (before == 0 ? 1 : 2 + (before + 1) % 2);
    }

    /** The white wolf hunts its own kind. */
    private static boolean lone(WolfGame g, WolfTable.Death d) { return g.wolf(d.player) && d.by.size() == 1 && g.role[d.by.get(0)] == WolfRole.WHITE; }

    /** The same with the names, which no recording can say. */
    static String line(WolfGame g, WolfTable.Death d) {
        String who = names(g, d.by), whom = g.names[d.player];
        boolean many = d.by.size() > 1;
        switch (d.scene) {
            case "wolves": return who + (many ? " ont dévoré " : " a dévoré ") + whom;
            case "poison": return who + " a empoisonné " + whom;
            case "rust": return "L'épée de " + who + " a eu raison de " + whom;
            case "love": return "Le cœur de " + whom + " s'est brisé pour " + who;
            case "shot": return who + " a emporté " + whom;
            case "saved": return who + " a sauvé " + whom;
            case "shield": return who.equals(whom) ? who + " montait sa propre garde" : who + " protégeait " + whom;
            case "elder": return whom + " a résisté aux loups";
            case "bitten": return who + " a changé " + whom + " en loup";
            case "child": return whom + " a perdu " + who + " et rejoint les loups";
            default: return d.by.isEmpty() ? "L'égalité a condamné " + whom : who + (many ? " ont voté contre " : " a voté contre ") + whom;
        }
    }

    private static String names(WolfGame g, List<Integer> who) {
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < who.size(); i++) s.append(i == 0 ? "" : i == who.size() - 1 ? " et " : ", ").append(g.names[who.get(i)]);
        return s.toString();
    }
}
