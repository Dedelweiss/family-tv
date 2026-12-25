package com.ivantrj.glasslauncher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.KeyEvent;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** The goose game on screen: the die, the walk, and what each square asks. */
final class GooseScreen extends GameScreen {

    private static final int PHOTO_SIDE = 640;

    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final List<WeatherData.City> cities;
    private final List<String> dares = new ArrayList<>();
    private final List<Bitmap> photos = new ArrayList<>();
    private final Dice dice = new Dice(1);
    private final Walker walker = new Walker();
    private final GoosePainter painter;
    private final Party party;
    private final boolean exact, withDares;
    private GooseGame game;
    private Choices rollAsk; // for the phone: on the TV, the die asks
    private Choices choices, pause;
    private Bitmap photo;       // beside the question
    private Runnable onArrival; // after the current walk
    private int nextDare, nextPhoto;

    GooseScreen(Context context, Look look, Host host, Party party, boolean exact, boolean withDares) {
        super(context, look, host);
        this.exact = exact;
        this.withDares = withDares;
        cities = WeatherData.parse(OurPlaces.now().weather());
        game = new GooseGame(party.size(), exact);
        painter = new GoosePainter(look, cities, party.names, withDares);
        this.party = party;
        play(party.room);
        readyToRoll();
        loadDares();
        io.execute(this::loadRest);
        setHour(2);
    }

    /** The family's own list (configure.sh gages) wins over the one in the app. */
    private void loadDares() {
        File own = new File(getContext().getFilesDir(), "gages.txt");
        try (InputStream in = own.isFile() ? new FileInputStream(own) : getContext().getAssets().open("gages.txt");
             BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            for (String line; (line = r.readLine()) != null; ) {
                line = line.trim();
                if (!line.isEmpty() && !line.startsWith("#")) dares.add(line);
            }
        } catch (IOException ignored) {
        }
        if (dares.isEmpty()) dares.add("Inventez un gage pour la personne à votre gauche.");
        Collections.shuffle(dares);
    }

    private void loadRest() {
        List<Bitmap> found = MemoryPhotos.load(getContext(), 8, PHOTO_SIDE);
        JSONArray weather = WeatherData.fetch(WeatherData.url(cities));
        post(() -> {
            photos.addAll(found);
            if (weather != null) WeatherData.apply(cities, weather);
            invalidate();
        });
    }

    @Override
    void release() { io.shutdownNow(); }

    // ---------------------------------------------------------------- time

    @Override
    boolean moving() { return pause == null && (dice.moving() || walker.walking() || painter.moving(game)); }

    @Override
    void paint(Canvas c, long now, float dt) {
        if (pause == null) {
            if (dice.step(dt)) walk(game.path(dice.value(0)), this::arrive);
            else if (walker.step(dt)) onArrival.run();
        }
        painter.draw(c, game, dice, walker, choices == null && !dice.rolling() && !walker.walking(), dt);
        if (pause != null) pause.draw(look, c);
        else if (choices != null && photo != null) painter.drawPhoto(c, photo, choices);
        else if (choices != null) choices.draw(look, c);
    }

    private void walk(int[] path, Runnable then) {
        walker.start(game.here(), path);
        if (path.length == 0) {
            then.run();
            return;
        }
        game.jump(path[path.length - 1]);
        onArrival = then;
    }

    // ---------------------------------------------------------------- squares

    private void arrive() {
        String who = party.names[game.turn];
        switch (GooseGame.kind(game.here())) {
            case END:
                String stand = host.scores().record("oie", party, game.pos);
                ask(who + " arrive " + OurPlaces.now().end().at(), "La partie est gagnée !" + stand, new String[] {"Rejouer", "Quitter"},
                        () -> { choices = null; game = new GooseGame(party.size(), exact); readyToRoll(); }, host::openMenu);
                break;
            case GOOSE: tell("Une oie !", "Vous avancez encore de " + dice.value(0) + ".", () -> walk(game.path(dice.value(0)), this::arrive)); break;
            case BRIDGE: tell(OurPlaces.now().bridge, "Vous traversez " + OurPlaces.now().town(1).name + " : avancez jusqu'à la case " + GooseGame.BRIDGE_TO + ".", () -> jump(GooseGame.BRIDGE_TO)); break;
            case PLANE: tell("Avion raté", "La porte est fermée : retournez à la case " + GooseGame.PLANE_TO + ".", () -> jump(GooseGame.PLANE_TO)); break;
            case SLEEP:
                game.skips[game.turn] = true;
                tell("Grasse matinée", "Vous passez votre prochain tour.", this::endTurn);
                break;
            case CITY: city(GooseGame.city(game.here())); break;
            case DARE: dare(); break;
            case PHOTO: showPhoto(); break;
            default: endTurn(); break;
        }
    }

