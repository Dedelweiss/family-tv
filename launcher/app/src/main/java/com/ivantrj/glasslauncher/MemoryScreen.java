package com.ivantrj.glasslauncher;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;
import android.view.KeyEvent;

import java.util.List;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Memory with the family's photos: the cards. The remote goes round. */
final class MemoryScreen extends GameScreen {

    static final int[] PAIRS = {6, 9, 12};

    private final SharedPreferences prefs;
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Party party;
    private final int players;
    private final int size;   // index in PAIRS
    private final long lookMs; // how long two different cards stay open
    private final Runnable settings;
    private boolean loading;
    private MemoryGame game;        // null until the photos are loaded
    private MemoryBoard board;
    private Choices choices;
    private long hideAt;

    MemoryScreen(Context context, Look look, Host host, Party party, int size, long lookMs, Runnable settings) {
        super(context, look, host);
        this.party = party;
        this.size = size;
        this.lookMs = lookMs;
        this.settings = settings;
        players = party.size();
        prefs = context.getSharedPreferences("games", Context.MODE_PRIVATE);
        int photos = MemoryPhotos.files(context).size();
        setHour(1);
        if (photos < PAIRS[0]) {
            choices = new Choices("Il manque des photos", "Il en faut 6, il y en a " + photos + ". Ajoutez-en depuis Ambiance.",
                    new String[] {"Retour"}, host::openMenu);
        } else {
            deal();
        }
    }

    @Override
    boolean moving() { return game != null && (hideAt > 0 || board.moving()); }

    @Override
    void release() { io.shutdownNow(); }

    private void deal() {
        if (loading) return;
        loading = true;
        choices = null;
        int wanted = PAIRS[size];
        io.execute(() -> {
            List<Bitmap> pictures = MemoryPhotos.load(getContext(), wanted, 280);
            post(() -> dealt(pictures, wanted));
        });
    }

    private void dealt(List<Bitmap> pictures, int wanted) {
        loading = false;
        if (pictures.size() < wanted) {
            game = null;
            choices = new Choices("Photos illisibles", "Certaines photos ne s'ouvrent pas.", new String[] {"Retour"}, host::openMenu);
        } else {
            game = new MemoryGame(wanted, players, new Random());
            board = new MemoryBoard(look, game, pictures, party);
            hideAt = 0;
        }
        invalidate();
    }

    // ---------------------------------------------------------------- drawing

    @Override
    void paint(Canvas c, long now, float dt) {
        if (game == null) {
            if (choices == null) look.title(c, "Un instant", 120, 560, 120, Look.CREAM, Paint.Align.LEFT);
        } else {
            if (hideAt > 0 && now >= hideAt) {
                hideAt = 0;
                game.hide();
            }
            board.draw(c, dt);
        }
        if (choices != null) choices.draw(look, c);
    }

    // ---------------------------------------------------------------- keys

    @Override
    void onKey(int key, boolean repeat) {
        if (choices != null) {
            if (!repeat) choices.onKey(key);
        } else if (loading || game == null) {
            return;
        } else if (key != KeyEvent.KEYCODE_DPAD_CENTER) {
            board.move(key);
        } else if (!repeat && game.flip(board.focus)) {
            Sounds.play("card");
            boolean pair = game.foundBy[board.focus] >= 0;
            if (pair) Sounds.play("match");
            else if (game.waiting()) Sounds.play("miss", .7f, 1);
            if (game.waiting()) hideAt = SystemClock.uptimeMillis() + lookMs;
            if (game.over()) postDelayed(this::finish, 1100);
        }
    }

    @Override
    void onBack() {
        if (loading) return;
        if (game == null) host.openMenu();
        else if (choices != null && !game.over()) choices = null;
        else if (game.over()) host.openMenu();
        else choices = paused("Les cartes restent en place.", new String[] {"Reprendre", "Nouvelle partie", "Quitter"},
                () -> choices = null, settings, host::openMenu);
    }

    private void finish() {
        if (game == null || !game.over()) return;
        Sounds.play("win");
        choices = new Choices(result(), detail(), new String[] {"Rejouer", "Changer les réglages", "Quitter"},
                this::deal, settings, host::openMenu);
        invalidate();
    }

    private String result() {
        if (players == 1) return "Tout trouvé";
        List<Integer> best = game.winners();
        return best.size() == 1 ? party.names[best.get(0)] + " gagne" : "Égalité";
    }

    private String detail() {
        if (players > 1) return game.scores[game.winners().get(0)] + " paires sur " + PAIRS[size] + "." + host.scores().record("memory", party, game.scores);
        String key = "tries" + PAIRS[size];
        int best = prefs.getInt(key, 0);
        if (best > 0 && best <= game.tries) return game.tries + " essais. Votre record : " + best;
        prefs.edit().putInt(key, game.tries).apply();
        return game.tries + " essais, nouveau record";
    }
}
