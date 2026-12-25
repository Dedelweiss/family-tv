package com.ivantrj.glasslauncher;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.KeyEvent;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.List;

/** Chooses a game: four shelves by kind; the one looked at opens, the others stay low with every game in sight. */
final class GamesMenu extends GameScreen {

    private static final class Game {
        final String name, art, line;
        final int color;
        final Runnable play;
        float rise;

        Game(String name, String art, int color, String line, Runnable play) {
            this.name = name;
            this.art = art;
            this.color = color;
            this.line = line;
            this.play = play;
        }
    }

    private static final String[] SHELVES = {"Cartes", "Plateau", "Ensemble", "Casse-tête"};
    private static final int NONE = -1, EVENING = 0, FAMILY = 1, RANKINGS = 2;
    private static final float X = 96, GAMES_X = 366, STEP = 245, W = 224, TOP = 254, LOW = 100, HIGH = 256, GAP = 50;

    private final Runnable quit;
    private final SharedPreferences prefs;
    private final GameSetups setups;
    private final WaySetups ways;
    private final CardSetups cards;
    private final RivalSetups rivals;
    private final Game[][] shelves;
    private final float[] open = new float[SHELVES.length], topRise = new float[3];
    private int shelf, index;
    private int top = NONE; // the block chosen above the games
    private Choices choices;

    GamesMenu(Context context, Look look, Host host, Runnable quit) {
        super(context, look, host);
        this.quit = quit;
        setups = new GameSetups(context, look, host);
        ways = new WaySetups(context, look, host, setups);
        cards = new CardSetups(context, look, host, setups);
        rivals = new RivalSetups(context, look, host, setups);
        prefs = context.getSharedPreferences("games", Context.MODE_PRIVATE);
        shelves = new Game[][] {cards(), board(), together(), puzzles(BlocksScreen.best(prefs))};
        String last = prefs.getString("last", "");
        for (int s = 0; s < shelves.length; s++) for (int i = 0; i < shelves[s].length; i++) if (shelves[s][i].art.equals(last)) {
            shelf = s;
            index = i;
        }
        open[shelf] = 1;
        setHour(3);
    }

    // ---------------------------------------------------------------- the shelves

    private Game[] cards() {
        return new Game[] {
                new Game("Belote", "belote", 0xFFEF4A26, "À quatre, deux contre deux : la télé prend les places vides", cards::belote),
                new Game("Président", "president", 0xFFFFC765, "De trois à six : débarrassez-vous de vos cartes avant les autres", cards::president),
                new Game("Poker", "poker", 0xFF1F8A6A, "De deux à six téléphones, ou seul contre la télé : des jetons, pas d'argent", cards::poker),
                new Game("8 américain", "eights", 0xFF2E86D1, "De deux à six téléphones, ou seul contre la télé", cards::eights),
                new Game("Bataille", "war", 0xFF7A5FE0, "À deux, ou contre la télé : la carte la plus forte ramasse", cards::war),
                new Game("Solitaire", "hearts", 0xFF3AA893, "Seul, ou en course contre la télé", setups::solitaire)};
    }

    private Game[] board() {
        return new Game[] {
                new Game("Nos villes", "hotel", 0xFF86BD68, EstateScreen.saved(getContext()) != null ? "Une partie est en cours" : "De deux à six joueurs : achetez, construisez, ruinez-les", this::estate),
                new Game("L'oie", "goose4", 0xFF2E86D1, "De deux à six joueurs, du départ à la case 40", setups::goose),
                new Game("Petits chevaux", "horse0", 0xFFFFC765, "De deux à quatre joueurs, ou contre la télé", ways::horses),
                new Game("Échecs", "knight1", 0xFFE3D3A2, "Contre la télé, à cinq niveaux, ou à deux", rivals::chess),
                new Game("Bataille navale", "navy", 0xFF2E86D1, "Contre la télé, à cinq niveaux, ou à deux avec vos téléphones", rivals::navy)};
    }

    private Game[] together() {
        return new Game[] {
                new Game("Loups-garous", "wolf", 0xFF3E5C8F, "De quatre à douze téléphones, et la télé raconte la nuit", setups::wolves),
                new Game("Dessin", "pencil", 0xFFFFC765, "De deux à six téléphones : l'un dessine, les autres devinent", setups::draw),
                new Game("Où est-ce ?", "globe", 0xFF3AA893, "De un à huit téléphones : une photo, et chacun la place sur la carte", ways::places),
                new Game("Pong", "pong", 0xFFEF4A26, "De deux à quatre joueurs, chacun son téléphone", rivals::pong),
                new Game("Billard", "billiard", 0xFF86BD68, "Contre la télé, à cinq niveaux, ou à deux", rivals::billiard),
                new Game("Memory", "cards", 0xFF3AA893, "De un à quatre joueurs, avec vos photos", setups::memory)};
    }

