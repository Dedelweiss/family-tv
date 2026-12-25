package com.ivantrj.glasslauncher;

import android.content.Context;
import android.graphics.Canvas;
import android.view.KeyEvent;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.function.Supplier;

/** Loups-garous: the TV tells the story, the phones answer in secret, and time passes by itself. */
final class WolfScreen extends GameScreen {

    private final Party party;
    private final Supplier<WolfGame> deal;
    private final int minutes;
    private final Runnable cards;
    private final WolfVoice voice;
    private final WolfPainter painter;
    private final Random random = new Random();
    private final boolean[] ready; // to vote, during the debate
    private WolfGame game;
    private WolfPhones phones;
    private int turn;        // moments played: a late tap must not answer the next question
    private boolean closing; // the eyes are closing again
    private float age;       // of the death being played, in ms
    private float wait, talk; // ms still to wait; ms of debate left, or below 0 without a limit
    private int retold = -1; // the moment the story is told from, or -1
    private Choices pause, end;

    WolfScreen(Context context, Look look, Host host, Party party, Supplier<WolfGame> deal, int minutes, Runnable cards) {
        super(context, look, host);
        this.party = party;
        this.deal = deal;
        this.minutes = minutes;
        this.cards = cards;
        voice = new WolfVoice(context);
        painter = new WolfPainter(look, party, context.getAssets());
        ready = new boolean[party.size()];
        play(party.room);
        begin();
    }

    private void begin() {
        end = null;
        game = deal.get();
        phones = new WolfPhones(game, party);
        enter(WolfStep.OVER);
    }

    // ---------------------------------------------------------------- the story goes on

    private void enter(WolfStep before) {
        turn++;
        closing = false;
        WolfStep s = game.step;
        voice.setNight(s.night());
        if (s.night() && !before.night()) {
            Sounds.play("night", .7f, 1);
            Glow.show(Glow.NIGHT);
        }
        setHour(s.night() || s == WolfStep.DEAL ? 6 : s == WolfStep.MORNING || s == WolfStep.BEAR ? 0 : s == WolfStep.VOTE || s == WolfStep.VERDICT ? 3 : 1);
        voice.say(WolfStory.begin(game, before));
        // A role that cannot play is called all the same, for as long as one that can
        wait = s.night() ? game.actors().isEmpty() ? 5000 + random.nextInt(6000) : 900 : s == WolfStep.VERDICT || s == WolfStep.MORNING ? 3500 : 1500;
        talk = minutes == 0 ? -1 : minutes * 60_000;
        Arrays.fill(ready, false);
        if (s == WolfStep.OVER) finish();
        invalidate();
    }

    private void playDeath(float dt) {
        WolfTable.Death d = retold < 0 ? game.news.get(voice.scene()) : game.tale.get(retold + voice.scene());
        WolfDeaths.listen(game, d, age, age + dt);
        age += dt;
        if (age < WolfDeaths.length(game, d)) return;
        age = 0;
        voice.sceneDone();
    }

    private void step(float dt) {
        if (voice.scene() >= 0) playDeath(dt);
        if (retold >= 0 && !voice.speaking()) told();
        if (voice.speaking() || game.step == WolfStep.OVER) return;
        if (game.step == WolfStep.DEBATE && !debated(dt)) return;
        if (!game.finished()) return;
        wait -= dt;
        if (wait > 0) return;
        String last = closing ? null : WolfStory.end(game.step);
        if (last != null) {
            closing = true;
            wait = 1200;
            voice.say(Collections.singletonList(last));
            return;
        }
        WolfStep before = game.step;
        game.next();
        enter(before);
    }

    private boolean debated(float dt) {
        if (talk > 0) talk = Math.max(0, talk - dt);
        return talk == 0 || game.living().stream().allMatch(p -> ready[p]);
    }

    /** Once everybody has won or lost, there is no secret left. */
    private void retell(boolean aloud) {
        game.causesShown = true;
        voice.setMute(!aloud);
        tellFrom(0);
    }

    private void tellFrom(int moment) {
        age = 0;
        retold = moment;
        voice.say(WolfTale.tell(game, moment));
        invalidate();
    }

    private void told() {
        setHour(1);
        retold = -1;
        age = 0;
        voice.hush();
        voice.setMute(false);
    }

