package com.ivantrj.glasslauncher;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** What each phone shows during Loups-garous: a secret card, and the question for this person alone. */
final class WolfPhones {

    private final WolfGame g;
    private final Party party;

    WolfPhones(WolfGame g, Party party) {
        this.g = g;
        this.party = party;
    }

    /** {@code id}: tells this question from the next one. {@code asked}: the storyteller has finished talking. */
    JSONObject view(int p, int id, boolean asked, boolean ready) throws JSONException {
        JSONObject v = new JSONObject().put("v", "village").put("id", id).put("night", g.step.night());
        if (g.step == WolfStep.DEAL) { // so that no face is late at night
            JSONArray faces = new JSONArray();
            for (int q = 0; q < g.size(); q++) faces.put(party.pawn(q));
            v.put("load", faces);
        }
        boolean mine = asked && g.waitsFor(p);
        if (g.alive[p] || g.step == WolfStep.OVER) v.put("card", card(p));
        else v.put("ownedTitle", "Toutes les cartes").put("owned", everyCard());
        if (g.step == WolfStep.DEBATE && g.alive[p]) {
            return say(v, "Débattez", ready ? "En attente des autres." : "Quand vous avez fini de parler, dites-le ici.")
                    .put("buttons", ready ? new JSONArray() : new JSONArray().put(button(0, "Prêt à voter")));
        }
        if (mine) return ask(v, p);
        if (!g.alive[p]) return say(v, "Hors jeu", "Gardez le silence : vous voyez toutes les cartes.");
        if (g.step.night()) return say(v, "Il fait nuit", "Fermez les yeux et écoutez.");
        return say(v, g.step == WolfStep.DEAL ? "Votre carte" : "Il fait jour", g.step == WolfStep.VOTE && !g.actors().contains(p) ? "Vous ne votez pas aujourd'hui." : "Regardez la télé.");
    }

    private static JSONObject say(JSONObject v, String title, String line) throws JSONException { return v.put("title", title).put("line", line); }

    private static JSONObject button(int i, String label) throws JSONException { return new JSONObject().put("i", i).put("label", label); }

    // ---------------------------------------------------------------- the question

    private JSONObject ask(JSONObject v, int p) throws JSONException {
        question(v, p);
        JSONArray cast = new JSONArray(), buttons = new JSONArray();
        List<Integer> options = g.options(p);
        for (int i = 0; i < options.size(); i++) {
            int o = options.get(i);
            if (o < 0) buttons.put(button(i, o == WolfGame.YES ? yes() : no()));
            else if (g.step == WolfStep.THIEF) cast.put(new JSONObject().put("i", i).put("name", g.centre.get(o).title).put("art", g.centre.get(o).art));
            else cast.put(person(o).put("i", i).put("note", note(p, o)).put("on", g.step.group() ? g.votes[p] == o : g.step == WolfStep.GOAT && g.mayVote[o]));
        }
        return v.put("cast", cast).put("buttons", buttons);
    }

    private JSONObject person(int p) throws JSONException {
        return new JSONObject().put("name", party.names[p]).put("art", party.pawn(p));
    }

    private String note(int p, int target) {
        List<String> who = new ArrayList<>();
        if (g.step == WolfStep.WOLVES) for (int w : g.wolves()) if (w != p && g.votes[w] == target) who.add(party.names[w]);
        return who.isEmpty() ? "" : "choix de " + String.join(", ", who);
    }

    private String yes() {
        switch (g.step) {
            case FATHER: return "Infecter";
            case DEAL: return "J'ai vu ma carte";
            default: return "J'ai vu";
        }
    }

    private String no() {
        switch (g.step) {
            case THIEF: return "Garder ma carte";
            case WITCH: return g.stage == 0 ? "Ne pas guérir" : "Garder le poison";
            case FATHER: return "Dévorer";
            case GOAT: return "Terminé";
            default: return "Personne";
        }
    }

