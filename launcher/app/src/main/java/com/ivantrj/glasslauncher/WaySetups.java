package com.ivantrj.glasslauncher;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.List;
import java.util.function.BooleanSupplier;

/** The games that open on their ways to play. Each way keeps its own settings. */
final class WaySetups {

    private static final int[] HORSES = {1, 2, 4};
    private static final int[] GEO_ROUNDS = {5, 10}, GEO_MS = {30_000, 60_000, 120_000, 0}, WALK_MS = {120_000, 180_000, 300_000, 0};
    private static final int GEO_FEWEST = 5;

    private final Context context;
    private final Look look;
    private final GameScreen.Host host;
    private final GameSetups setups;
    private final SharedPreferences prefs;

    WaySetups(Context context, Look look, GameScreen.Host host, GameSetups setups) {
        this.context = context;
        this.look = look;
        this.host = host;
        this.setups = setups;
        prefs = context.getSharedPreferences("games", Context.MODE_PRIVATE);
    }

    // ---------------------------------------------------------------- Où est-ce ?

    void places() {
        List<GeoSpot> journey = GeoPhotos.journey(context);
        Walks walks = new Walks(context);
        Way photos = geo("Photos", "Une photo sur la télé : où a-t-elle été prise ?", WayArt::photos, "geo", 0, journey, walks);
        Way duel = geo("Duel", "Le plus près blesse les autres. Le dernier debout gagne.", WayArt::duel, "geoDuel", 2, journey, walks);
        int usual = prefs.getInt("geoMode", 0) == 1 ? 2 : prefs.getInt("geoView", 0);
        if (walks.key == null) {
            setups.ways("Où est-ce ?", "geoWay2", 0, photos, duel);
            return;
        }
        Way walk = geo("Balade", "Promenez-vous dans les rues, chacun sur son téléphone.", WayArt::walk, "geoWalk", 1, journey, walks);
        if (walks.left() == 0) walk.closed(walks.monthOver() ? "La limite du mois est atteinte : la balade revient le mois prochain." : "La limite du jour est atteinte : la balade revient demain vers 9 h.");
        setups.ways("Où est-ce ?", "geoWay", usual, photos, walk, duel);
    }

    /** {@code kind}: 0 photos, 1 walk, 2 duel, which can be either. */
    private Way geo(String name, String line, Way.Art art, String key, int kind, List<GeoSpot> journey, Walks walks) {
        boolean trip = kind != 1 && journey.size() >= GEO_FEWEST, duel = kind == 2;
        SetupScreen.Option ground = setups.option(key + "Ground", "Terrain", 0, trip ? new String[] {"Le monde", "La France", "L'Asie", "Le voyage"} : new String[] {"Le monde", "La France", "L'Asie"}).saying("Où se trouvent les lieux.").brief("le monde", "la France", "l'Asie", "le voyage");
        SetupScreen.Option view = setups.option("geoDuelView", "À voir", prefs.getInt("geoView", 0), "Photo", "Balade").saying("Balade : dans les rues, sur le téléphone.").brief("en photo", "en balade").when(() -> duel && walks.key != null && walks.left() > 0 && ground.index < 3);
        BooleanSupplier walking = () -> kind == 1 || view.useful() && view.index == 1;
        SetupScreen.Option level = setups.option(key + "Level", "Lieux", 0, "Connus", "Mélangés", "Perdus").saying("Connus : grandes villes et sites célèbres.").brief("lieux connus", "lieux mélangés", "lieux perdus").when(() -> ground.index < 3);
        SetupScreen.Option count = setups.option(key + "Rounds", "Manches", 0, "5", "10").saying("Un lieu par manche.").brief("5 manches", "10 manches").when(() -> !duel);
        SetupScreen.Option time = setups.option(key + "Time", "Temps", 1, "30 s", "1 min", "2 min", "Sans limite").saying("Pour chaque photo.").brief("30 s", "1 min", "2 min", "sans limite de temps").when(() -> !walking.getAsBoolean());
        SetupScreen.Option stroll = setups.option(key + "Stroll", "Temps", 1, "2 min", "3 min", "5 min", "Sans limite").saying("Pour chaque lieu.").brief("2 min", "3 min", "5 min", "sans limite de temps").when(walking);
        SetupScreen.Option teams = setups.teams(key + "Teams").saying("Dès trois. Le pion le plus près compte.");
        return new Way(name, line, art, () -> {
            boolean walk = walking.getAsBoolean(), team = teams.index == 1;
            int rounds = duel ? 0 : GEO_ROUNDS[count.index];
            float ms = walk ? WALK_MS[stroll.index] : GEO_MS[time.index];
            host.open(new LobbyScreen(context, look, host, "Où est-ce ?", team ? 3 : duel ? 2 : 1, 8, all -> setups.team(team, all, false, 1,
                    p -> setups.places(p, GeoGame.Ground.values()[ground.index], ground.index == 3 ? journey : null, level.index, rounds, ms, walk ? walks : null, this::places))).backTo(this::places));
        }, view, ground, level, count, time, stroll, teams);
    }

