package com.ivantrj.glasslauncher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.KeyEvent;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Petits chevaux on screen: the throw, the choice of a horse, the walk. The last seats may belong to the TV. */
final class HorsesScreen extends GameScreen {

    private static final int THINK_MS = 260, NEWS = 5;

    private final Party party;
    private final int people; // the players after them are played by the TV
    private final HorsesGame.Rules rules;
    private final Runnable settings;
    private final HorsesPainter painter;
    private final Dice dice = new Dice(1);
    private final Walker walker = new Walker();
    private final List<String> news = new ArrayList<>();
    private final Random random = new Random();
    private final PowerShow show;
    private boolean carried; // by a surprise: the next one does not count
    private HorsesGame game;
    private Choices choices, pause, ask; // ask: the throw or the horse, for the phone
    private List<Integer> can;           // the horses to choose from
    private int chosen, walking = -1;
    private float wait;                  // ms before the TV goes on by itself
    private Runnable then;

    HorsesScreen(Context context, Look look, Host host, Party party, int people, HorsesGame.Rules rules, Runnable settings) {
        super(context, look, host);
        this.party = party;
        this.people = people;
        this.rules = rules;
        this.settings = settings;
        show = new PowerShow(look);
        game = fresh();
        painter = new HorsesPainter(look, party, game);
        play(party.room);
        setHour(2);
        ready();
    }

    private HorsesGame fresh() {
        HorsesGame g = new HorsesGame(party.size(), rules).pair(party.team);
        return rules.surprises ? g.scatter(random) : g;
    }

    private boolean tv() { return game.turn >= people; }

    private boolean busy() { return show.on() || dice.rolling() || walker.walking() || then != null || painter.moving(); }

    // ---------------------------------------------------------------- the turn

    private void ready() {
        can = null;
        ask = null;
        if (tv()) after(THINK_MS, dice::roll);
        else ask = new Choices("À vous", "Un 6 fait sortir un cheval, et rejouer.", new String[] {"Lancer le dé"}, () -> { ask = null; dice.roll(); }).by(game.turn);
        invalidate();
    }

    private void after(float ms, Runnable what) {
        wait = ms;
        then = what;
    }

    private void rolled() {
        int die = dice.value(0);
        List<Integer> horses = game.movable(die);
        if (horses.isEmpty()) {
            say(name() + " : " + die + ", rien à jouer");
            after(tv() ? 120 : 420, () -> end(die));
        } else if (tv()) {
            go(game.choose(die), die);
        } else if (horses.size() == 1) {
            go(horses.get(0), die);
        } else {
            can = horses;
            chosen = horses.get(horses.size() - 1);
            String[] labels = new String[horses.size()];
            Runnable[] actions = new Runnable[labels.length];
            for (int i = 0; i < labels.length; i++) {
                int horse = horses.get(i);
                labels[i] = describe(horse, die);
                actions[i] = () -> go(horse, die);
            }
            ask = new Choices("Vous avez fait " + die, "Quel cheval ?", labels, actions).by(game.turn);
        }
    }

    private String describe(int horse, int die) {
        int[] way = game.path(game.turn, horse, die);
        int to = way[way.length - 1], at = game.pos[game.turn][horse], left = HorsesGame.FOOT - at;
        int[] out = game.rival(game.turn, to);
        String what = at == HorsesGame.STABLE ? "En sortir un" : to == HorsesGame.CUP ? "Le rentrer à la coupe" : at >= HorsesGame.FOOT ? "Monter à la marche " + (to - HorsesGame.FOOT)
                : game.surprise(game.turn, to) != null ? "Aller sur la case " + game.surprise(game.turn, to).title : left == 0 ? "Au pied de l'escalier" : "Celui à " + left + (left > 1 ? " cases" : " case") + " de l'escalier";
        return out == null ? what : what + ", et renvoyer " + party.names[out[0]];
    }

    private void go(int horse, int die) {
        int[] way = game.path(game.turn, horse, die);
        can = null;
        ask = null;
        walking = horse;
        walker.start(game.pos[game.turn][horse], way);
    }

    private void arrived() {
        int to = walker.last(), horse = walking, player = game.turn;
        int[] out = game.rival(player, to);
        int was = out == null ? 0 : game.pos[out[0]][out[1]];
        game.move(horse, to);
        walking = -1;
        if (out != null) {
            painter.send(game, out[0], out[1], was);
            say(name() + " renvoie " + party.names[out[0]] + " à l'écurie");
            Sounds.play("neigh");
        } else if (to == HorsesGame.CUP) {
            say(name() + " rentre un cheval");
            Sounds.play("match");
        }
        Power power = carried ? null : game.surprise(player, to);
        carried = false;
        if (power == null) end(dice.value(0));
        else surprise(power, horse);
    }

    private void surprise(Power power, int horse) {
        String line;
        switch (power) {
            case CARROT: line = "Le cheval avance de quatre cases"; break;
            case SPRING: line = "Un bond de huit cases"; break;
            case MUD: line = "Il glisse et recule de quatre cases"; break;
            case CLOVER: line = name() + " rejoue"; break;
            case BOLT: line = "Le cheval le plus avancé des autres s'enfuit en arrière"; break;
            default: line = "Deux chevaux échangent leur place";
        }
        float[] at = HorsesPainter.place(game, game.turn, horse, game.pos[game.turn][horse]);
        show.start(power, line, at[0], at[1], at[0], at[1], () -> apply(power, horse));
    }

