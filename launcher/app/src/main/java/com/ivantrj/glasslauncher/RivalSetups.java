package com.ivantrj.glasslauncher;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Arrays;
import java.util.Random;

/** The games of skill with their ways to play: Pong, chess, billiards and the naval battle. */
final class RivalSetups {

    private static final int[] PONG_ROUNDS = {1, 2, 3, 5}, PONG_LIVES = {3, 5, 7};
    private static final float[] PONG_SPEEDS = {.75f, 1, 1.3f};

    private final Context context;
    private final Look look;
    private final GameScreen.Host host;
    private final GameSetups setups;
    private final SharedPreferences prefs;

    RivalSetups(Context context, Look look, GameScreen.Host host, GameSetups setups) {
        this.context = context;
        this.look = look;
        this.host = host;
        this.setups = setups;
        prefs = context.getSharedPreferences("games", Context.MODE_PRIVATE);
    }

    void pong() {
        int usual = prefs.getInt("pongTeams", 0) == 1 ? 2 : prefs.getInt("pongBonuses", 1);
        setups.ways("Pong", "pongWay", usual,
                pong("Classique", "Une balle, des raquettes, et rien d'autre.", WayArt::pong, "pongPlain", 0, false),
                pong("Bonus", "Des bonus tombent : pour qui a touché la balle en dernier.", WayArt::pongBonus, "pongFun", 1, false),
                pong("Deux contre deux", "Quatre téléphones, deux équipes.", WayArt::pongPairs, "pongPairs", 1, true));
    }

    private Way pong(String name, String line, Way.Art art, String key, int bonus, boolean pairs) {
        SetupScreen.Option rounds = setups.option(key + "Rounds", "Manches", 0, "1", "2", "3", "5").saying("À gagner pour remporter la partie.").brief("1 manche", "2 manches gagnantes", "3 manches gagnantes", "5 manches gagnantes");
        SetupScreen.Option lives = setups.option(key + "Lives", "Vies", 1, "3", "5", "7").saying("Une balle ratée en coûte une.").brief("3 vies", "5 vies", "7 vies");
        SetupScreen.Option speed = setups.option(key + "Speed", "Vitesse", 1, "Calme", "Normale", "Rapide").saying("Celle de la balle au départ.").brief("vitesse calme", "vitesse normale", "vitesse rapide");
        SetupScreen.Option bonuses = setups.option(key + "Bonuses", "Bonus", bonus, "Sans", "Avec").saying("Pour qui a touché la balle en dernier.").brief("", "avec bonus");
        return new Way(name, line, art, () -> setups.gather(true, "Pong", pairs ? 4 : 2, 4, this::pong, all -> setups.team(pairs, all, true, 2, t -> {
            PongGame.Rules r = new PongGame.Rules();
            r.lives = PONG_LIVES[lives.index];
            r.speed = PONG_SPEEDS[speed.index];
            r.bonuses = bonuses.index == 1;
            host.open(new PongScreen(context, look, host, t.team == null ? t : t.alternated(), r, PONG_ROUNDS[rounds.index], this::pong));
        })), rounds, lives, speed, bonuses);
    }

    private SetupScreen.Option level(String key) {
        String[] brief = Arrays.stream(ChessBot.LEVELS).map(l -> "niveau " + l.toLowerCase(java.util.Locale.FRENCH)).toArray(String[]::new);
        return setups.option(key, "Niveau", 1, ChessBot.LEVELS).saying("De la télé.").brief(brief);
    }

    private SetupScreen.Option by(String key) { return setups.option(key, "Jouer avec", 0, "Télécommande", "Téléphone").saying("Seul face à la télé.").brief("", "avec un téléphone"); }