    private void finish() {
        WolfTable.Winner w = game.winner();
        int[] values = new int[party.size()];
        for (int p = 0; p < values.length; p++) values[p] = game.won(p, w) ? 1 : 0;
        if (w != WolfTable.Winner.NOBODY) host.scores().record("loups", party, values);
        String[] titles = {"Le village gagne", "Les loups gagnent", "L'amour gagne", "Le loup blanc gagne", "La flûte gagne", "L'ange gagne", "Personne ne gagne"};
        end = new Choices(titles[w.ordinal()], "Toutes les cartes sont retournées.", new String[] {"Rejouer", "Raconter la partie", "La revoir sans la voix", "Changer les cartes", "Quitter"},
                this::begin, () -> retell(true), () -> retell(false), cards, host::openMenu);
        for (int p = party.size() - 1; p >= 0; p--) if (party.room.seats.get(p).here()) end.by(p);
    }

    // ---------------------------------------------------------------- drawing

    @Override
    boolean moving() { return pause == null; }

    @Override
    void paint(Canvas c, long now, float dt) {
        if (pause == null) step(dt);
        if (retold >= 0) setHour(painter.retell(c, game, voice, retold, age, now, dt) ? 6 : 1);
        else painter.paint(c, game, voice, age, talk, ready, end != null, now, dt);
        if (pause != null) pause.draw(look, c);
        else if (end != null && retold < 0) end.drawInside(look, c, 1000, 480, 760);
    }

    // ---------------------------------------------------------------- phones

    private int question() { return turn * 10 + game.stage; }

    @Override
    JSONObject phoneView(int player) throws JSONException {
        if (pause != null) return waiting("Pause", "La partie reprend depuis la télé.");
        if (retold >= 0) return waiting("Il était une fois", "La partie se raconte sur la télé.");
        if (end != null && end.player == player && !voice.speaking()) return end.forPhone();
        return phones.view(player, question(), !voice.speaking() || game.step == WolfStep.DEAL, ready[player]);
    }

    @Override
    void onPhone(int player, JSONObject m) {
        if (pause != null || retold >= 0) return;
        if (end != null) {
            answer(end, player, m);
        } else if (m.optString("t").equals("pick") && m.optInt("id") == question()) {
            if (game.step == WolfStep.DEBATE) {
                ready[player] = game.alive[player];
                return;
            }
            if (!game.waitsFor(player)) return;
            List<Integer> options = game.options(player);
            int i = m.optInt("i", -1);
            if (i >= 0 && i < options.size()) game.answer(player, options.get(i));
        }
    }

    // ---------------------------------------------------------------- keys

    @Override
    void onKey(int key, boolean repeat) {
        if (repeat) return;
        if (pause != null) pause.onKey(key);
        else if (retold >= 0) turnPage(key);
        else if (end != null) end.onKey(key);
        else if (key == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) onBack();
        else if (key != KeyEvent.KEYCODE_DPAD_CENTER) return;
        else if (game.step == WolfStep.DEBATE && !voice.speaking()) talk = 0;
        else if (game.step.silent()) skip();
        else onBack();
    }

    /** OK or Right: the next moment. Left: the one before. */
    private void turnPage(int key) {
        int now = retold + Math.min(voice.scenes(), game.tale.size());
        if (key == KeyEvent.KEYCODE_DPAD_LEFT) tellFrom(Math.max(0, now - 1));
        else if (key != KeyEvent.KEYCODE_DPAD_CENTER && key != KeyEvent.KEYCODE_DPAD_RIGHT) return;
        else if (now + 1 < game.tale.size()) tellFrom(now + 1);
        else told();
    }

    private void skip() {
        age = 0;
        voice.hush();
        wait = 0;
    }

    @Override
    void pause() { if (pause == null && (end == null || retold >= 0)) onBack(); }

    @Override
    void onBack() {
        if (pause != null) {
            resume();
            return;
        }
        if (retold >= 0) {
            told();
            return;
        }
        if (end != null) {
            host.openMenu();
            return;
        }
        voice.setPaused(true);
        boolean stuck = !game.finished() && !voice.speaking();
        String[] labels = stuck ? new String[] {"Reprendre", "Répondre au hasard à sa place", "Quitter"} : new String[] {"Reprendre", "Quitter"};
        String line = stuck ? "Quelqu'un ne répond pas ? La partie peut avancer sans attendre." : "L'histoire est arrêtée.";
        pause = stuck ? paused(line, labels, this::resume, () -> { game.force(); resume(); }, host::openMenu) : paused(line, labels, this::resume, host::openMenu);
    }

    private void resume() {
        pause = null;
        voice.setPaused(false);
        invalidate();
    }

    @Override
    void release() { voice.release(); }
}
