package com.ivantrj.glasslauncher;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;

import java.util.List;

/** Draws the goose game: a path that climbs from bottom left to the last town, the pawns, the die. */
final class GoosePainter {

    private static final float X = 500, FLOOR = 1010, STEP = 170, SIZE = 158;
    private static final int COLUMNS = 8;

    private final Look look;
    private final List<WeatherData.City> cities;
    private final String[] names;
    private final float[] rise = new float[Look.PLAYERS.length];

    private final boolean withDares; // otherwise their squares are plain ones

    GoosePainter(Look look, List<WeatherData.City> cities, String[] names, boolean withDares) {
        this.names = names;
        this.withDares = withDares;
        this.look = look;
        this.cities = cities;
    }

    boolean moving(GooseGame g) {
        for (int i = 0; i < g.pos.length; i++) if (rise[i] != (i == g.turn ? 1 : 0)) return true;
        return false;
    }

    private static float x(int square) {
        int i = square - 1, col = i % COLUMNS;
        return X + (i / COLUMNS % 2 == 0 ? col : COLUMNS - 1 - col) * STEP;
    }

    /** Each row is raised a little more: the path goes up. */
    private static float y(int square) { return FLOOR - SIZE - (square - 1) / COLUMNS * (STEP + 14); }

    void draw(Canvas c, GooseGame g, Dice dice, Walker walker, boolean ready, float dt) {
        for (int s = GooseGame.END; s >= GooseGame.START; s--) square(c, s);
        for (int i = 0; i < g.pos.length; i++) if (i != g.turn) pawn(c, g, i, x(g.pos[i]), y(g.pos[i]));
        float px = x(g.here()), py = y(g.here());
        if (walker.walking()) {
            float t = walker.part();
            px = x(walker.last()) + (x(walker.next()) - x(walker.last())) * t;
            py = y(walker.last()) + (y(walker.next()) - y(walker.last())) * t - (float) Math.sin(t * Math.PI) * 46;
        }
        pawn(c, g, g.turn, px, py);
        if (ready) {
            look.block(c, 100, 340, 300, 76, 12, Look.PLAYERS[g.turn]);
            look.title(c, "OK pour lancer", 250, 390, 36, Look.readableOn(Look.PLAYERS[g.turn]), Paint.Align.CENTER);
        }
        players(c, g, dt);
        dice.draw(look, c, 100, 104, 170);
    }

    private void square(Canvas c, int s) {
        GooseGame.Kind kind = GooseGame.kind(s) == GooseGame.Kind.DARE && !withDares ? GooseGame.Kind.PLAIN : GooseGame.kind(s);
        int color = color(kind), ink = Look.readableOn(color);
        float x = x(s), y = y(s);
        look.block(c, x, y, SIZE, SIZE, 12, color);
        look.say(c, String.valueOf(s), x + 12, y + 34, 28, Look.alpha(ink, .8f), Paint.Align.LEFT);
        String name = s == GooseGame.START ? "Départ" : name(kind, s);
        if (kind == GooseGame.Kind.CITY) {
            look.say(c, degrees(name), x + SIZE - 12, y + 34, 28, ink, Paint.Align.RIGHT);
            String[] words = name.split("(?<=[ -])"); // two short lines rather than one tiny one
            for (int i = 0; i < words.length; i++) {
                look.titleFit(c, words[i].trim(), x + 12, y + 68 + i * 28, 30, SIZE - 20, ink, Paint.Align.LEFT);
            }
        } else if (name != null) {
            look.titleFit(c, name, x + SIZE / 2, y + 74, 36, SIZE - 18, ink, Paint.Align.CENTER);
        }
    }

    private String name(GooseGame.Kind kind, int s) {
        switch (kind) {
            case DARE: return "Gage";
            case PHOTO: return "Photo";
            case GOOSE: return "Oie";
            case BRIDGE: return "Pont";
            case SLEEP: return "Dodo";
            case PLANE: return "Avion";
            case END: return OurPlaces.now().end().name;
            case CITY: return GooseGame.city(s).name;
            default: return null;
        }
    }

    private String degrees(String city) {
        for (WeatherData.City w : cities) if (w.name.equals(city) && w.loaded()) return Math.round(w.temp) + "°";
        return "";
    }

    private static int color(GooseGame.Kind kind) {
        switch (kind) {
            case DARE: return Look.PLAYERS[0];
            case PHOTO: return Look.PLAYERS[1];
            case CITY: return Look.PLAYERS[4];
            case GOOSE: return Look.PLAYERS[5];
            case BRIDGE: case PLANE: case SLEEP: return Look.PLAYERS[3];
            case END: return Look.CREAM;
            default: return Look.SLAB;
        }
    }

    /** Six geese fit on one square, in two rows; the one that plays stands in front. */
    private void pawn(Canvas c, GooseGame g, int player, float x, float y) {
        float size = player == g.turn ? 104 : 72;
        float px = x + 36 + player % 3 * 44, floor = y + (player < 3 && g.pos.length > 3 ? 116 : 150);
        look.footing(c, px, floor, size);
        look.piece(c, "goose" + player, px, floor, size);
    }

    private void players(Canvas c, GooseGame g, float dt) {
        int n = g.pos.length;
        for (int i = 0; i < n; i++) {
            rise[i] = GameScreen.ease(rise[i], i == g.turn ? 1 : 0, dt, 70);
            float top = 1010 - (n - i) * 94, w = 300 + 40 * rise[i];
            int face = Look.mix(Look.SLAB, Look.PLAYERS[i], rise[i]), ink = Look.readableOn(face);
            look.block(c, 100, top, w, 78, 12, face);
            look.rect(c, 100, top, 14, 78, Look.PLAYERS[i]);
            look.piece(c, "goose" + i, 156, top + 76, 88);
            look.titleFit(c, names[i], 204, top + 53, 40, 150, ink, Paint.Align.LEFT);
            String where = g.skips[i] ? "passe" : String.valueOf(g.pos[i]);
            look.title(c, where, 100 + w - 18, top + 53, 40, ink, Paint.Align.RIGHT);
        }
    }

    void drawPhoto(Canvas c, Bitmap photo, Choices choices) {
        look.rect(c, 0, 0, Look.W, Look.H, Look.alpha(Look.INK, .62f));
        look.block(c, 170, 200, 680, 680, 30, Look.CREAM);
        look.picture(c, photo, 190, 220, 640, 1);
        choices.drawInside(look, c, 950, 540, 800);
    }
}
