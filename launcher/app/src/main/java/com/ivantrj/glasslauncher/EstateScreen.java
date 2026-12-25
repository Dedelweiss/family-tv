package com.ivantrj.glasslauncher;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.Random;

import static com.ivantrj.glasslauncher.EstateBoard.SQUARES;

/** Nos villes on screen. The game is saved before each turn: a long one can go on tomorrow. */
final class EstateScreen extends GameScreen implements EstateMenus.Host {

    private static final String SAVED = "estate";

    private final SharedPreferences prefs;
    private final Dice dice = new Dice(2);
    private final Walker walker = new Walker();
    private final EstatePainter painter;
    private final EstateMenus menus;
    private final EstateGame game;
    private final Party party;
    private Choices choices, pause;
    private boolean inSubMenu; // Back returns to the turn's menu
    private int lit = -1;      // the square the question is about

    /** The pawns of the saved game. */
    static int[] savedShapes(Context context, int players) {
        String s = context.getSharedPreferences("games", Context.MODE_PRIVATE).getString("estateShapes", "");
        int[] shapes = new int[players];
        for (int i = 0; i < players; i++) shapes[i] = s.matches("[0-9a-k]{" + players + "}") ? Character.digit(s.charAt(i), 36) : i;
        return shapes;
    }

    static EstateGame saved(Context context) {
        String s = context.getSharedPreferences("games", Context.MODE_PRIVATE).getString(SAVED, "");
        return EstateSave.read(s, new Random());
    }

    EstateScreen(Context context, Look look, Host host, EstateGame game, Party party) {
        super(context, look, host);
        prefs = context.getSharedPreferences("games", Context.MODE_PRIVATE);
        this.game = game;
        this.party = party;
        play(party.room);
        painter = new EstatePainter(look, party);
        menus = new EstateMenus(game, this);
        StringBuilder shapes = new StringBuilder();
        for (int s : party.shapes) shapes.append(Integer.toString(s, 36));
        prefs.edit().putString("estateShapes", shapes.toString()).apply();
        startTurn();
    }

    // ---------------------------------------------------------------- time

    @Override
    boolean moving() { return pause == null && (dice.moving() || walker.walking() || painter.moving(game)); }

    @Override
    void paint(Canvas c, long now, float dt) {
        if (pause == null) {
            if (dice.step(dt)) rolled();
            else if (walker.step(dt)) landed();
        }
        painter.draw(c, game, dice, walker, choices == null ? -1 : lit, dt);
        if (choices != null) painter.drawChoices(c, choices);
        if (pause != null) pause.draw(look, c);
    }

    // ---------------------------------------------------------------- a turn

    private void startTurn() {
        // The light follows the game: one more hour every four rounds
        setHour(Math.min(Look.HOURS - 2, (game.round - 1) / 4));
        if (game.over()) {
            finish();
            return;
        }
        prefs.edit().putString(SAVED, EstateSave.write(game)).apply();
        menus.turn();
    }

    @Override
    public void roll() {
        choices = null;
        dice.roll();
    }

    private void rolled() {
        int from = game.pos[game.turn];
        if (game.roll(dice.value(0), dice.value(1))) {
            int to = game.pos[game.turn];
            settle(() -> walk(from, to));
        } else {
            boolean three = game.jail[game.turn] == 3;
            tell(three ? "Trois doubles de suite" : "Toujours en prison",
                    three ? "Trop rapide : direction la prison." : "Pas de double cette fois.", this::endTurn);
        }
    }

    private void walk(int from, int to) {
        int n = (to - from + EstateBoard.SIZE) % EstateBoard.SIZE;
        int[] path = new int[n == 0 ? EstateBoard.SIZE : n];
        for (int i = 0; i < path.length; i++) path[i] = (from + i + 1) % EstateBoard.SIZE;
        choices = null;
        walker.start(from, path);
        invalidate();
    }