    // ---------------------------------------------------------------- Petits chevaux

    void horses() {
        setups.ways("Petits chevaux", "horsesWay", 1,
                horses("Rapide", "Un seul cheval chacun, et on sort plus vite.", WayArt::quick, "horsesQuick", 0, 1, 1, 1),
                horses("Classique", "Deux chevaux, un 6 pour sortir, l'escalier marche par marche.", WayArt::classic, "horsesClassic", 1, 0, 0, 1),
                horses("Surprises", "Huit cases cachent un bonus ou un mauvais tour.", WayArt::surprises, "horsesFun", 1, 0, 0, 0));
    }

    /** The numbers are what this way starts with: horses, way out, ladder, surprises. */
    private Way horses(String name, String line, Way.Art art, String key, int each, int out, int ladder, int special) {
        SetupScreen.Option horses = setups.option(key + "Each", "Chevaux", each, "1", "2", "4").saying("Chacun. Avec 4, la partie est longue.").brief("1 cheval", "2 chevaux", "4 chevaux");
        SetupScreen.Option exit = setups.option(key + "Out", "Pour sortir", out, "Un 6", "Un 6 ou un 1").saying("Le dé qu'il faut pour quitter l'écurie.").brief("sortie avec un 6", "sortie avec un 6 ou un 1");
        SetupScreen.Option steps = setups.option(key + "Ladder", "Escalier", ladder, "1 à 6", "Libre").saying("1 à 6 : une marche à la fois, au bon chiffre.").brief("escalier de 1 à 6", "escalier libre");
        SetupScreen.Option fun = setups.option(key + "Special", "Surprises", special, "Avec", "Sans").saying("Huit cases avec un bonus ou un malus.").brief("avec surprises", "");
        SetupScreen.Option tv = setups.option(key + "Tv", "Joués par la télé", 0, "Aucun", "1", "2", "3").saying("La partie n'est alors pas classée.").brief("", "1 joué par la télé", "2 joués par la télé", "3 joués par la télé");
        SetupScreen.Option teams = setups.teams(key + "Teams").saying("Deux contre deux, face à face.");
        return new Way(name, line, art, () -> {
            int least = teams.index == 1 ? 4 - tv.index : tv.index > 0 ? 1 : 2;
            setups.gather("Petits chevaux", least, 4 - tv.index, this::horses, people -> setups.team(teams.index == 1, people.with(tv.index), true, 2, p -> {
                HorsesGame.Rules r = new HorsesGame.Rules();
                r.horses = HORSES[horses.index];
                r.oneToo = exit.index == 1;
                r.steps = steps.index == 0;
                r.surprises = fun.index == 0;
                host.open(new HorsesScreen(context, look, host, p, people.size(), r, this::horses));
            }));
        }, horses, exit, steps, fun, tv, teams);
    }
}