    private void city(OurPlaces.Town town) {
        String name = town.name;
        WeatherData.City city = null;
        for (WeatherData.City c : cities) if (c.name.equals(name)) city = c;
        if (city == null || !city.loaded()) {
            tell(name, "La météo n'est pas arrivée : profitez de la vue.", this::endTurn);
        } else if (WeatherData.isWet(city.code)) {
            game.skips[game.turn] = true;
            tell("Il pleut " + town.at(), "Vous restez à l'abri : passez votre prochain tour.", this::endTurn);
        } else if (city.code <= 2) {
            game.again = true;
            tell("Beau temps " + town.at(), Math.round(city.temp) + "° en ce moment : vous rejouez.", this::endTurn);
        } else {
            tell(name + ", " + Math.round(city.temp) + "°", "Pas de pluie en ce moment : rien ne vous retient.", this::endTurn);
        }
    }

    private void dare() {
        if (!withDares) {
            endTurn();
            return;
        }
        String text = dares.get(nextDare++ % dares.size());
        ask("Gage", text, new String[] {"Réussi : avancez de 2", "Raté : reculez de 2"}, () -> steps(2), () -> steps(-2));
    }

    private void showPhoto() {
        if (photos.isEmpty()) {
            dare();
            return;
        }
        photo = photos.get(nextPhoto++ % photos.size());
        ask("Souvenir", "Où et quand a été prise cette photo ? Les autres jugent la réponse.",
                new String[] {"Bien répondu : avancez de 2", "Aucune idée : reculez de 1"}, () -> steps(2), () -> steps(-1));
    }

    private void steps(int n) {
        choices = null;
        photo = null;
        walk(game.path(n), () -> {
            if (game.over()) arrive();
            else endTurn();
        });
    }

    private void jump(int square) { walk(new int[] {square}, this::endTurn); }

    private void tell(String title, String text, Runnable then) {
        ask(title, text, new String[] {"Continuer"}, () -> { choices = null; then.run(); });
    }

    private void ask(String title, String text, String[] labels, Runnable... actions) {
        choices = new Choices(title, text, labels, actions).by(game.turn);
        invalidate();
    }

    private void endTurn() {
        game.next();
        readyToRoll();
        invalidate();
    }

    private void readyToRoll() {
        rollAsk = new Choices("À vous", "Case " + game.here() + ".", new String[] {"Lancer le dé"}, dice::roll).by(game.turn);
    }

    // ---------------------------------------------------------------- phones

    private Choices asked() {
        if (pause != null || dice.rolling() || walker.walking()) return null;
        return choices != null ? choices : rollAsk;
    }

    @Override
    void onPhone(int player, JSONObject m) { answer(asked(), player, m); }

    @Override
    JSONObject phoneView(int player) throws JSONException {
        Choices c = asked();
        JSONObject v = c != null && c.player == player ? c.forPhone()
                : waiting(player == game.turn ? "Regardez la télé" : "Au tour de " + party.names[game.turn], "");
        return v.put("score", "case " + game.pos[player]);
    }

    // ---------------------------------------------------------------- keys

    @Override
    void onKey(int key, boolean repeat) {
        if (repeat) return;
        if (pause != null) pause.onKey(key);
        else if (dice.rolling() || walker.walking()) return;
        else if (choices != null) choices.onKey(key);
        else if (key == KeyEvent.KEYCODE_DPAD_CENTER) dice.roll();
    }

    @Override
    void onBack() {
        if (pause != null) pause = null;
        else pause = paused("Les pions restent en place.", new String[] {"Reprendre", "Quitter"},
                () -> pause = null, host::openMenu);
    }
}
