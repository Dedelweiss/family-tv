package com.ivantrj.glasslauncher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;
import android.view.KeyEvent;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * A card game where each has a secret hand: on the phones, or on the TV for one person with the remote.
 * The players after the people are played by the TV. A game says whose turn it is and what may be done.
 */
abstract class CardScreen extends GameScreen {

    private static final int NEWS = 5, REST_MS = 1500;

    final Party party;
    final int people;
    final CardTable table;
    final List<String> news = new ArrayList<>();
    private final Runnable settings;
    /** What the person playing may do: cards, buttons, and perhaps one more question about a card. */
    private List<Integer> can;
    private Choices ask, question, choices, pause;
    private String[] buttons = {};
    private String line = "";
    private int chosen;
    private float wait;
    private Runnable then;
    private long overAt;

    CardScreen(Context context, Look look, Host host, Party party, int people, Runnable settings) {
        super(context, look, host);
        this.party = party;
        this.people = people;
        this.settings = settings;
        table = new CardTable(look, party);
        play(party.room);
    }

    abstract void begin();

    abstract int turn();

    /** In the order it is shown. */
    abstract List<Integer> hand(int player);

    /** A card that may be played was chosen by a person. */
    abstract void choose(int card);

    abstract void table(Canvas c, float dt);

    abstract String score(int player);

    // ---------------------------------------------------------------- for the games

    final boolean tv() { return turn() >= people; }

    final void after(float ms, Runnable what) {
        wait = ms;
        then = what;
        invalidate();
    }

    /** It is a person's turn. {@code line} is for their phone. */
    final void askTurn(String line, List<Integer> can, String[] buttons, Runnable... acts) {
        this.line = line;
        this.can = can;
        this.buttons = buttons;
        ask = new Choices("À vous", "", buttons, acts).by(turn());
        chosen = 0; // the first card that may be played, or the first button
        List<Integer> hand = hand(turn());
        while (chosen < hand.size() && !can.contains(hand.get(chosen))) chosen++;
        invalidate();
    }

    final void question(String title, String text, String[] labels, Runnable... acts) {
        question = new Choices(title, text, labels, acts).by(turn());
        invalidate();
    }

    /** Before the turn changes: nobody may answer any more. */
    final void answered() {
        ask = question = null;
        can = null;
        buttons = new String[0];
        line = "";
    }

    final void say(String what) {
        news.add(0, what);
        while (news.size() > NEWS) news.remove(NEWS);
    }

    /** The end; games where the TV played are not ranked. */
    final void finish(String title, String how, int winner, String game, int... values) {
        answered();
        String stand = "";
        if (people == party.size()) stand = host.scores().record(game, party, values);
        else Sounds.play(winner < people ? "win" : "lose");
        overAt = SystemClock.uptimeMillis();
        choices = ended(title, how + stand, () -> {
            choices = null;
            begin();
        }, settings).by(winner < people ? winner : 0);
        invalidate();
    }

    final void news(Canvas c, float y, float bottom) {
        for (int i = 0; i < news.size() && y < bottom; i++) {
            for (String l : look.wrap(news.get(i), 34, 500)) {
                look.say(c, l, 96, y, 34, Look.alpha(Look.CREAM, i == 0 ? 1 : .72f), Paint.Align.LEFT);
                y += 42;
            }
            y += 20;
        }
    }

    /** Something to read is on the table: OK goes on at once. */
    boolean reading() { return false; }

    // ---------------------------------------------------------------- drawing

    @Override
    boolean moving() { return pause == null && choices == null && (then != null || table.moving(turn())); }

    @Override
    void paint(Canvas c, long now, float dt) {
        if (pause == null && choices == null && then != null && !table.flying() && (wait -= dt) <= 0) {
            Runnable next = then;
            then = null;
            next.run();
        }
        table(c, dt);
        table.flight(c, dt);
        int shown = party.room == null ? 0 : ask != null && byRemote() ? turn() : -1;
        if (shown >= 0) {
            boolean mine = ask != null && turn() == shown;
            table.hand(c, hand(shown), mine ? can : null, mine ? chosen : -1, mine ? buttons : new String[0]);
        } else if (ask != null) look.title(c, "À " + party.names[turn()] + ", sur son téléphone", 960, 930, 54, Look.CREAM, Paint.Align.CENTER);
        Choices over = pause != null ? pause : choices != null ? choices : question != null && byRemote() ? question : null;
        if (over != null) over.draw(look, c);
    }

    /** The remote plays for the person alone, or for a phone that is gone. */
    private boolean byRemote() { return party.room == null || !tv() && !party.room.seats.get(turn()).here(); }

    // ---------------------------------------------------------------- keys and phones

    @Override
    void onKey(int key, boolean repeat) {
        if (pause != null || choices != null || question != null && byRemote()) {
            boolean early = pause == null && choices != null && SystemClock.uptimeMillis() - overAt < REST_MS; // an OK meant for a card
            if (!repeat && !early) (pause != null ? pause : choices != null ? choices : question).onKey(key);
            return;
        }
        if (key == KeyEvent.KEYCODE_DPAD_CENTER && !repeat && reading()) wait = 0;
        if (ask == null || !byRemote() || table.flying()) return;
        List<Integer> hand = hand(turn());
        boolean cards = !can.isEmpty();
        int d = key == KeyEvent.KEYCODE_DPAD_LEFT || key == KeyEvent.KEYCODE_DPAD_UP && chosen >= hand.size() ? -1
                : key == KeyEvent.KEYCODE_DPAD_RIGHT || key == KeyEvent.KEYCODE_DPAD_DOWN && chosen >= hand.size() ? 1 : 0;
        if (d != 0) {
            chosen = Math.max(cards ? 0 : hand.size(), Math.min(hand.size() + buttons.length - 1, chosen + d));
            Sounds.play("tick");
        } else if (key == KeyEvent.KEYCODE_DPAD_CENTER && !repeat) {
            if (chosen >= hand.size()) ask.pick(chosen - hand.size());
            else if (can.contains(hand.get(chosen))) choose(hand.get(chosen));
            else Sounds.play("miss");
        }
    }

    @Override
    void onPhone(int player, JSONObject m) {
        if (pause != null) return;
        if (choices == null && ask != null && player == turn() && m.optString("t").equals("card")) {
            if (can.contains(m.optInt("c", -1))) choose(m.optInt("c"));
        } else answer(choices != null ? choices : question != null ? question : ask, player, m);
    }

    /** Above the hand, while it is somebody else's turn. */
    String waitingTitle(int player) { return "Au tour de " + party.names[turn()]; }

    @Override
    JSONObject phoneView(int player) throws JSONException {
        if (choices != null) return (choices.player == player ? choices.forPhone() : waiting("La partie est finie", "")).put("score", score(player));
        boolean mine = ask != null && turn() == player && pause == null;
        if (mine && question != null) return question.forPhone().put("score", score(player));
        JSONObject v = new JSONObject().put("v", "hand").put("title", mine ? "À vous" : waitingTitle(player)).put("line", mine ? line : "")
                .put("cards", new JSONArray(hand(player))).put("can", new JSONArray(mine ? can : new ArrayList<Integer>())).put("score", score(player));
        return mine ? v.put("id", ask.id).put("labels", new JSONArray(java.util.Arrays.asList(buttons))) : v;
    }

    @Override
    void onBack() {
        if (pause != null) pause = null;
        else if (choices != null) host.openMenu();
        else if (question != null && byRemote()) question = null;
        else pause = paused("Les cartes restent en place.", new String[] {"Reprendre", "Quitter"}, () -> pause = null, host::openMenu);
    }
}
