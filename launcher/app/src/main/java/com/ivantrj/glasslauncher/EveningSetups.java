package com.ivantrj.glasslauncher;

import android.content.Context;

/** The short games of an evening: each keeps its own settings, apart from those of the same game played alone. */
final class EveningSetups {

    private static final int[] DRAW_MS = {60_000, 90_000}, PONG_LIVES = {3, 5}, WAR_TRICKS = {15, 25, 40}, HORSES = {1, 2};
    private static final int[] GEO_MS = {30_000, 45_000, 60_000};
    private static final float[] PONG_SPEEDS = {.75f, 1, 1.3f};

    private final Context context;
    private final Look look;
    private final GameScreen.Host host;
    private final GameSetups setups;

    EveningSetups(Context context, Look look, GameScreen.Host host, GameSetups setups) {
        this.context = context;
        this.look = look;
        this.host = host;
        this.setups = setups;
    }

    /** The settings of a game, in the order play() reads them. */
    private SetupScreen.Option[] options(int game) {
        switch (Evening.GAMES[game]) {
            case "Dessin": return list(option("Temps", 0, "1 min", "1 min 30").saying("Pour chaque dessin."), option("Each", "Dessins chacun", 0, "1", "2"));
            case "Où est-ce ?": return list(option("Ground", "Terrain", 0, "Le monde", "La France", "L'Asie"), option("Level", "Lieux", 0, "Connus", "Mélangés", "Perdus").saying("Connus : grandes villes et sites célèbres."), option("Temps", 1, "30 s", "45 s", "1 min").saying("Pour chaque photo."));
            case "8 américain": return list(option("Special", "Cartes spéciales", 0, "Avec", "Sans").saying("2 : piocher deux. Valet : passer. As : changer de sens."), option("Wins", "Manches", 0, "1", "2").saying("À gagner."));
            case "Pong": return list(option("Lives", "Vies", 1, "3", "5"), option("Speed", "Vitesse", 1, "Calme", "Normale", "Rapide"), option("Bonus", "Bonus", 0, "Avec", "Sans"));
            case "Président": return list(option("Deals", "Manches", 1, "1", "2", "3"), option("Turn", "Révolution", 0, "Avec", "Sans").saying("Quatre cartes pareilles : le 3 devient le plus fort."));
            case "Bataille": return list(option("Length", "Partie", 1, "15 plis", "25 plis", "40 plis"), option("Powers", "Surprises", 0, "Avec", "Sans").saying("Neuf cartes cachent un bonus ou un malus."));
            default: return list(option("Each", "Chevaux", 0, "1", "2").saying("Chacun."), option("Powers", "Surprises", 0, "Avec", "Sans").saying("Huit cases avec un bonus ou un malus."));
        }
    }

    private String prefix = "";

    private static SetupScreen.Option[] list(SetupScreen.Option... all) { return all; }

    private SetupScreen.Option option(String name, int usual, String... values) { return option("Time", name, usual, values); }

    private SetupScreen.Option option(String key, String name, int usual, String... values) { return setups.option(prefix + key, name, usual, values); }

    private SetupScreen.Option[] of(int game) {
        prefix = "evening" + game;
        return options(game);
    }

    void tune(int game) {
        host.choose(Evening.GAMES[game], Evening.ART[game]);
        host.open(setups.setup(Evening.ART[game], Evening.GAMES[game], "Pour cette soirée et les suivantes.", host::openMenu, of(game)).calling("C'est bon"));
    }

    void play(int game, Party p) {
        SetupScreen.Option[] o = of(game);
        Runnable board = host::openMenu;
        host.choose(Evening.GAMES[game], Evening.ART[game]);
        switch (Evening.GAMES[game]) {
            case "Dessin": host.open(new DrawScreen(context, look, host, p, o[1].index + 1, DRAW_MS[o[0].index], board)); break;
            case "Où est-ce ?": setups.places(p, GeoGame.Ground.values()[o[0].index], null, o[1].index, 5, GEO_MS[o[2].index], null, board); break;
            case "8 américain": host.open(new EightsScreen(context, look, host, p, p.size(), o[0].index == 0, o[1].index + 1, board)); break;
            case "Pong":
                PongGame.Rules pong = new PongGame.Rules();
                pong.lives = PONG_LIVES[o[0].index];
                pong.speed = PONG_SPEEDS[o[1].index];
                pong.bonuses = o[2].index == 0;
                host.open(new PongScreen(context, look, host, p, pong, 1, board));
                break;
            case "Président": host.open(new PresidentScreen(context, look, host, p, p.size(), o[0].index + 1, false, o[1].index == 0, board)); break;
            case "Bataille": host.open(new WarScreen(context, look, host, p, 2, WAR_TRICKS[o[0].index], false, o[1].index == 0, board)); break;
            default:
                HorsesGame.Rules horses = new HorsesGame.Rules();
                horses.horses = HORSES[o[0].index];
                horses.oneToo = true;
                horses.steps = false;
                horses.surprises = o[1].index == 0;
                host.open(new HorsesScreen(context, look, host, p, p.size(), horses, board));
        }
    }
}