    private void apply(Power power, int horse) {
        int player = game.turn, was = game.pos[player][horse], die = dice.value(0);
        say(name() + " : " + power.title.toLowerCase(java.util.Locale.FRENCH));
        if (power == Power.CLOVER) after(200, () -> end(6));
        else if (power == Power.BOLT || power == Power.TWISTER) {
            int[] other = power == Power.BOLT ? game.frighten(player) : game.exchange(player, horse, random);
            painter.send(game, other[0], other[1], other[2]);
            if (power == Power.TWISTER) painter.send(game, player, horse, was);
            Sounds.play("neigh");
            after(200, () -> end(die));
        } else {
            int[] way = game.carried(player, horse, power);
            if (way == null) {
                end(die);
                return;
            }
            carried = true;
            walking = horse;
            walker.start(was, way);
        }
    }

    /** {@code die}: a 6 gives another turn, and so does the clover. */
    private void end(int die) {
        if (game.won(game.turn)) {
            won();
            return;
        }
        if (game.home(game.turn) == rules.horses) {
            say(name() + " a fini");
            game.next();
        } else if (die == 6) say(name() + (dice.value(0) == 6 ? " a fait 6 et rejoue" : " rejoue"));
        else game.next();
        ready();
    }

    private void won() {
        String stand = "";
        if (people == party.size()) stand = host.scores().record("chevaux", party, game.values());
        else Sounds.play(party.mates(game.turn).get(0) >= people ? "lose" : "win");
        choices = ended(party.wins(game.turn) + " la course", (party.team == null ? "Tous ses chevaux" : "Tous leurs chevaux") + " sont à la coupe." + stand, () -> {
            choices = null;
            news.clear();
            game = fresh();
            painter.lay(game);
            ready();
        }, settings).by(tv() ? 0 : game.turn);
    }

    private String name() { return party.names[game.turn]; }

    private void say(String what) {
        news.add(0, what);
        while (news.size() > NEWS) news.remove(NEWS);
    }

    // ---------------------------------------------------------------- drawing

    @Override
    boolean moving() { return pause == null && choices == null && (busy() || dice.moving()); }

    @Override
    void paint(Canvas c, long now, float dt) {
        if (pause == null && choices == null) {
            show.step(dt);
            if (show.on()) painter.hold();
            else if (dice.step(dt)) rolled();
            else if (walker.step(dt)) arrived();
            else if (then != null && !painter.moving() && (wait -= dt) <= 0) {
                Runnable next = then;
                then = null;
                next.run();
            }
        }
        int[] way = can == null ? null : game.path(game.turn, chosen, dice.value(0));
        c.save();
        c.translate(show.shake(), 0);
        painter.draw(c, game, walker, walking, can, chosen, way == null ? -1 : way[way.length - 1], dt);
        c.restore();
        side(c);
        dice.draw(look, c, 176, 330, 150);
        show.draw(c);
        if (pause != null) pause.draw(look, c);
        else if (choices != null) choices.draw(look, c);
    }

    private void side(Canvas c) {
        int color = Look.player(game.turn), ink = Look.readableOn(color);
        look.block(c, 60, 110, 360, 150, 18, color);
        look.piece(c, "horse" + game.turn, 126, 252, 130);
        look.titleFit(c, name(), 196, 178, 52, 208, ink, Paint.Align.LEFT);
        look.say(c, game.home(game.turn) + " sur " + rules.horses + " à la coupe", 196, 224, 27, ink, Paint.Align.LEFT);
        String help = can != null ? "‹ › choisir, OK" : ask != null ? "OK pour lancer" : "";
        if (!help.isEmpty()) {
            look.block(c, 60, 540, 360, 78, 12, Look.CREAM);
            look.title(c, help, 240, 592, 38, Look.INK, Paint.Align.CENTER);
        }
        if (can != null) {
            List<String> l = look.wrap(describe(chosen, dice.value(0)), 32, 350);
            for (int i = 0; i < l.size(); i++) look.say(c, l.get(i), 64, 672 + i * 42, 32, Look.CREAM, Paint.Align.LEFT);
        }
        float y = 150;
        for (int i = 0; i < news.size(); i++) {
            for (String line : look.wrap(news.get(i), 32, 350)) {
                look.say(c, line, 1506, y, 32, Look.alpha(i == 0 ? Look.INK : 0xFF14322A, i == 0 ? 1 : .8f), Paint.Align.LEFT);
                y += 40;
            }
            y += 22;
        }
    }

    // ---------------------------------------------------------------- keys and phones

    private Choices asked() { return pause != null || busy() && choices == null ? null : choices != null ? choices : ask; }

    @Override
    void onKey(int key, boolean repeat) {
        if (repeat) return;
        if (pause != null) pause.onKey(key);
        else if (choices != null) choices.onKey(key);
        else if (busy()) return;
        else if (can != null) {
            int at = can.indexOf(chosen), d = key == KeyEvent.KEYCODE_DPAD_LEFT || key == KeyEvent.KEYCODE_DPAD_UP ? -1 : 1;
            if (key == KeyEvent.KEYCODE_DPAD_CENTER) ask.pick(at);
            else {
                chosen = can.get((at + d + can.size()) % can.size());
                Sounds.play("tick");
            }
        } else if (key == KeyEvent.KEYCODE_DPAD_CENTER && ask != null) ask.pick(0);
    }

    @Override
    void onPhone(int player, JSONObject m) { answer(asked(), player, m); }

    @Override
    JSONObject phoneView(int player) throws JSONException {
        Choices c = asked();
        JSONObject v = c != null && c.player == player ? c.forPhone() : waiting(player == game.turn ? "Regardez la télé" : "Au tour de " + name(), "");
        return v.put("score", game.home(player) + " sur " + rules.horses);
    }

    @Override
    void onBack() {
        if (pause != null) pause = null;
        else if (choices != null) host.openMenu();
        else pause = paused("Les chevaux restent en place.", new String[] {"Reprendre", "Quitter"}, () -> pause = null, host::openMenu);
    }
}
