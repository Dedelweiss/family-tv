package com.ivantrj.glasslauncher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.KeyEvent;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.Consumer;

/** Making the teams: with the remote for everybody, or each on their phone. */
final class TeamsScreen extends GameScreen {

    private static final float X = 96, WIDE = 1728, TOP = 320, TALL = 520;
    private static final String[] SIZES = {"", "", "Faire deux équipes", "Faire trois équipes", "Faire quatre équipes"};

    private final Party party;
    private final Teams teams;
    private final Consumer<Party> start;
    private final Random random = new Random();
    private int at, button = -1; // a player, or one of the buttons below
    private int id = 1;          // changes with the teams: a late tap is not for the new ones

    TeamsScreen(Context context, Look look, Host host, Party party, boolean pairs, int least, Consumer<Party> start) {
        super(context, look, host);
        this.party = party;
        this.start = start;
        teams = new Teams(party.size(), pairs, least);
        button = buttons().size() - 1;
        play(party.room);
        setHour(1);
    }

    private List<String> buttons() {
        List<String> out = new ArrayList<>();
        if (teams.canCount()) out.add(SIZES[teams.nextCount()]);
        out.add("Mélanger");
        out.add(teams.ready() ? "Jouer" : teams.least > 1 ? "Il faut être " + teams.least + " par équipe" : "Une équipe est vide");
        return out;
    }

    @Override
    boolean moving() { return false; }

    // ---------------------------------------------------------------- drawing

    @Override
    void paint(Canvas c, long now, float dt) {
        look.solidTitle(c, "Les équipes", X, 230, 150, Look.INK, Look.PLAYERS[0]);
        float step = WIDE / teams.count, w = step - 36;
        for (int t = 0; t < teams.count; t++) column(c, t, X + t * step, w);
        List<String> labels = buttons();
        float each = WIDE / labels.size();
        for (int i = 0; i < labels.size(); i++) {
            boolean on = button == i, last = i == labels.size() - 1;
            float y = on ? 896 : 908;
            look.block(c, X + i * each, y, each - 36, 92, 16, last && teams.ready() ? Look.PLAYERS[0] : Look.SLAB);
            if (on) look.frame(c, X + i * each, y, each - 36, 92, 7, Look.CREAM);
            look.titleFit(c, labels.get(i), X + i * each + 28, y + 62, 48, each - 92, Look.CREAM, Paint.Align.LEFT);
        }
        if (button < 0) look.say(c, "OK : changer d'équipe", X, 1054, 32, Look.CREAM, Paint.Align.LEFT);
        else if (party.room != null) look.say(c, "Chacun peut aussi choisir sur son téléphone.", X, 1054, 32, Look.CREAM, Paint.Align.LEFT);
    }

    private void column(Canvas c, int team, float x, float w) {
        List<Integer> who = teams.members(team);
        look.shadow(c, x, TOP + TALL, w, 40);
        look.block(c, x, TOP, w, TALL, 22, Look.SLAB);
        look.title(c, "Équipe " + (team + 1), x + 28, TOP + 66, 48, Look.PLAYERS[1], Paint.Align.LEFT);
        float room = TALL - 110, h = Math.min(150, room / Math.max(1, who.size()));
        for (int k = 0; k < who.size(); k++) {
            int p = who.get(k), face = Look.player(p);
            float y = TOP + 96 + k * h;
            look.block(c, x + 24, y, w - 48, h - 22, 12, face);
            if (button < 0 && p == at) look.frame(c, x + 24, y, w - 48, h - 22, 7, Look.CREAM);
            look.piece(c, party.pawn(p), x + 24 + h * .55f, y + h - 26, h * .95f);
            look.titleFit(c, party.names[p], x + 36 + h * 1.1f, y + (h - 22) / 2 + Math.min(48, h * .36f) * .36f, Math.min(48, h * .36f), w - 84 - h * 1.1f, Look.readableOn(face), Paint.Align.LEFT);
        }
    }

    // ---------------------------------------------------------------- the remote