    void chess() {
        SetupScreen.Option level = level("chessLevel"), by = by("chessBy");
        SetupScreen.Option side = setups.option("chessSide", "Vous jouez", 0, "Les blancs", "Les rouges", "Au hasard").saying("Les blancs commencent.").brief("vous avez les blancs", "vous avez les rouges", "couleurs au hasard");
        setups.ways("Échecs", "chessWay", 1 - prefs.getInt("chessRival", 1),
                new Way("Contre la télé", "Cinq niveaux. La partie n'est pas classée.", WayArt.tv("tuxedo0", "knight0", "king1"), () -> {
                    int human = side.index == 0 || side.index == 2 && new Random().nextBoolean() ? 1 : -1;
                    if (by.index == 0) host.open(new ChessScreen(context, look, host, null, level.index, human, this::chess));
                    else setups.gather(true, "Échecs", 1, 1, this::chess, p -> host.open(new ChessScreen(context, look, host, p, level.index, human, this::chess)));
                }, level, side, by),
                new Way("À deux", "Face à face. La partie compte au classement.", WayArt.friends("father0", "mother1", "knight1"),
                        () -> setups.gather("Échecs", 2, 2, this::chess, p -> host.open(new ChessScreen(context, look, host, p, -1, 1, this::chess)))));
    }

    void billiard() {
        SetupScreen.Option level = level("poolLevel"), by = by("poolBy");
        SetupScreen.Option aim = setups.option("poolHelp", "Visée", 2, "Sans aide", "Courte", "Complète").saying("Complète : on voit où partent les billes.").brief("sans aide pour viser", "visée courte", "visée complète");
        setups.ways("Billard", "poolWay", 1 - prefs.getInt("poolRival", 1),
                new Way("Contre la télé", "Cinq niveaux. La partie n'est pas classée.", WayArt.tv("labrador1", "billiard", "trophy"), () -> {
                    if (by.index == 0) host.open(new BilliardScreen(context, look, host, null, level.index, aim.index, this::billiard));
                    else setups.gather(true, "Billard", 1, 1, this::billiard, p -> host.open(new BilliardScreen(context, look, host, p, level.index, aim.index, this::billiard)));
                }, level, aim, by),
                new Way("À deux", "Chacun ses sept billes, puis la noire.", WayArt.friends("grandpa0", "son3", "billiard"),
                        () -> setups.gather("Billard", 2, 2, this::billiard, p -> host.open(new BilliardScreen(context, look, host, p, -1, aim.index, this::billiard))), aim));
    }

    /** Two people need two phones: each keeps its fleet secret. */
    void navy() {
        SetupScreen.Option level = level("navyLevel"), by = by("navyBy");
        SetupScreen.Option again = setups.option("navyAgain", "Touché", 0, "Chacun son tour", "On rejoue").saying("Après un tir réussi.").brief("chacun son tour", "touché, on rejoue");
        SetupScreen.Option crates = setups.option("navyCrates", "Caisses", 0, "Avec", "Sans").saying("Quatre bonus et malus cachés dans chaque mer.").brief("avec caisses", "sans caisses");
        setups.ways("Bataille navale", "navyWay", 1 - prefs.getInt("navyRival", 1),
                new Way("Contre la télé", "Cinq niveaux. La partie n'est pas classée.", WayArt.tv("tabby1", "power_radar", "navy"), () -> {
                    if (by.index == 0) host.open(new SeaScreen(context, look, host, null, level.index, again.index == 1, crates.index == 0, this::navy));
                    else setups.gather(true, "Bataille navale", 1, 1, this::navy, p -> host.open(new SeaScreen(context, look, host, p, level.index, again.index == 1, crates.index == 0, this::navy)));
                }, level, again, crates, by),
                new Way("À deux", "Chacun cache sa flotte sur son téléphone.", WayArt.friends("daughter0", "granny3", "navy"),
                        () -> setups.gather(true, "Bataille navale", 2, 2, this::navy, p -> host.open(new SeaScreen(context, look, host, p, -1, again.index == 1, crates.index == 0, this::navy))), again, crates));
    }
}
