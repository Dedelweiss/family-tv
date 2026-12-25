package com.ivantrj.glasslauncher;

import android.content.res.AssetManager;
import android.graphics.Canvas;
import android.graphics.Paint;

import java.util.ArrayList;
import java.util.List;

/** The village on the TV: a moon or a sun, the card being called, and everyone on their block. */
final class WolfPainter {

    private static final float X = 96, FLOOR = 1010, FOOT = 74, MIDDLE = 790;
    private static final int MOON = 0xFFFFF0C8, NOON = 0xFFFFFFFF, DAWN = 0xFFFFE0B8, EVENING = 0xFFFFB98A;

    private final Look look;
    private final Party party;
    private final WolfVillage village;
    private final WolfDeaths deaths;
    private final float[] tower; // how high each vote tower has grown, in floors
    private float dark, card;
    private WolfStep shown;

    WolfPainter(Look look, Party party, AssetManager assets) {
        village = new WolfVillage(look, assets);
        deaths = new WolfDeaths(look, party);
        this.look = look;
        this.party = party;
        tower = new float[party.size()];
    }

    /** {@code age}: how long the death of the moment has been playing. */
    void paint(Canvas c, WolfGame g, WolfVoice voice, float age, float left, boolean[] ready, boolean over, long now, float dt) {
        boolean holding = voice.holding();
        String text = voice.text();
        boolean night = g.step.night() || g.step == WolfStep.DEAL;
        dark = GameScreen.ease(dark, night ? 1 : 0, dt, 700);
        if (shown != g.step || holding) card = 0;
        shown = g.step;
        card = GameScreen.ease(card, 1, dt, 260);
        sky(c, now);
        village.draw(c, dark, g.step == WolfStep.VOTE || g.step == WolfStep.VERDICT ? EVENING : g.step == WolfStep.MORNING ? DAWN : NOON, now, dt);
        look.solidTitle(c, title(g), X, 172, 130, night ? 0xFFDCE4FA : Look.INK, night ? 0xFF4A63A8 : Look.PLAYERS[1]);
        said(c, text, night);
        if (over) winners(c, g);
        else if (!holding && news(g)) deaths(c, g, voice, age, now);
        else if (!holding) middle(c, g, left, now);
        for (int p = 0; p < g.size(); p++) person(c, g, p, ready, over, holding || news(g) ? shownAt(g, p) - voice.scenes() : -1, voice.scene() >= 0, dt);
    }

    /** The game told again, moment by moment, from the one numbered {@code from}. True at night. */
    boolean retell(Canvas c, WolfGame g, WolfVoice voice, int from, float age, long now, float dt) {
        int done = from + Math.min(voice.scenes(), g.tale.size());
        boolean about = voice.said().matches("tale_(right|wrong)"), edge = voice.said().matches("tale_(begin|end)");
        WolfTable.Death d = edge || done - (about ? 1 : 0) >= g.tale.size() ? null : g.tale.get(done - (about ? 1 : 0));
        boolean night = d == null || d.when.startsWith("Nuit");
        dark = GameScreen.ease(dark, night ? 1 : 0, dt, 500);
        sky(c, now);
        village.draw(c, dark, EVENING, now, dt);
        look.solidTitle(c, d == null ? "Récit" : d.when, X, 172, 130, night ? 0xFFDCE4FA : Look.INK, night ? 0xFF4A63A8 : Look.PLAYERS[1]);
        said(c, voice.text(), night);
        if (d == null) {
            for (int p = 0; p < g.size(); p++) look.piece(c, g.role[p].art, 960 + (p - (g.size() - 1) / 2f) * Math.min(230, 1700f / g.size()), 820, Math.min(220, 1700f / g.size()));
            return night;
        }
        if (voice.scene() >= 0) deaths.draw(c, g, d, age, now);
        else if (!about) look.piece(c, party.pawn(d.player), WolfDeaths.X, WolfDeaths.FLOOR, WolfDeaths.SIZE);
        look.block(c, X, 890, 1728, 142, 20, Look.SLAB);
        float x = X + 90, step = Math.min(120, 560f / Math.max(1, d.by.size()));
        for (int by : d.by) {
            look.piece(c, party.pawn(by), x, 1020, 134);
            x += step;
        }
        x += d.by.isEmpty() ? -50 : 20 - step + 70;
        look.titleFit(c, WolfTale.line(g, d), x, 956, 50, 1790 - x, Look.CREAM, Paint.Align.LEFT);
        look.say(c, look.cut(g.names[d.player] + " : " + g.role[d.player].title, 34, 1790 - x), x, 1008, 34, Look.PLAYERS[1], Paint.Align.LEFT);
        return night;
    }

