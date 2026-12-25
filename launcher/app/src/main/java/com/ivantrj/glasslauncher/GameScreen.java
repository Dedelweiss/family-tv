package com.ivantrj.glasslauncher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.View;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** One full screen of the games: draws itself with Look and receives the remote's keys. */
abstract class GameScreen extends View {

    interface Host {
        void open(GameScreen screen);
        void openMenu();
        Room room();
        Scores scores();
        /** The game chosen in the menu: its rules can be read from now on, on the TV and the phones. */
        void choose(String game, String art);
        void rules();
        /** The evening under way, or null: a game that ends then leads to its board. */
        Evening evening();
        /** Opens the board of an evening; null ends it. */
        void begin(Evening evening);
    }

    final Look look;
    final Host host;
    private Bitmap scene, oldScene;
    private int hour = -1;
    private long sceneAt;
    private long lastFrame, sentAt;
    private RulesSheet sheet; // the rules, over the screen, which waits
    private Room room; // the phones taking part, or null

    GameScreen(Context context, Look look, Host host) {
        super(context);
        this.look = look;
        this.host = host;
    }

    /** The screen in 1920 x 1080. {@code dt} is the time since the last frame, 50 ms at most. */
    abstract void paint(Canvas c, long now, float dt);

    /** True to keep the frames coming; otherwise the next key redraws. */
    abstract boolean moving();

    /** {@code repeat}: the key is being held. */
    abstract void onKey(int key, boolean repeat);

    abstract void onBack();

    // ---------------------------------------------------------------- the rules

    /** From the activity: the rules, while they are open, take every key. */
    final void receive(int key, boolean repeat) {
        if (sheet != null) {
            if (!repeat) sheet.onKey(key);
        } else if (key == KeyEvent.KEYCODE_MENU) {
            if (!repeat) askRules();
        } else if (key != KeyEvent.KEYCODE_BACK) {
            onKey(key, repeat);
        } else if (!repeat) {
            onBack();
        }
    }

    void askRules() { host.rules(); }

    final void read(String game, String art, List<Rules.Page> pages) {
        if (pages.isEmpty()) return;
        pause();
        sheet = new RulesSheet(look, game, art, pages, () -> sheet = null);
        invalidate();
    }

    /** The pause menu of a game, with its rules after the first answer. */
    final Choices paused(String line, String[] labels, Runnable... actions) {
        List<String> l = new ArrayList<>(Arrays.asList(labels));
        List<Runnable> a = new ArrayList<>(Arrays.asList(actions));
        l.add(1, "Les règles");
        a.add(1, host::rules);
        return new Choices("Pause", line, l.toArray(new String[0]), a.toArray(new Runnable[0]));
    }

    /** The end of a game. During an evening there is only one way: back to its board. */
    final Choices ended(String title, String line, Runnable again, Runnable settings) {
        if (host.evening() != null) return new Choices(title, line, new String[] {"Continuer la soirée"}, host::openMenu);
        return new Choices(title, line, new String[] {"Rejouer", "Changer les réglages", "Quitter"}, again, settings, host::openMenu);
    }

    /** The app leaves the screen. */
    void pause() {}

    /** Called when another screen takes over. */
    void release() {}

    // ---------------------------------------------------------------- phones

    final void play(Room phones) {
        room = phones;
        setKeepScreenOn(phones != null); // nobody touches the remote: no screensaver
    }

    /** What this player's phone shows now; null leaves it as it is. */
    JSONObject phoneView(int player) throws JSONException { return waiting("Regardez la télé", ""); }

    void onPhone(int player, JSONObject m) {}

    /** While something moves, the phones hear of it this often, in ms. */
    int phoneEvery() { return 250; }

    /** Someone sat down, left or came back. */
    void onSeats() {}

    /** A tap on a phone: only the right person, only on the question still on screen. */
    static void answer(Choices asked, int player, JSONObject m) {
        if (asked == null || asked.player != player || m.optInt("id") != asked.id) return;
        if (m.optString("t").equals("pick")) asked.pick(m.optInt("i", -1));
        else if (m.optString("t").equals("side") && asked.sideways != null) asked.sideways.accept(m.optInt("d") < 0 ? -1 : 1);
    }

    static JSONObject waiting(String title, String line) throws JSONException {
        return new JSONObject().put("v", "wait").put("title", title).put("line", line);
    }

    final void refreshPhones() {
        if (room == null) return;
        sentAt = SystemClock.uptimeMillis();
        for (int i = 0; i < room.seats.size(); i++) {
            try {
                JSONObject v = phoneView(i);
                if (v != null) room.show(i, v);
            } catch (JSONException ignored) { // never with these plain values
            }
        }
    }

    /** Changes the time of day, with a fade when a scene is already showing. */
    final void setHour(int h) {
        if (h == hour) return;
        hour = h;
        oldScene = scene;
        scene = look.scene(h);
        sceneAt = SystemClock.uptimeMillis();
        invalidate();
    }

    @Override
    protected final void onDraw(Canvas c) {
        long now = SystemClock.uptimeMillis();
        float dt = Math.min(50, now - lastFrame);
        lastFrame = now;
        c.scale(getWidth() / (float) Look.W, getHeight() / (float) Look.H);
        float fade = oldScene == null ? 1 : Math.min(1, (now - sceneAt) / 1500f);
        if (fade < 1) look.scenery(c, oldScene, 1);
        else oldScene = null;
        if (scene != null) look.scenery(c, scene, fade);
        if (sheet != null) sheet.paint(c, dt); // the game under it does not move
        else {
            paint(c, now, dt);
            Glow.draw(c);
            missing(c);
        }
        boolean more = sheet != null ? sheet.moving() : moving() || Glow.moving();
        if (!more || now - sentAt > phoneEvery()) refreshPhones();
        if (fade < 1 || more) postInvalidateOnAnimation();
    }

    /** The remote can always answer for a phone that is gone. */
    private void missing(Canvas c) {
        if (room == null || !room.playing()) return;
        List<String> names = new ArrayList<>();
        for (Room.Seat s : room.seats) if (!s.here()) names.add(s.name);
        if (names.isEmpty()) return;
        look.rect(c, 0, 1024, Look.W, 56, Look.INK);
        look.say(c, "Téléphone déconnecté : " + String.join(", ", names) + ". La télécommande peut jouer à sa place.", 96, 1062, 30, Look.CREAM, Paint.Align.LEFT);
    }

    /** Moves a value towards its target; the same feel at any frame rate. */
    static float ease(float value, float target, float dt, float ms) {
        float next = target + (value - target) * (float) Math.exp(-dt / ms);
        return Math.abs(next - target) < .003f ? target : next;
    }
}
