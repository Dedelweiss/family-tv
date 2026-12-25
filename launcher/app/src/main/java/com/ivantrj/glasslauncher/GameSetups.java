package com.ivantrj.glasslauncher;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Random;
import java.util.function.Consumer;

/** From the menu to the first turn: the settings of each game, then who plays. The settings are kept. */
final class GameSetups {

    private static final int[] BLOCKS_LEVELS = {1, 4, 7, 10};
    private static final int[] DRAW_SECONDS = {60, 90, 120}, ESTATE_LIMITS = {15, 30, 0}, ESTATE_MONEY = {1000, 1500, 2500};
    private static final int[] LOOK_MS = {900, 1500, 3000};

    private final Context context;
    private final Look look;
    private final GameScreen.Host host;
    private final SharedPreferences prefs;

    GameSetups(Context context, Look look, GameScreen.Host host) {
        this.context = context;
        this.look = look;
        this.host = host;
        prefs = context.getSharedPreferences("games", Context.MODE_PRIVATE);
    }

    SetupScreen.Option option(String key, String name, int usual, String... values) {
        SetupScreen.Option o = new SetupScreen.Option(key, name, prefs.getInt(key, usual), values);
        o.usual = usual;
        return o;
    }

    void ways(String title, String key, int usual, Way... ways) { host.open(new WaysScreen(context, look, host, prefs, title, key, usual, ways)); }

    /** {@code art}: the piece that stands by the title. */
    private void open(String art, String title, String line, Runnable start, SetupScreen.Option... options) { host.open(setup(art, title, line, start, options)); }

    SetupScreen setup(String art, String title, String line, Runnable start, SetupScreen.Option... options) {
        return new SetupScreen(context, look, host, art, title, line, () -> {
            SharedPreferences.Editor e = prefs.edit();
            for (SetupScreen.Option o : options) e.putInt(o.key, o.index);
            e.apply();
            start.run();
        }, options);
    }

    void phones(String title, int min, int max, Runnable back, Consumer<Party> start) { gather(true, title, min, max, back, start); }

    /** Phones say who plays; with the remote, the family is on the screen. {@code back}: the settings, or null for the menu. */
    void gather(boolean withPhones, String title, int min, int max, Runnable back, Consumer<Party> start) {
        if (withPhones) host.open(new LobbyScreen(context, look, host, title, min, max, start).backTo(back));
        else host.open(new PeopleScreen(context, look, host, title, min, max, start).backTo(back));
    }

    /** The same, with one more way to go from the remote to the phones and back; the last one is kept. */
    void gather(String title, int min, int max, Runnable back, Consumer<Party> start) {
        boolean phones = prefs.getInt("control", 0) == 1;
        Runnable other = () -> {
            prefs.edit().putInt("control", phones ? 0 : 1).apply();
            gather(title, min, max, back, start);
        };
        if (phones) host.open(new LobbyScreen(context, look, host, title, min, max, start).backTo(back).beside("À la télécommande", other));
        else host.open(new PeopleScreen(context, look, host, title, min, max, start).backTo(back).beside("Avec les téléphones", other));
    }

    SetupScreen.Option teams(String key) { return option(key, "Équipes", 0, "Sans", "Avec").brief("", "en équipes").saying("On les compose juste après."); }

    /** {@code pairs}: two against two. {@code least}: people in a team. */
    void team(boolean on, Party p, boolean pairs, int least, Consumer<Party> start) {
        if (on) host.open(new TeamsScreen(context, look, host, p, pairs, least, start));
        else start.accept(p);
    }

    // ---------------------------------------------------------------- the games