    @Override
    void onKey(int key, boolean repeat) {
        if (key == KeyEvent.KEYCODE_DPAD_CENTER) {
            if (!repeat && button < 0) move(at, (teams.of[at] + 1) % teams.count);
            else if (!repeat) press();
            return;
        }
        List<Integer> mine = teams.members(teams.of[at]);
        int row = mine.indexOf(at);
        if (button >= 0) {
            if (key == KeyEvent.KEYCODE_DPAD_UP) button = -1;
            else if (key == KeyEvent.KEYCODE_DPAD_LEFT) button = Math.max(0, button - 1);
            else if (key == KeyEvent.KEYCODE_DPAD_RIGHT) button = Math.min(buttons().size() - 1, button + 1);
        } else if (key == KeyEvent.KEYCODE_DPAD_UP) at = mine.get(Math.max(0, row - 1));
        else if (key == KeyEvent.KEYCODE_DPAD_DOWN && row + 1 < mine.size()) at = mine.get(row + 1);
        else if (key == KeyEvent.KEYCODE_DPAD_DOWN) button = buttons().size() - 1;
        else if (key == KeyEvent.KEYCODE_DPAD_LEFT) aside(-1, row);
        else if (key == KeyEvent.KEYCODE_DPAD_RIGHT) aside(1, row);
        Sounds.play("tick");
    }

    private void aside(int way, int row) {
        for (int t = teams.of[at] + way; t >= 0 && t < teams.count; t += way) {
            List<Integer> there = teams.members(t);
            if (there.isEmpty()) continue;
            at = there.get(Math.min(row, there.size() - 1));
            return;
        }
    }

    private void press() {
        int left = buttons().size() - 1 - button;
        if (left == 0) {
            go();
            return;
        }
        if (left == 1) teams.shuffle(random);
        else teams.recount();
        changed();
    }

    private void move(int player, int team) {
        teams.move(player, team);
        changed();
    }

    private void changed() {
        id++;
        Sounds.play("step");
        refreshPhones();
        invalidate();
    }

    private void go() {
        if (!teams.ready()) return;
        Sounds.play("ok");
        start.accept(party.inTeams(teams.of));
    }

    // ---------------------------------------------------------------- the phones

    /** What this phone may choose: a partner when it is two against two, a team otherwise. */
    private List<Integer> offers(int player) {
        List<Integer> out = new ArrayList<>();
        if (teams.pairs) {
            for (int p = 0; p < party.size(); p++) if (!Teams.same(teams.of, p, player)) out.add(p);
        } else for (int t = 0; t < teams.count; t++) if (t != teams.of[player]) out.add(t);
        return out;
    }

    @Override
    JSONObject phoneView(int player) throws JSONException {
        JSONArray labels = new JSONArray();
        if (player == 0 && teams.ready()) labels.put("Jouer");
        for (int o : offers(player)) {
            String who = teams.pairs ? party.names[o] : Party.join(party.names, teams.members(o));
            labels.put(teams.pairs ? "Être avec " + who : who.isEmpty() ? "Aller dans l'équipe " + (o + 1) : "Aller avec " + who);
        }
        List<Integer> mates = teams.members(teams.of[player]);
        mates.remove((Integer) player);
        return new JSONObject().put("v", "choice").put("id", id).put("title", "Équipe " + (teams.of[player] + 1))
                .put("line", mates.isEmpty() ? "Personne d'autre pour l'instant." : "Vous êtes avec " + Party.join(party.names, mates) + ".").put("labels", labels);
    }

    @Override
    void onPhone(int player, JSONObject m) {
        if (!m.optString("t").equals("pick") || m.optInt("id") != id) return;
        int i = m.optInt("i", -1);
        if (player == 0 && teams.ready() && i-- == 0) {
            go();
            return;
        }
        List<Integer> offers = offers(player);
        if (i < 0 || i >= offers.size()) return;
        int o = offers.get(i);
        if (!teams.pairs) move(player, o);
        else {
            List<Integer> mates = teams.members(teams.of[player]);
            mates.remove((Integer) player);
            int mate = mates.get(0), there = teams.of[o];
            teams.of[o] = teams.of[player];
            teams.of[mate] = there;
            changed();
        }
    }

    @Override
    void onBack() { host.openMenu(); }
}
