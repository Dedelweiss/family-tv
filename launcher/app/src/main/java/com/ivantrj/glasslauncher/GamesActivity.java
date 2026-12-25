package com.ivantrj.glasslauncher;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;

import org.json.JSONObject;

/**
 * The family games. Its own task: the Home button leaves a game paused, and the Jeux tile
 * comes back to it.
 */
public class GamesActivity extends Activity implements GameScreen.Host {

    static final String FAMILY = "family"; // opens the people first, for their birthdays

    private Look look;
    private Scores scores;
    private GameScreen screen;
    private String game, art; // chosen in the menu, or null
    private Evening evening; // several games in a row, or null
    private Room room; // opened by the first game played with phones, kept from game to game

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        look = new Look(this);
        OurPlaces.load(this);
        Sounds.open(this);
        Glow.open(this);
        scores = new Scores(this);
        scores.heard = values -> { if (evening != null) evening.heard(values); };
        openMenu();
        onNewIntent(getIntent());
    }

    /** A game left with Home is not lost for that: it is only shown over an idle menu. */
    @Override
    protected void onNewIntent(android.content.Intent intent) {
        super.onNewIntent(intent);
        if (intent.getBooleanExtra(FAMILY, false) && screen instanceof GamesMenu) open(new FamilyScreen(this, look, this));
        setIntent(new android.content.Intent());
    }

    @Override
    public Room room() {
        if (room == null) {
            room = new Room(this, new Handler(Looper.getMainLooper()), scores);
            room.game = game;
            room.setListener(new Room.Listener() {
                @Override public void onSeats() { screen.onSeats(); screen.refreshPhones(); screen.invalidate(); }
                @Override public void onPhone(int seat, JSONObject m) { screen.onPhone(seat, m); screen.invalidate(); }
            });
        }
        return room;
    }

    @Override
    public Scores scores() { return scores; }

    @Override
    public void choose(String game, String art) {
        this.game = game;
        this.art = art;
        if (room != null) room.game = game;
    }

    @Override
    public void rules() { if (game != null) screen.read(game, art, Rules.of(getAssets(), game)); }

    @Override
    public Evening evening() { return evening; }

    @Override
    public void begin(Evening evening) {
        this.evening = evening;
        openMenu();
    }

    /** During an evening the menu is its board, and the door stays closed: the same people play every game. */
    @Override
    public void openMenu() {
        choose(null, null);
        look.forget(); // the pictures of the last game
        if (evening != null) {
            GameSetups setups = new GameSetups(this, look, this);
            open(new EveningScreen(this, look, this, game -> new EveningSetups(this, look, this, setups).play(game, evening.party), game -> new EveningSetups(this, look, this, setups).tune(game)));
            screen.refreshPhones();
            return;
        }
        if (room != null) room.reopen();
        open(new GamesMenu(this, look, this, this::finish));
        if (room != null) screen.play(room);
        screen.refreshPhones();
    }

    @Override
    public void open(GameScreen next) {
        if (screen != null) screen.release();
        screen = next;
        setContentView(next);
    }

    @Override
    protected void onPause() {
        super.onPause();
        screen.pause();
    }

    /** Leaving the games closes the door; coming back, the phones find their seats again. */
    @Override
    protected void onStop() {
        super.onStop();
        look.forget();
        if (room != null) room.stop();
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (room != null) room.start();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        screen.release();
        Sounds.close();
        if (room != null) room.stop();
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        int key = e.getKeyCode() == KeyEvent.KEYCODE_ENTER ? KeyEvent.KEYCODE_DPAD_CENTER : e.getKeyCode();
        boolean ours = key >= KeyEvent.KEYCODE_DPAD_UP && key <= KeyEvent.KEYCODE_DPAD_CENTER || key == KeyEvent.KEYCODE_BACK
                || key == KeyEvent.KEYCODE_MENU || key == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE || key == KeyEvent.KEYCODE_MEDIA_FAST_FORWARD
                || key == KeyEvent.KEYCODE_MEDIA_REWIND && screen instanceof GamesMenu;
        if (!ours) return super.dispatchKeyEvent(e);
        if (e.getAction() == KeyEvent.ACTION_DOWN) {
            screen.receive(key, e.getRepeatCount() > 0);
            screen.invalidate();
        }
        return true;
    }
}
