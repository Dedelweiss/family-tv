package com.ivantrj.glasslauncher;

import android.content.Context;
import android.content.SharedPreferences;

/** The card games with their ways to play. Cards are secret: one phone each, or a single person with the remote against the TV. */
final class CardSetups {

    private static final int[] POKER_EVERY = {4, 7, 12}, WAR_TRICKS = {40, 90, 0}, BELOTE_POINTS = {0, 501, 1001}, PRESIDENT_DEALS = {3, 5, 10};

    private final Context context;
    private final Look look;
    private final GameScreen.Host host;
    private final GameSetups setups;
    private final SharedPreferences prefs;

    CardSetups(Context context, Look look, GameScreen.Host host, GameSetups setups) {
        this.context = context;
        this.look = look;
        this.host = host;
        this.setups = setups;
        prefs = context.getSharedPreferences("games", Context.MODE_PRIVATE);
    }

    private void ways(String title, String key, Way alone, Way together) { setups.ways(title, key, prefs.getInt("cardsBy", 0), alone, together); }

    /** How many the TV plays beside the phones. */
    private SetupScreen.Option helpers(String key) {
        return setups.option(key, "Joués par la télé", 0, "Aucun", "1", "2", "3").saying("La partie n'est alors pas classée.").brief("", "1 joué par la télé", "2 joués par la télé", "3 joués par la télé");
    }

    /** {@code least}: the fewest rivals. */
    private SetupScreen.Option rivals(String key, int least, int most) {
        String[] values = new String[most - least + 1], brief = new String[values.length];
        for (int i = 0; i < values.length; i++) {
            values[i] = String.valueOf(least + i);
            brief[i] = values[i] + (least + i > 1 ? " adversaires" : " adversaire");
        }
        return setups.option(key, "Adversaires", 3 - least, values).saying("Joués par la télé.").brief(brief);
    }

    private SetupScreen.Option bluff(String key) { return setups.option(key, "La télé est", 1, PokerBot.LEVELS).saying("Sa façon de miser.").brief("télé tranquille", "télé solide", "télé maligne"); }

    void poker() {
        SetupScreen.Option pace = setups.option("pokerPace", "Partie", 0, "Courte", "Normale", "Longue").saying("Plus elle est courte, plus les mises montent vite.").brief("partie courte", "partie normale", "partie longue");
        SetupScreen.Option rivals = rivals("pokerRivals", 1, 5), level = bluff("pokerLevel"), tv = helpers("pokerTv"), other = bluff("pokerTvLevel").when(() -> tv.index > 0);
        ways("Poker", "pokerWay",
                new Way("Contre la télé", "1000 jetons, pas d'argent : faites tomber toute la table.", WayArt.tv("greycat2", "chips", "poker"), () -> poker(false, rivals.index + 1, level.index, pace.index), rivals, level, pace),
                new Way("Entre nous", "Chacun ses cartes sur son téléphone, de deux à six.", WayArt.friends("father0", "granny1", "poker"), () -> poker(true, tv.index, other.index, pace.index), pace, tv, other));
    }

    private void poker(boolean phones, int bots, int level, int pace) {
        setups.gather(phones, "Poker", phones && bots == 0 ? 2 : 1, phones ? 6 - bots : 1, this::poker,
                p -> host.open(new PokerScreen(context, look, host, p.with(bots), p.size(), level, POKER_EVERY[pace], this::poker)));
    }

    void eights() {
        SetupScreen.Option special = setups.option("eightsSpecial", "Cartes spéciales", 0, "Avec", "Sans").saying("2 : piocher deux. Valet : passer. As : demi-tour.").brief("cartes spéciales", "sans cartes spéciales");
        SetupScreen.Option wins = setups.option("eightsWins", "Manches", 0, "1", "2", "3").saying("À gagner pour remporter la partie.").brief("1 manche", "2 manches gagnantes", "3 manches gagnantes");
        SetupScreen.Option rivals = setups.option("eightsRivals", "Adversaires", 1, "1", "2", "3").saying("Joués par la télé.").brief("1 adversaire", "2 adversaires", "3 adversaires"), tv = helpers("eightsTv");
        ways("8 américain", "eightsWay",
                new Way("Contre la télé", "Même couleur ou même valeur, et le 8 se pose toujours.", WayArt.tv("tuxedo0", "eights", "power_twister"), () -> eights(false, rivals.index + 1, special.index == 0, wins.index + 1), rivals, special, wins),
                new Way("Entre nous", "Chacun ses cartes sur son téléphone, de deux à six.", WayArt.friends("son2", "daughter3", "eights"), () -> eights(true, tv.index, special.index == 0, wins.index + 1), special, wins, tv));
    }

    private void eights(boolean phones, int bots, boolean special, int wins) {
        setups.gather(phones, "8 américain", phones && bots == 0 ? 2 : 1, phones ? 6 - bots : 1, this::eights,
                p -> host.open(new EightsScreen(context, look, host, p.with(bots), p.size(), special, wins, this::eights)));
    }