    private void landed() {
        int at = game.pos[game.turn];
        String text = game.land();
        lit = at;
        if (game.offer >= 0) {
            menus.offer(at);
        } else if (game.goTo >= 0) {
            tell("Carte", text, () -> {
                int to = game.goTo;
                game.travel(to);
                walk(at, to);
            });
        } else if (text.isEmpty()) {
            endTurn();
        } else {
            tell(SQUARES[at].name, text, () -> settle(this::endTurn));
        }
    }

    /** Debts first, then what a ruined player left to the bank, then the game goes on. */
    @Override
    public void settle(Runnable then) {
        if (!game.debts.isEmpty()) menus.debt(then);
        else if (!game.toAuction.isEmpty()) menus.auction(game.toAuction.remove(), () -> settle(then));
        else if (game.out[game.turn] || game.alive() <= 1) endTurn();
        else then.run();
    }

    @Override
    public void endTurn() {
        choices = null;
        lit = -1;
        game.next();
        startTurn();
        invalidate();
    }

    private void finish() {
        prefs.edit().remove(SAVED).apply();
        int w = game.winner();
        String line = game.alive() == 1 ? "Tous les autres ont fait faillite."
                : "Argent, biens et bâtiments : " + BlocksPainter.points(game.worth(w)) + " €.";
        line += host.scores().record("villes", party, game.standing());
        choices = new Choices(game.names[w] + " gagne", line, new String[] {"Rejouer", "Quitter"},
                () -> host.open(new EstateScreen(getContext(), look, host, GameSetups.newEstate(getContext(), game.names), party)),
                host::openMenu).by(w);
    }

    // ---------------------------------------------------------------- questions (EstateMenus.Host)

    @Override
    public void ask(Choices c, boolean subMenu, int square) {
        choices = c;
        inSubMenu = subMenu;
        lit = square;
        invalidate();
    }

    private void tell(String title, String text, Runnable then) {
        ask(new Choices(title, text, new String[] {"Continuer"}, then).by(game.turn), false, game.pos[game.turn]);
    }

    // ---------------------------------------------------------------- phones

    @Override
    void onPhone(int player, JSONObject m) { if (pause == null && !dice.rolling() && !walker.walking()) answer(choices, player, m); }

    @Override
    JSONObject phoneView(int player) throws JSONException {
        JSONObject v;
        if (pause != null) v = waiting("Pause", "La partie reprend depuis la télé.");
        else if (game.out[player]) v = waiting("Vous avez fait faillite", "Regardez les autres se ruiner.");
        else if (choices != null && choices.player == player) v = choices.forPhone();
        else {
            int busy = choices != null && choices.player >= 0 ? choices.player : game.turn;
            v = waiting(busy == player ? "Regardez la télé" : "Au tour de " + game.names[busy], "");
        }
        JSONArray owned = new JSONArray();
        for (int i : game.property.ownedBy(player)) {
            int group = SQUARES[i].group, built = game.property.buildings[i];
            String note = game.property.mortgaged[i] ? "hypothéqué" : "loyer " + game.property.rent(i) + " €"
                    + (built == EstateBoard.HOTEL ? ", hôtel" : built > 0 ? ", " + built + (built > 1 ? " maisons" : " maison") : "");
            owned.put(new JSONObject().put("name", SQUARES[i].name).put("note", note)
                    .put("color", String.format("#%06x", 0xFFFFFF & (group < 0 ? Look.CREAM : EstatePainter.CITY_COLORS[group]))));
        }
        return v.put("score", BlocksPainter.points(game.money[player]) + " €").put("owned", owned);
    }

    // ---------------------------------------------------------------- keys

    @Override
    void onKey(int key, boolean repeat) {
        boolean side = key == android.view.KeyEvent.KEYCODE_DPAD_LEFT || key == android.view.KeyEvent.KEYCODE_DPAD_RIGHT;
        if (repeat && !side) return;
        if (pause != null) pause.onKey(key);
        else if (choices != null && !dice.rolling() && !walker.walking()) choices.onKey(key);
    }

    @Override
    void onBack() {
        if (pause != null) pause = null;
        else if (inSubMenu) menus.turn();
        else pause = paused("La partie est gardée : vous la retrouverez au début de ce tour.",
                    new String[] {"Reprendre", "Quitter"}, () -> pause = null, host::openMenu);
    }
}
