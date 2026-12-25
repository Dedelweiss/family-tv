package com.ivantrj.glasslauncher;

import android.graphics.Canvas;
import android.graphics.Path;

/** The pictures of the ways to play, made with the pieces of the games. */
final class WayArt {

    private WayArt() {}

    // ---------------------------------------------------------------- Où est-ce ?

    static void photos(Look look, Canvas c, float x, float floor) {
        photo(look, c, x - 92, floor - 124, -9, 0xFF2E86D1, 0xFF1F8A6A, "lighthouse0");
        photo(look, c, x + 88, floor - 112, 7, 0xFFFFC765, 0xFFEF8A3C, "beach");
    }

    /** A printed photo, a little askew. */
    private static void photo(Look look, Canvas c, float x, float y, float turn, int sky, int ground, String piece) {
        c.save();
        c.rotate(turn, x, y);
        look.rect(c, x - 98, y - 106, 212, 236, Look.alpha(Look.INK, .4f));
        look.rect(c, x - 106, y - 118, 212, 236, Look.CREAM);
        look.rect(c, x - 92, y - 104, 184, 176, sky);
        look.rect(c, x - 92, y + 28, 184, 44, ground);
        look.piece(c, piece, x, y + 66, 158);
        c.restore();
    }

    static void walk(Look look, Canvas c, float x, float floor) {
        Path road = new Path();
        road.moveTo(x - 190, floor + 6);
        road.lineTo(x - 18, floor - 200);
        road.lineTo(x + 18, floor - 200);
        road.lineTo(x + 190, floor + 6);
        road.close();
        look.shape(c, road, Look.mix(Look.INK, Look.CREAM, .16f));
        for (int i = 0; i < 4; i++) { // the dashes grow as they come closer
            float t = i / 4f, y = floor - 196 + 200 * t * t + 14 * t, h = 8 + 30 * t, w = 3 + 9 * t;
            look.rect(c, x - w / 2, y, w, h, Look.PLAYERS[1]);
        }
        look.piece(c, "plane", x + 168, floor - 128, 130);
        look.footing(c, x - 62, floor - 14, 190);
        look.piece(c, "son0", x - 62, floor - 6, 210);
        look.footing(c, x + 84, floor - 4, 110);
        look.piece(c, "luggage", x + 84, floor, 112);
    }

    static void duel(Look look, Canvas c, float x, float floor) {
        fighter(look, c, x - 142, floor, "mother1", 1, .82f);
        fighter(look, c, x + 142, floor, "father2", 2, .38f);
        look.piece(c, "power_bolt", x, floor - 34, 142);
    }

    private static void fighter(Look look, Canvas c, float x, float floor, String piece, int color, float life) {
        look.footing(c, x, floor - 6, 200);
        look.piece(c, piece, x, floor, 206);
        look.rect(c, x - 84, floor - 238, 168, 18, Look.INK);
        look.rect(c, x - 84, floor - 238, 168 * life, 18, Look.PLAYERS[color]);
    }

    // ---------------------------------------------------------------- Petits chevaux

    static void quick(Look look, Canvas c, float x, float floor) {
        look.piece(c, "start", x - 148, floor, 190); // horses look to the left
        for (int i = 0; i < 3; i++) look.rect(c, x + 178 - 22 * i, floor - 168 + 44 * i, 52 + 14 * i, 9, Look.alpha(Look.CREAM, .75f));
        look.footing(c, x + 50, floor - 6, 220);
        c.save();
        c.rotate(7, x + 50, floor);
        look.piece(c, "horse0", x + 50, floor - 12, 236);
        c.restore();
    }

    static void classic(Look look, Canvas c, float x, float floor) {
        for (int i = 3; i >= 0; i--) { // the furthest first
            float px = x - 142 + 95 * i, py = floor - 22 * i;
            look.footing(c, px, py - 4, 164);
            look.piece(c, "horse" + i, px, py, 178);
        }
    }

    static void surprises(Look look, Canvas c, float x, float floor) {
        look.piece(c, "power_potion", x + 150, floor - 122, 118);
        look.piece(c, "power_clover", x - 158, floor - 128, 112);
        look.footing(c, x, floor - 6, 210);
        look.piece(c, "horse3", x, floor, 226);
        look.footing(c, x + 156, floor, 112);
        look.piece(c, "power_crate", x + 156, floor + 4, 112);
        look.piece(c, "power_carrot", x - 158, floor + 2, 112);
    }

    // ---------------------------------------------------------------- Pong

    static void pong(Look look, Canvas c, float x, float floor) {
        look.piece(c, "pong", x, floor + 6, 290);
    }

    static void pongBonus(Look look, Canvas c, float x, float floor) {
        look.piece(c, "pong", x, floor + 2, 230);
        look.piece(c, "power_magnet", x - 164, floor - 4, 112);
        look.piece(c, "power_shield", x + 168, floor - 124, 112);
        look.piece(c, "power_bolt", x + 168, floor + 2, 100);
    }

    static void pongPairs(Look look, Canvas c, float x, float floor) {
        look.block(c, x - 208, floor - 212, 26, 116, 12, Look.PLAYERS[1]);
        look.block(c, x - 158, floor - 116, 26, 116, 12, Look.PLAYERS[1]);
        look.block(c, x + 178, floor - 212, 26, 116, 12, Look.PLAYERS[2]);
        look.block(c, x + 128, floor - 116, 26, 116, 12, Look.PLAYERS[2]);
        for (int i = 0; i < 4; i++) look.dot(c, x - 66 + 38 * i, floor - 72 - 26 * i, 7 + 5 * i, Look.alpha(Look.CREAM, .25f + .25f * i));
    }

    // ---------------------------------------------------------------- against the TV, or together

    /** Someone from the family, the game, and the TV showing its own piece. */
    static Way.Art tv(String person, String game, String shown) {
        return (look, c, x, floor) -> {
            look.rect(c, x + 96, floor - 34, 60, 30, Look.INK);
            look.block(c, x + 62, floor - 10, 128, 10, 10, Look.INK);
            look.block(c, x + 6, floor - 222, 240, 188, 16, Look.INK);
            look.rect(c, x + 18, floor - 210, 216, 164, 0xFF3C8FA0);
            look.rect(c, x + 18, floor - 84, 216, 38, 0xFF2B6B66);
            look.piece(c, shown, x + 126, floor - 52, 148);
            look.footing(c, x - 158, floor - 6, 200);
            look.piece(c, person, x - 158, floor, 206);
            look.footing(c, x - 24, floor + 2, 120);
            look.piece(c, game, x - 24, floor + 8, 124);
        };
    }

    /** Two of the family with the game between them. */
    static Way.Art friends(String left, String right, String game) {
        return (look, c, x, floor) -> {
            look.footing(c, x - 160, floor - 6, 210);
            look.piece(c, left, x - 160, floor, 214);
            look.footing(c, x + 160, floor - 6, 210);
            look.piece(c, right, x + 160, floor, 214);
            look.footing(c, x, floor + 2, 160);
            look.piece(c, game, x, floor + 8, 172);
        };
    }
}