    /** Four seats: the people first, the TV on the others. */
    void belote() {
        SetupScreen.Option target = setups.option("beloteTarget", "Partie", 1, "1 donne", "501", "1001").saying("Les points à atteindre.").brief("1 donne", "en 501 points", "en 1001 points");
        SetupScreen.Option two = setups.option("beloteTeams", "À deux", 0, "Partenaires", "Adversaires").saying("Si vous n'êtes que deux.").brief("à deux, on joue ensemble", "à deux, on s'affronte");
        ways("Belote", "beloteWay",
                new Way("Avec la télé", "Elle joue votre partenaire et les deux autres.", WayArt.tv("grandpa1", "belote", "king1"), () -> belote(false, false, BELOTE_POINTS[target.index]), target),
                new Way("Entre nous", "Chacun son téléphone. La télé prend les places vides.", WayArt.friends("grandpa0", "granny1", "belote"), () -> belote(true, two.index == 0, BELOTE_POINTS[target.index]), target, two));
    }

    private void belote(boolean phones, boolean partners, int points) {
        setups.gather(phones, "Belote", 1, phones ? 4 : 1, this::belote, all -> setups.team(all.size() == 4, all, true, 2, p -> {
            int[] order = p.team != null ? Teams.alternated(p.team) : p.size() == 2 && partners ? new int[] {0, 2, 1, 3} : new int[] {0, 1, 2, 3};
            host.open(new BeloteScreen(context, look, host, p.with(4 - p.size()), p.size(), order, points, this::belote));
        }));
    }

    void president() {
        SetupScreen.Option deals = setups.option("presidentDeals", "Manches", 0, "3", "5", "10").saying("Le rang de chacun change à chaque manche.").brief("3 manches", "5 manches", "10 manches");
        SetupScreen.Option equal = setups.option("presidentEqual", "Il faut", 0, "Égal ou plus", "Plus fort").saying("Pour poser sur la carte d'avant.").brief("égal ou plus", "toujours plus fort");
        SetupScreen.Option turning = setups.option("presidentTurn", "Révolution", 0, "Avec", "Sans").saying("Quatre cartes pareilles : le 3 devient le plus fort.").brief("avec révolution", "sans révolution");
        SetupScreen.Option rivals = rivals("presidentRivals", 2, 5), tv = helpers("presidentTv");
        ways("Président", "presidentWay",
                new Way("Contre la télé", "Videz votre main avant les autres. Le 2 est la plus forte.", WayArt.tv("yorkie2", "cards", "president"), () -> president(false, rivals.index + 2, PRESIDENT_DEALS[deals.index], equal.index == 1, turning.index == 0), rivals, deals, equal, turning),
                new Way("Entre nous", "Chacun ses cartes sur son téléphone, de trois à six.", WayArt.friends("mother1", "son3", "president"), () -> president(true, tv.index, PRESIDENT_DEALS[deals.index], equal.index == 1, turning.index == 0), deals, equal, turning, tv));
    }

    private void president(boolean phones, int bots, int deals, boolean higher, boolean turning) {
        setups.gather(phones, "Président", phones ? Math.max(1, 3 - bots) : 1, phones ? 6 - bots : 1, this::president,
                p -> host.open(new PresidentScreen(context, look, host, p.with(bots), p.size(), deals, higher, turning, this::president)));
    }

    void war() {
        SetupScreen.Option length = setups.option("warLength", "Partie", 0, "40 plis", "90 plis", "Jusqu'au bout").saying("À la fin des plis, le plus gros paquet gagne.").brief("40 plis", "90 plis", "jusqu'au bout");
        SetupScreen.Option pace = setups.option("warPace", "Les cartes", 0, "À la main", "Toutes seules").saying("Qui les retourne.").brief("retournées à la main", "retournées toutes seules");
        SetupScreen.Option powers = setups.option("warPowers", "Surprises", 0, "Avec", "Sans").saying("Neuf cartes cachent un bonus ou un malus.").brief("avec surprises", "sans surprises");
        setups.ways("Bataille", "warWay", 1 - prefs.getInt("warRival", 0), war("Contre la télé", "La carte la plus forte ramasse.", WayArt.tv("hens1", "war", "power_bomb"), 1, length, pace, powers),
                war("À deux", "La carte la plus forte ramasse. À égalité, on remise.", WayArt.friends("daughter3", "father0", "war"), 2, length, pace, powers));
    }

    private Way war(String name, String line, Way.Art art, int people, SetupScreen.Option length, SetupScreen.Option pace, SetupScreen.Option powers) {
        return new Way(name, line, art, () -> setups.gather("Bataille", people, people, this::war,
                p -> host.open(new WarScreen(context, look, host, p.with(2 - people), people, WAR_TRICKS[length.index], pace.index == 1, powers.index == 0, this::war))), length, pace, powers);
    }
}