    void draw() {
        SetupScreen.Option each = option("drawEach", "Dessins", 1, "1", "2", "3").saying("Pour chacun."), time = option("drawTime", "Temps", 1, "1 min", "1 min 30", "2 min").saying("Pour chaque dessin."), teams = teams("drawTeams").saying("Dès quatre. Qui trouve marque pour son équipe.");
        open("pencil", "Dessin", "L'un dessine, les autres devinent sur leur téléphone.", () -> phones("Dessin", teams.index == 1 ? 4 : 2, 6, this::draw,
                all -> team(teams.index == 1, all, false, 2, p -> host.open(new DrawScreen(context, look, host, p.team == null ? p : p.alternated(), each.index + 1, DRAW_SECONDS[time.index] * 1000, this::draw)))), each, time, teams);
    }

    void places(Party p, GeoGame.Ground ground, java.util.List<GeoSpot> journey, int level, int rounds, float ms, Walks walks, Runnable settings) {
        java.util.List<GeoSpot> spots = journey != null ? journey : GeoPhotos.world(context);
        spots.removeIf(s -> !ground.takes(s) || journey == null && (level == 0 ? s.level != 1 : level == 2 && s.level == 1));
        host.open(new GeoScreen(context, look, host, p, ground, spots, rounds, ms, walks, settings));
    }

    // ---------------------------------------------------------------- the evening

    void evening() {
        SetupScreen.Option count = option("eveningGames", "Jeux", 1, "3", "4").saying("Des jeux courts, à la suite."), last = option("eveningLast", "Dernier jeu", 0, "Double", "Normal").saying("Double : tout peut encore changer.");
        open("trophy", "Soirée", "Des jeux courts à la suite, un seul classement, et un podium à la fin.", () -> phones("Soirée", 2, 6, this::evening,
                p -> host.begin(new Evening(p, count.index + 3, last.index == 0, new Random()))), count, last);
    }

    void blocks() {
        SetupScreen.Option level = option("blocksLevel", "Niveau", 0, "1", "4", "7", "10").saying("Celui du départ.");
        SetupScreen.Option pace = option("blocksPace", "Rythme", 0, "Classique", "Détente").saying("En détente, la vitesse ne change jamais.");
        open("blocks", "Blocs", "Détente : la vitesse ne change jamais, et le score n'est pas classé.",
                () -> host.open(new BlocksScreen(context, look, host, BLOCKS_LEVELS[level.index], pace.index == 1)), level, pace);
    }

    /** The cards depend on how many play: the phones come first. */
    void wolves() {
        phones("Loups-garous", WolfDeck.MIN, WolfDeck.MAX, null, p -> host.open(new WolfCardsScreen(context, look, host, p, this::wolves)));
    }

    void memory() {
        int photos = MemoryPhotos.files(context).size(), sizes = 1;
        while (sizes < MemoryScreen.PAIRS.length && MemoryScreen.PAIRS[sizes] <= photos) sizes++;
        String[] pairs = new String[sizes];
        for (int i = 0; i < sizes; i++) pairs[i] = String.valueOf(MemoryScreen.PAIRS[i]);
        SetupScreen.Option size = option("size", "Paires", 0, pairs).saying("Des photos de la télé."), time = option("memoryLook", "Cartes visibles", 1, "Peu", "Normal", "Longtemps").saying("Le temps de regarder une paire ratée.");
        open("cards", "Memory", sizes < MemoryScreen.PAIRS.length ? photos + " photos sur la télé : ajoutez-en pour jouer avec plus de paires."
                : "Une paire trouvée : on rejoue. Sinon, passez la télécommande.", () -> gather(false, "Memory", 1, 4, this::memory,
                p -> host.open(new MemoryScreen(context, look, host, p, size.index, LOOK_MS[time.index], this::memory))), size, time);
    }

    private void alone(String title, Runnable back, Consumer<Party> start) { gather(false, title, 1, 1, back, start); }

    void solitaire() {
        SetupScreen.Option rival = option("soliRival", "La télé joue", 2, SolitaireScreen.RIVALS).saying("Elle a les mêmes cartes, et fait la course."), each = option("soliDraw", "Pioche", 0, "1", "3").saying("Cartes à la fois.");
        open("hearts", "Solitaire", "Chaque donne peut être gagnée.", () -> alone("Solitaire", this::solitaire,
                p -> host.open(new SolitaireScreen(context, look, host, p, each.index == 0 ? 1 : 3, rival.index, this::solitaire))), rival, each);
    }