    private Game[] puzzles(List<Records.Entry> best) {
        String blocks = best.isEmpty() ? "Un joueur. Le premier record vous attend." : "Un joueur. Record : " + best.get(0).name + ", " + BlocksPainter.points(best.get(0).score) + " points";
        return new Game[] {
                new Game("Sudoku", "sudoku", 0xFF3AA893, "Un joueur : quatre niveaux, une seule solution", setups::sudoku),
                new Game("Mahjong", "mahjong", 0xFFEF4A26, "Un joueur, avec les tuiles d'autrefois ou vos photos", setups::mahjong),
                new Game("Démineur", "mine", 0xFFFFC765, "Un joueur : trouvez les mines sans marcher dessus", setups::mines),
                new Game("Blocs", "blocks", 0xFF7A5FE0, blocks, setups::blocks)};
    }

    /** Those of the game looked at, before choosing it. */
    @Override
    void askRules() {
        if (top == FAMILY || top == RANKINGS || choices != null) return;
        if (top == EVENING) host.choose("Soirée", "trophy");
        else host.choose(chosen().name, chosen().art);
        host.rules();
    }

    private Game chosen() { return shelves[shelf][index]; }

    @Override
    boolean moving() {
        for (int s = 0; s < shelves.length; s++) {
            if (open[s] != (s == shelf ? 1 : 0)) return true;
            for (Game g : shelves[s]) if (g.rise != (g == chosen() && top == NONE ? 1 : 0)) return true;
        }
        for (int i = 0; i < topRise.length; i++) if (topRise[i] != (top == i ? 1 : 0)) return true;
        return false;
    }

    // ---------------------------------------------------------------- drawing

    @Override
    void paint(Canvas c, long now, float dt) {
        look.solidTitle(c, "Jeux", X, 188, 176, Look.INK, 0xFFEF4A26);
        for (int i = 0; i < topRise.length; i++) top(c, i, dt);
        float y = TOP;
        for (int s = 0; s < shelves.length; s++) {
            open[s] = ease(open[s], s == shelf ? 1 : 0, dt, 80);
            float h = LOW + (HIGH - LOW) * open[s];
            y += h;
            look.titleFit(c, SHELVES[s], X, y - h / 2 + 16, 40 + 12 * open[s], 240, Look.alpha(Look.CREAM, .8f + .2f * open[s]), Paint.Align.LEFT);
            for (int i = 0; i < shelves[s].length; i++) if (shelves[s][i] != chosen()) game(c, shelves[s][i], i, y, h, open[s], dt);
            if (s == shelf) game(c, chosen(), index, y, h, open[s], dt); // over its neighbours
            y += GAP;
        }
        String line = top == EVENING ? "Trois ou quatre jeux courts à la suite, un seul classement, un podium à la fin" : top == FAMILY ? "Les prénoms, les pions et les anniversaires" : top == RANKINGS ? "Qui gagne, à quoi, et contre qui" : chosen().line;
        look.say(c, line, X, 1050, 36, Look.CREAM, Paint.Align.LEFT);
        look.say(c, (top == FAMILY || top == RANKINGS ? "" : "☰ règles   ") + (Sounds.on() ? "⏯ couper les sons" : "⏯ remettre les sons") + (Glow.on() ? "   ⏪\uFE0E couper les lueurs" : "   ⏪\uFE0E remettre les lueurs"), Look.W - X, 1050, 30, Look.CREAM, Paint.Align.RIGHT);
        if (choices != null) choices.draw(look, c);
    }

    /** Low, the piece stands before the name; open, under it. */
    private void game(Canvas c, Game g, int i, float floor, float h, float open, float dt) {
        g.rise = ease(g.rise, g == chosen() && top == NONE ? 1 : 0, dt, 75);
        float up = g.rise * open, x = GAMES_X + i * STEP, tall = h + 24 * up, size = 84 + 74 * open + 24 * up, foot = x + 50 + (W / 2 - 50) * open;
        int face = Look.mix(Look.SLAB, g.color, up), ink = Look.readableOn(face);
        look.shadow(c, x, floor, W, 14 + 10 * open + 20 * up);
        look.block(c, x, floor - tall, W, tall, 18, face);
        look.footing(c, foot, floor - 8 - 6 * open, size);
        look.piece(c, g.art, foot, floor - 8 - 6 * open, size);
        String[] words = g.name.length() > 10 ? g.name.split("(?<=[ -])", 2) : new String[] {g.name}; // a long name on two lines
        float text = words.length > 1 ? 27 + 11 * open : 32 + 14 * open, left = x + 98 - 78 * open, room = W - 108 + 68 * open, first = words.length > 1 ? 42 + 4 * open : 56 + 2 * open;
        for (int k = 0; k < words.length; k++) look.titleFit(c, words[k].trim(), left, floor - tall + first + (text + 1) * k, text, room, ink, Paint.Align.LEFT);
    }

