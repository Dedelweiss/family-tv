package com.ivantrj.glasslauncher;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;

import java.util.ArrayList;
import java.util.List;

/** Où est-ce ?, the answer: the pawns land on the map from the furthest to the nearest, then the flag falls where it was. */
final class GeoAnswer {

    private static final RectF FREE = new RectF(150, 400, 1270, 960); // left of the list, under the name
    private static final float LIST = 1390, EACH = 480, FALL = 420, PAWN = 118, FLY = 420;

    private final Look look;
    private final Party party;
    private final GeoGame game;
    private final GeoSpot spot;
    private final List<Integer> order = new ArrayList<>(); // as they land
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG), veil = new Paint(), top = new Paint(), foot = new Paint();
    final GeoMap.View view;
    private Bitmap map;
    private boolean begun;
    private float age;
    private int heard, blown; // the sounds already played

    GeoAnswer(Look look, Party party, GeoGame game, GeoSpot spot) {
        this.look = look;
        this.party = party;
        this.game = game;
        this.spot = spot;
        List<double[]> places = new ArrayList<>();
        places.add(new double[] {spot.lat, spot.lon});
        for (int p = 0; p < party.size(); p++) if (game.guess[p] != null) {
            places.add(game.guess[p]);
            order.add(p);
        }
        order.sort((a, b) -> Double.compare(game.km[b], game.km[a]));
        view = GeoMap.around(places, FREE, game.ground == GeoGame.Ground.FRANCE ? .008 : .05);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(5);
        line.setPathEffect(new DashPathEffect(new float[] {16, 12}, 0));
        veil.setShader(new LinearGradient(1240, 0, 1500, 0, 0x00081C18, 0xE8081C18, Shader.TileMode.CLAMP));
        foot.setShader(new LinearGradient(0, 960, 0, 1080, 0x00081C18, 0xD8081C18, Shader.TileMode.CLAMP));
        top.setShader(new LinearGradient(0, 0, 0, 300, 0xD8081C18, 0x00081C18, Shader.TileMode.CLAMP));
    }

    /** The map is ready; without it the sea alone. */
    void begin(Bitmap bmp) {
        map = bmp;
        begun = true;
    }

    private float flagAt() { return 500 + order.size() * EACH; }

    /** In a duel the blows come after the points. */
    private float blowAt() { return flagAt() + FALL + 1300; }

    boolean settled() { return age > (game.life == null ? flagAt() + FALL + 900 : blowAt() + FLY + 1500); }

    void draw(Canvas c, float dt) {
        if (begun) age += dt;
        c.drawColor(0xFF1B5A60);
        if (map != null) look.sheet(c, map, 0, 0, Look.W, Look.H);
        c.drawRect(0, 0, Look.W, 300, top);
        c.drawRect(1240, 0, Look.W, Look.H, veil);
        c.drawRect(0, 960, Look.W, Look.H, foot);
        boolean told = age > flagAt() + FALL;
        float x = view.sx(spot.lon), y = view.sy(spot.lat);
        if (told) for (int p : order) way(c, p, x, y);
        for (int k = 0; k < order.size(); k++) pawn(c, order.get(k), age - 500 - k * EACH);
        if (age > flagAt()) flag(c, x, y, age - flagAt());
        if (told) {
            look.titleFit(c, spot.name(game.ground == GeoGame.Ground.WORLD), 96, 160, 104, 1180, Look.CREAM, Paint.Align.LEFT);
            look.say(c, spot.credit, 96, 212, 26, Look.CREAM, Paint.Align.LEFT);
        }
        list(c, told);
        if (game.life != null && age > blowAt()) blows(c, age - blowAt());
    }

    /** Falls, then stays. A sound when it touches the ground. */
    private void pawn(Canvas c, int p, float since) {
        if (since <= 0) return;
        float t = Math.min(1, since / FALL), x = view.sx(game.guess[p][1]), y = view.sy(game.guess[p][0]);
        if (t == 1 && heard <= order.indexOf(p)) {
            heard = order.indexOf(p) + 1;
            Sounds.play("land");
        }
        look.footing(c, x, y + 4, PAWN * (.6f + .4f * t));
        look.piece(c, party.pawn(p), x, y + 6 - (1 - t * t) * 620, PAWN);
    }

    private void flag(Canvas c, float x, float y, float since) {
        float t = Math.min(1, since / FALL);
        if (t == 1 && heard <= order.size()) {
            heard = order.size() + 1;
            Sounds.play("slam");
        }
        if (t == 1) { // one wave round the place, then nothing moves
            float wave = Math.min(1, (since - FALL) / 700);
            line.setPathEffect(null);
            line.setColor(Look.alpha(Look.CREAM, 1 - wave));
            c.drawOval(x - 130 * wave, y - 70 * wave, x + 130 * wave, y + 70 * wave, line);
        }
        look.footing(c, x, y + 4, 150);
        look.piece(c, "flag", x + 34, y + 8 - (1 - t * t) * 700, 170);
    }

    private void way(Canvas c, int p, float x, float y) {
        if (line.getPathEffect() == null) line.setPathEffect(new DashPathEffect(new float[] {16, 12}, 0));
        line.setColor(Look.INK);
        float px = view.sx(game.guess[p][1]), py = view.sy(game.guess[p][0]);
        c.drawLine(px, py + 3, x, y + 3, line);
        line.setColor(Look.player(p));
        c.drawLine(px, py, x, y, line);
    }

    private float rowY(int k) { return 110 + k * Math.min(150, 880f / party.size()); }

    /** From the best of the round, a bolt for each of those it wounds. */
    private void blows(Canvas c, float since) {
        List<Integer> rows = rows(true);
        float h = Math.min(150, 880f / party.size()) - 18, t = Math.min(1, since / FLY), after = Math.max(0, since - FLY) / 1300;
        boolean any = false;
        for (int k = 0; k < rows.size(); k++) {
            int p = rows.get(k);
            if (game.hurt[p] == 0) continue;
            any = true;
            float x = LIST + 40, y = rowY(k) + h * .8f, from = rowY(0) + h * .8f;
            if (t < 1) look.piece(c, "power_bolt", x - 210 * (float) Math.sin(t * Math.PI), from + (y - from) * t * t, 130);
            if (after <= 0 || after >= 1) continue;
            look.dot(c, x + 20, rowY(k) + h / 2, 40 + 130 * after, Look.alpha(Power.BOLT.color, .6f * (1 - after)));
            for (int i = 0; i < 8; i++) {
                double a = i * Math.PI / 4;
                look.dot(c, x + 20 + 170 * after * (float) Math.cos(a), rowY(k) + h / 2 + 120 * after * (float) Math.sin(a), 11 * (1 - after), Look.CREAM);
            }
            look.solidTitle(c, "-" + BlocksPainter.points(game.hurt[p]), LIST - 250, rowY(k) + h * .72f - 34 * after, 84, Look.alpha(Look.PLAYERS[0], Math.min(1, 3 * (1 - after))), Look.alpha(Look.INK, Math.min(1, 3 * (1 - after))));
        }
        if (any && blown == 0) {
            blown = 1;
            Sounds.play("bonus");
        } else if (any && blown == 1 && t == 1) {
            blown = 2;
            Sounds.play("thunder");
            Glow.show(Power.BOLT.color);
        }
    }

    /** What the bar shows: the life before the blow, then what is left of it. */
    private float life(int p) { return game.life[p] + game.hurt[p] * (1 - Math.max(0, Math.min(1, (age - blowAt() - FLY) / 700))); }

    private void lifeBar(Canvas c, int p, float y, float h, int ink) {
        float full = 434 - 24;
        look.rect(c, LIST + 12, y + h - 13, full, 10, Look.alpha(ink, .25f));
        look.rect(c, LIST + 12, y + h - 13, full * life(p) / GeoGame.LIFE, 10, ink);
        look.say(c, life(p) < 1 ? "à terre" : BlocksPainter.points(Math.round(life(p))) + " de vie", LIST + 414, y + h * .8f - 6, 25, ink, Paint.Align.RIGHT);
    }

    private List<Integer> rows(boolean told) {
        List<Integer> rows = new ArrayList<>(order);
        java.util.Collections.reverse(rows);
        for (int p = 0; p < party.size(); p++) if (!rows.contains(p)) rows.add(p);
        if (!told) java.util.Collections.sort(rows); // nothing is given away before
        return rows;
    }

    /** The nearest first. The points arrive with the flag. */
    private void list(Canvas c, boolean told) {
        List<Integer> rows = rows(told);
        float step = Math.min(150, 880f / rows.size()), h = step - 18;
        for (int k = 0; k < rows.size(); k++) {
            int p = rows.get(k);
            float y = 110 + k * step;
            boolean first = told && k == 0 && game.km[p] >= 0;
            int face = first ? Look.player(p) : Look.SLAB, ink = Look.readableOn(face);
            look.block(c, LIST, y, 434, h, 14, face);
            look.rect(c, LIST, y, 10, h, Look.player(p));
            float size = Math.min(110, h * 1.05f);
            look.piece(c, party.pawn(p), LIST + 62, y + h - 4, size);
            look.titleFit(c, party.names[p], LIST + 122, y + h * .46f, 38, 170, ink, Paint.Align.LEFT);
            look.say(c, told ? GeoGame.far(game.km[p]) : game.guess[p] == null ? "rien posé" : "", LIST + 122, y + h * .8f, 27, ink, Paint.Align.LEFT);
            if (game.life != null) lifeBar(c, p, y, h, ink);
            if (!told) continue;
            float grow = Math.min(1, (age - flagAt() - FALL) / 800);
            look.title(c, BlocksPainter.points(Math.round(game.gained[p] * grow)), LIST + 414, y + h * .46f, 40, game.best(p) == p ? ink : Look.alpha(ink, .45f),  Paint.Align.RIGHT);
            if (game.life == null) look.say(c, BlocksPainter.points(game.scores[p]) + " en tout", LIST + 414, y + h * .8f, 25, ink, Paint.Align.RIGHT);
        }
    }
}