    private void question(JSONObject v, int p) throws JSONException {
        switch (g.step) {
            case DEAL: say(v, "Votre carte", "Gardez le doigt sur la carte pour la voir. Ne la montrez à personne."); break;
            case THIEF: say(v, "Échanger votre carte ?", "Voici les deux cartes qui restent."); break;
            case CUPID: say(v, g.stage == 0 ? "Qui tombe amoureux ?" : "Et de qui ?", g.stage == 0 ? "Choisissez deux personnes, vous compris si vous voulez." : "Avec " + party.names[g.lovers[0]] + "."); break;
            case LOVERS: love(v, p); break;
            case SEER:
                if (g.stage == 0) say(v, "Quelle carte voir ?", "");
                else say(v, party.names[g.seen], g.role[g.seen].title).put("show", g.role[g.seen].art);
                break;
            case FOX:
                if (g.stage == 0) say(v, "Qui flairer ?", "Vous flairez aussi ses deux voisins.");
                else say(v, g.scent ? "Ça sent le loup" : "Aucun loup ici", g.scent ? "Un loup au moins est parmi ces trois personnes." : "Ces trois personnes sont innocentes. Votre flair est perdu.").put("show", g.scent ? "wolf" : "villager");
                break;
            case CHILD: say(v, "Qui est votre modèle ?", "Si cette personne meurt, vous devenez loup-garou."); break;
            case RAVEN: say(v, "Qui accuser ?", "Deux voix contre cette personne au prochain vote."); break;
            case SAVIOUR: say(v, "Qui protéger ?", "Jamais la même personne deux nuits de suite."); break;
            case WOLVES: say(v, "Qui dévorer ?", g.wolves().size() > 1 ? "Mettez-vous d'accord, sans un bruit." : "Vous chassez seul cette nuit."); break;
            case FATHER: say(v, "Infecter " + party.names[g.victim] + " ?", "Une seule fois dans la partie. Cette personne devient loup-garou."); break;
            case WHITE: say(v, "Tuer un loup ?", "Vous gagnez seulement si vous restez seul."); break;
            case BIG_WOLF: say(v, "Qui d'autre dévorer ?", "Une deuxième victime, pour vous."); break;
            case WITCH: say(v, g.stage == 0 ? "Guérir quelqu'un ?" : "Empoisonner quelqu'un ?", g.stage == 0 ? "Les loups ont attaqué cette nuit." : "Une seule fois dans la partie."); break;
            case PIPER: say(v, g.stage == 0 ? "Qui charmer ?" : "Et qui d'autre ?", ""); break;
            case CHARMED: say(v, g.charmed[p] ? "Vous êtes sous le charme" : "Vous n'entendez rien", "Ne dites rien.").put("show", g.charmed[p] ? "piper" : "villager"); break;
            case CAPTAIN: say(v, "Qui sera capitaine ?", "Sa voix comptera double."); break;
            case VOTE: say(v, "Contre qui votez-vous ?", "Vous pouvez changer d'avis jusqu'au dernier vote."); break;
            case HUNTER: say(v, "Qui emportez-vous ?", "Votre dernier tir."); break;
            case HEIR: say(v, "Qui vous remplace ?", "Le nouveau capitaine."); break;
            default: say(v, "Qui votera demain ?", "Touchez toutes les personnes qui auront le droit de voter.");
        }
    }

    private void love(JSONObject v, int p) throws JSONException {
        boolean in = g.lover(p);
        say(v, in ? "En couple avec " + party.names[g.beloved(p)] : "Aucun amour pour vous", in ? "Si l'un de vous meurt, l'autre aussi." : "Ne dites rien.").put("show", in ? "cupid" : "villager");
    }

    // ---------------------------------------------------------------- the card

    private JSONObject card(int p) throws JSONException {
        WolfRole r = g.role[p];
        JSONArray facts = new JSONArray();
        if (g.bitten[p] && !r.wolf()) facts.put("Vous êtes maintenant loup-garou.");
        if (g.night > 0 && g.wolf(p)) {
            List<String> pack = new ArrayList<>();
            for (int w : g.wolves()) if (w != p) pack.add(party.names[w]);
            if (!pack.isEmpty()) facts.put("Avec vous : " + String.join(", ", pack) + ".");
        }
        if (g.lover(p)) facts.put("En couple avec " + party.names[g.beloved(p)] + ".");
        if (g.charmed[p]) facts.put("Sous le charme de la flûte.");
        if (r == WolfRole.CHILD && g.model >= 0) facts.put("Votre modèle : " + party.names[g.model] + ".");
        if (r == WolfRole.WITCH) facts.put("Potions : " + (g.healLeft ? g.poisonLeft ? "guérison et poison" : "guérison" : g.poisonLeft ? "poison" : "aucune") + ".");
        if (g.powersLost && !g.wolf(p) && r != WolfRole.VILLAGER) facts.put("Le village a perdu ses pouvoirs.");
        return new JSONObject().put("title", r.title).put("art", r.art).put("power", r.power).put("facts", facts);
    }

    private JSONArray everyCard() throws JSONException {
        JSONArray all = new JSONArray();
        for (int p = 0; p < g.size(); p++) {
            String color = String.format("#%06x", Look.player(p) & 0xFFFFFF);
            all.put(new JSONObject().put("name", party.names[p]).put("color", color).put("note", g.role[p].title + (g.bitten[p] ? ", loup" : "")));
        }
        return all;
    }
}