    /** Above the games: the evening, the family and its rankings, each with its pieces. */
    private void top(Canvas c, int i, float dt) {
        topRise[i] = ease(topRise[i], top == i ? 1 : 0, dt, 75);
        int face = Look.mix(Look.SLAB, Look.CREAM, topRise[i]), ink = Look.readableOn(face);
        float x = i == EVENING ? 540 : i == FAMILY ? 888 : 1302, w = i == EVENING ? 318 : i == FAMILY ? 384 : 512, y = 98 - 10 * topRise[i];
        look.block(c, x, y, w, 96, 20, face);
        look.title(c, i == EVENING ? "Soirée" : i == FAMILY ? "Famille" : "Classements", x + 26, y + 66, 50, ink, Paint.Align.LEFT);
        if (i == EVENING) {
            look.piece(c, "trophy", x + 254, y + 4, 92);
            return;
        }
        Family family = host.scores().family;
        List<Results.Row> best = host.scores().results.ranking(null, host.scores().ids());
        for (int k = Math.min(i == FAMILY ? 2 : 3, i == FAMILY ? family.people.size() : best.size()) - 1; k >= 0; k--) {
            Family.Person p = i == FAMILY ? family.people.get(k) : family.byId(best.get(k).id);
            look.piece(c, Party.SHAPES[p.shape] + (i == FAMILY ? "04" : "142").charAt(k), x + (i == FAMILY ? 254 : 348) + k * (i == FAMILY ? 78 : 62), y + 4, (i == FAMILY ? 104 : 110) - k * 12);
        }
    }

    @Override
    JSONObject phoneView(int player) throws JSONException { return waiting("Vous êtes à table", "Le jeu se choisit sur la télé."); }

    // ---------------------------------------------------------------- keys

    @Override
    void onKey(int key, boolean repeat) {
        if (choices != null) {
            if (!repeat) choices.onKey(key);
            return;
        }
        if (key == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE && !repeat) Sounds.toggle(getContext());
        else if (key == KeyEvent.KEYCODE_MEDIA_REWIND && !repeat) Glow.toggle(getContext());
        else Sounds.play(key == KeyEvent.KEYCODE_DPAD_CENTER ? "ok" : "tick");
        if (top != NONE) above(key, repeat);
        else if (key == KeyEvent.KEYCODE_DPAD_DOWN) go(shelf + 1);
        else if (key == KeyEvent.KEYCODE_DPAD_UP) {
            if (shelf == 0) top = index < 2 ? EVENING : index < 4 ? FAMILY : RANKINGS; // the one just above
            else go(shelf - 1);
        } else if (key == KeyEvent.KEYCODE_DPAD_LEFT) index = Math.max(0, index - 1);
        else if (key == KeyEvent.KEYCODE_DPAD_RIGHT) index = Math.min(shelves[shelf].length - 1, index + 1);
        else if (key == KeyEvent.KEYCODE_DPAD_CENTER && !repeat) {
            prefs.edit().putString("last", chosen().art).apply();
            host.choose(chosen().name, chosen().art);
            chosen().play.run();
        }
    }

    private void above(int key, boolean repeat) {
        if (key == KeyEvent.KEYCODE_DPAD_DOWN) top = NONE;
        else if (key == KeyEvent.KEYCODE_DPAD_LEFT) top = Math.max(EVENING, top - 1);
        else if (key == KeyEvent.KEYCODE_DPAD_RIGHT) top = Math.min(RANKINGS, top + 1);
        else if (key == KeyEvent.KEYCODE_DPAD_CENTER && !repeat && top == EVENING) {
            host.choose("Soirée", "trophy");
            setups.evening();
        } else if (key == KeyEvent.KEYCODE_DPAD_CENTER && !repeat) host.open(top == FAMILY ? new FamilyScreen(getContext(), look, host) : new ScoresScreen(getContext(), look, host));
    }

    private void go(int to) {
        shelf = Math.max(0, Math.min(shelves.length - 1, to));
        index = Math.min(index, shelves[shelf].length - 1);
    }

    private void estate() {
        if (EstateScreen.saved(getContext()) == null) setups.estate();
        else choices = new Choices("Nos villes", "Une partie est en cours.",
                new String[] {"La reprendre à la télécommande", "La reprendre avec les téléphones", "Nouvelle partie"},
                () -> resume(false), () -> resume(true), setups::estate);
    }

    private void resume(boolean withPhones) {
        Context c = getContext();
        EstateGame g = EstateScreen.saved(c);
        int n = g.names.length;
        if (withPhones) setups.phones("Nos villes", n, n, null, p -> host.open(new EstateScreen(c, look, host, g, p.seatedAs(g.names))));
        else host.open(new EstateScreen(c, look, host, g, Party.resumed(host.scores().family, g.names, EstateScreen.savedShapes(c, n))));
    }

    @Override
    void onBack() {
        if (choices != null) choices = null;
        else quit.run();
    }
}