    /** What the storyteller says, never cut inside « va-t-elle » nor before a question mark. */
    private void said(Canvas c, String text, boolean night) {
        List<String> lines = look.wrap(text.replace('-', '\u2011').replaceAll(" ([?!:;])", "\u00a0$1"), 44, 1040);
        for (int i = 0; i < lines.size(); i++) look.say(c, lines.get(i).replace('\u2011', '-'), Look.W - X, 118 + i * 56, 44, night ? Look.CREAM : Look.INK, Paint.Align.RIGHT);
    }

    private static String title(WolfGame g) {
        if (g.step == WolfStep.DEAL) return "Les cartes";
        if (g.step == WolfStep.OVER) return "Fin";
        return g.step.night() ? "Nuit " + g.night : "Jour " + Math.max(1, g.day);
    }

    // ---------------------------------------------------------------- the village

    private void sky(Canvas c, long now) {
        if (dark > 0) {
            float y = 236 + 260 * (1 - dark);
            for (int i = 5; i > 0; i--) look.dot(c, 592, y, 104 + i * 26, Look.alpha(MOON, .045f * dark));
            look.dot(c, 592, y, 104, Look.alpha(MOON, dark));
            look.dot(c, 557, y - 34, 22, Look.alpha(0xFFE3CF9A, .7f * dark));
            look.dot(c, 634, y + 30, 32, Look.alpha(0xFFE3CF9A, .7f * dark));
            look.dot(c, 572, y + 58, 14, Look.alpha(0xFFE3CF9A, .7f * dark));
            for (int i = 0; i < 26; i++) {
                float shine = .35f + .3f * (float) Math.sin(now / 900.0 + i * 1.7);
                look.dot(c, (i * 397 + 60) % 1920, 30 + (i * 149) % 330, 2.5f, Look.alpha(MOON, shine * dark));
            }
        }
    }

    private void middle(Canvas c, WolfGame g, float left, long now) {
        String art = null;
        if (g.step.role != null) art = g.step.role.art;
        else if (g.step == WolfStep.WOLVES || g.step == WolfStep.DEAL) art = "wolf";
        else if (g.step == WolfStep.LOVERS) art = "cupid";
        else if (g.step == WolfStep.CHARMED) art = "piper";
        else if (g.step == WolfStep.BEAR || g.step == WolfStep.HUNTER || g.step == WolfStep.GOAT) art = g.step.name().toLowerCase(java.util.Locale.ROOT);
        else if (g.step == WolfStep.CAPTAIN || g.step == WolfStep.HEIR) art = "captain";
        if (art != null) {
            float size = 330 * (.7f + .3f * card), shake = g.step == WolfStep.BEAR ? 6 * (float) Math.sin(now / 28.0) : 0;
            look.footing(c, 960, MIDDLE, size);
            look.piece(c, art, 960 + shake, MIDDLE, size);
        } else if (g.step == WolfStep.DEBATE && left > 0) {
            int s = (int) Math.ceil(left / 1000);
            sign(c, s / 60 + ":" + (s % 60 < 10 ? "0" : "") + s % 60, s <= 20 ? Look.PLAYERS[0] : Look.CREAM);
        } else if (g.step == WolfStep.VOTE) {
            int in = 0;
            for (int p : g.actors()) if (g.votes[p] != WolfGame.WAITING) in++;
            sign(c, in + " / " + g.actors().size(), Look.CREAM);
        }
    }

    /** A wooden sign on the square, so that numbers stay readable before the houses. */
    private void sign(Canvas c, String text, int color) {
        for (int s = -1; s < 2; s += 2) look.block(c, 960 + s * 150 - 14, 700, 28, 100, 8, 0xFF5B3420);
        look.block(c, 700, 500, 520, 220, 22, 0xFF6E3A24);
        look.titleFit(c, text, 960, 676, 190, 460, color, Paint.Align.CENTER);
    }