    void mahjong() {
        int photos = MemoryPhotos.files(context).size();
        String[] kinds = photos < MahjongScreen.FEWEST ? new String[] {"Classiques", "Figurines"} : new String[] {"Classiques", "Figurines", "Nos photos"};
        SetupScreen.Option kind = option("mahjongFaces", "Tuiles", 0, kinds).saying("Ce qu'on voit dessus."), size = option("mahjongSize", "Taille", 0, "72 tuiles", "144 tuiles").saying("144 : la tortue.");
        open("mahjong", "Mahjong", photos < MahjongScreen.FEWEST ? "Avec six photos sur la télé, on peut aussi jouer avec elles." : "Deux tuiles pareilles et libres sur un côté s'en vont.", () -> alone("Mahjong", this::mahjong,
                p -> host.open(new MahjongScreen(context, look, host, p, size.index == 1, kind.index, this::mahjong))), kind, size);
    }

    void mines() {
        SetupScreen.Option level = option("minesLevel", "Niveau", 0, MinesScreen.LEVELS).saying("La taille du champ et le nombre de mines.");
        open("mine", "Démineur", "Un chiffre dit combien de mines touchent sa case.", () -> alone("Démineur", this::mines,
                p -> host.open(new MinesScreen(context, look, host, p, level.index, this::mines))), level);
    }

    void sudoku() {
        SetupScreen.Option level = option("sudokuLevel", "Niveau", 0, SudokuScreen.LEVELS).saying("Plus il monte, moins il y a de chiffres."), told = option("sudokuErrors", "Erreurs", 0, "Signalées", "Cachées").saying("Signalées : en rouge, et 50 points de moins.");
        open("sudoku", "Sudoku", "Chaque grille a une seule solution. Avant Expert, aucune ne demande de deviner.", () -> alone("Sudoku", this::sudoku,
                p -> host.open(new SudokuScreen(context, look, host, p, level.index, told.index == 0, this::sudoku))), level, told);
    }

    void goose() {
        SetupScreen.Option end = option("gooseEnd", "Arrivée", 0, "Pile dessus", "Dès l'arrivée").saying("Pile : si le dé en donne trop, on recule.");
        SetupScreen.Option dares = option("gooseDares", "Gages", 0, "Avec", "Sans").saying("Sur certaines cases, un petit défi.");
        open("goose4", "Jeu de l'oie", "En route : l'arrivée est " + OurPlaces.now().end().at() + ", sur la case 40.", () -> gather("Jeu de l'oie", 2, 6, this::goose,
                p -> host.open(new GooseScreen(context, look, host, p, end.index == 0, dares.index == 0))), end, dares);
    }

    void estate() {
        SetupScreen.Option limit = option("estateLimit", "Tours", 0, "15", "30", "Sans fin").saying("Sans fin : jusqu'au dernier en jeu.");
        SetupScreen.Option money = option("estateMoney", "Argent au départ", 1, "1000 €", "1500 €", "2500 €").saying("Pour chacun.");
        open("hotel", "Nos villes", "À la fin des tours, le plus riche gagne. Sans limite, le dernier en jeu.",
                () -> gather("Nos villes", 2, 6, this::estate, p -> host.open(new EstateScreen(context, look, host, newEstate(context, p.names), p))),
                limit, money);
    }

    /** With the settings of the last game. */
    static EstateGame newEstate(Context context, String[] names) {
        SharedPreferences prefs = context.getSharedPreferences("games", Context.MODE_PRIVATE);
        EstateGame g = new EstateGame(names, ESTATE_LIMITS[prefs.getInt("estateLimit", 0)], new Random());
        java.util.Arrays.fill(g.money, ESTATE_MONEY[prefs.getInt("estateMoney", 1)]);
        return g;
    }
}