    /** The dead of the moment, their card turned over. */
    private void deaths(Canvas c, WolfGame g, WolfVoice voice, float age, long now) {
        int n = Math.min(g.news.size(), voice.scenes());
        if (voice.scene() >= 0) {
            deaths.draw(c, g, g.news.get(n), age, now);
            return;
        }
        float step = Math.min(420, 1728f / n);
        for (int i = 0; i < n; i++) {
            WolfTable.Death d = g.news.get(i);
            float x = 960 + (i - (n - 1) / 2f) * step, w = step - 26, up = 40 * (1 - card);
            look.block(c, x - w / 2, 340 + up, w, 400, 22, Look.CREAM);
            look.piece(c, g.role[d.player].art, x, 600 + up, 230);
            look.titleFit(c, party.names[d.player], x, 664 + up, 58, w - 40, Look.INK, Paint.Align.CENTER);
            look.titleFit(c, g.role[d.player].title, x, 714 + up, 36, w - 40, Look.PLAYERS[0], Paint.Align.CENTER);
        }
    }

    private void winners(Canvas c, WolfGame g) {
        List<Integer> won = new ArrayList<>();
        for (int p = 0; p < g.size(); p++) if (g.won(p, g.winner())) won.add(p);
        float step = Math.min(250, 900f / Math.max(1, won.size()));
        for (int i = 0; i < won.size(); i++) look.piece(c, party.pawn(won.get(i)), 480 + (i - (won.size() - 1) / 2f) * step, 640, Math.min(240, step * 1.15f));
    }

    // ---------------------------------------------------------------- the players

    private void person(Canvas c, WolfGame g, int p, boolean[] ready, boolean over, int unsaid, boolean playing, float dt) {
        float step = Math.min(250, 1728f / g.size()), w = step - 14, x = 960 + (p - (g.size() - 1) / 2f) * step - w / 2;
        List<Integer> floors = g.step == WolfStep.VERDICT ? voices(g, p) : new ArrayList<>();
        tower[p] = GameScreen.ease(tower[p], floors.size(), dt, 420);
        boolean alive = g.alive[p] || unsaid >= 0;
        int face = alive ? Look.player(p) : Look.SLAB, ink = Look.readableOn(face);
        look.shadow(c, x, FLOOR, w, 46);
        look.block(c, x, FLOOR - FOOT, w, FOOT, 14, face);
        float y = FLOOR - FOOT, high = Math.min(46, 330f / Math.max(1, floors.size()));
        for (int i = 0; i < floors.size() && i < tower[p]; i++) {
            float h = high * Math.min(1, tower[p] - i);
            int by = floors.get(i);
            look.block(c, x + w * .12f, y - h, w * .76f, h, 11, by < 0 ? Look.INK : Look.player(by));
            if (h > high * .8f) look.piece(c, by < 0 ? "raven" : party.pawn(by), x + w / 2, y - 2, high * 1.1f);
            y -= h;
        }
        look.titleFit(c, party.names[p], x + w / 2, FLOOR - 24, 40, w - 20, alive ? ink : Look.alpha(ink, .65f), Paint.Align.CENTER);
        float size = Math.min(170, step * .98f);
        boolean open = !alive || over || g.role[p] == WolfRole.FOOL && g.foolShown;
        if (unsaid != 0 || !playing) look.piece(c, open ? g.role[p].art : party.pawn(p), x + w / 2, y - 2, open ? size * .9f : size); // else it is on the square
        if (p == g.captain) look.piece(c, "captain", x + w - 14, y + 8, size * .5f);
        if (over && g.lover(p)) look.piece(c, "cupid", x + 18, y + 8, size * .5f);
        boolean done = g.step == WolfStep.VOTE || g.step == WolfStep.CAPTAIN ? g.votes[p] != WolfGame.WAITING : g.step == WolfStep.DEBATE ? ready[p] : g.step == WolfStep.DEAL && !g.waitsFor(p);
        if (alive && done) look.dot(c, x + w / 2, y - size - 14, 11, Look.CREAM);
    }

    private static boolean news(WolfGame g) { return !g.news.isEmpty() && (g.step == WolfStep.MORNING || g.step == WolfStep.VERDICT || g.step == WolfStep.NEWS); }

    /** The place of p among the dead of the moment, far below 0 when it is not one of them. */
    private static int shownAt(WolfGame g, int p) {
        for (int i = 0; i < g.news.size(); i++) if (g.news.get(i).player == p) return i;
        return -1 - g.size();
    }

    /** One floor for each voice against p: who gave it, or -1 for the raven. */
    private static List<Integer> voices(WolfGame g, int p) {
        List<Integer> out = new ArrayList<>();
        for (int v = 0; v < g.ballots.length; v++) if (g.ballots[v] == p) for (int k = v == g.ballotCaptain ? 2 : 1; k > 0; k--) out.add(v);
        if (g.ballotMark == p) for (int k = 0; k < 2; k++) out.add(-1);
        return out;
    }
}
