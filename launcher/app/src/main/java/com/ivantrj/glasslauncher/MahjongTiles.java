package com.ivantrj.glasslauncher;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;

import java.util.List;

/** What is painted on the tiles: the old signs, the figures of our games, or the family's photos. */
final class MahjongTiles {

    static final int FACES = 36;
    private static final int RED = 0xFFD8402A, GREEN = 0xFF1F7A5C, BLUE = 0xFF1D62B5, BLACK = 0xFF14322A;
    private static final String[] NUMBERS = {"一", "二", "三", "四", "五", "六", "七", "八", "九"}, SIGNS = {"東", "南", "西", "北", "中", "發"};
    private static final String[] FIGURES = {"lighthouse0", "sailboat1", "train2", "crepe3", "suitcase4", "umbrella0", "goose4", "house", "hotel", "plane", "beach", "luggage",
            "wolf", "seer", "witch", "hunter", "cupid", "girl", "thief", "saviour", "elder", "fool", "goat", "fox", "raven", "bear", "knight", "angel", "piper", "captain",
            "king1", "queen0", "mine", "pencil", "blocks", "whitewolf"};
    /** Where the dots go on a grid of 3 by 3, a digit for each. */
    private static final String[] DOTS = {"4", "28", "048", "0268", "02468", "023568", "0124568", "01235678", "012345678"};

    private final Look look;
    private final List<Bitmap> photos; // null for the drawn faces
    private final boolean figures;

    MahjongTiles(Look look, List<Bitmap> photos, boolean figures) {
        this.look = look;
        this.photos = photos;
        this.figures = figures;
    }

    int faces() { return photos != null ? Math.min(FACES, photos.size()) : FACES; }

    void draw(Canvas c, int face, float x, float y, float w, float h) {
        if (photos != null) {
            float side = w - 10;
            look.picture(c, photos.get(face), x + 5, y + (h - side) / 2, side, 1);
        } else if (figures) {
            look.piece(c, FIGURES[face], x + w / 2, y + h * .92f, Math.min(w, h) * .92f);
        } else if (face < 9) {
            dots(c, face, x, y, w, h);
        } else if (face < 18) {
            bamboo(c, face - 9, x, y, w, h);
        } else if (face < 27) {
            sign(c, NUMBERS[face - 18], x + w / 2, y + h * .45f, h * .38f, BLACK);
            sign(c, "萬", x + w / 2, y + h * .87f, h * .4f, RED);
        } else {
            special(c, face - 27, x, y, w, h);
        }
    }

    private void sign(Canvas c, String s, float x, float baseline, float size, int color) { look.say(c, s, x, baseline, size, color, Paint.Align.CENTER); }

    private void dots(Canvas c, int n, float x, float y, float w, float h) {
        float r = n == 0 ? w * .3f : w * .135f;
        for (char d : DOTS[n].toCharArray()) {
            int k = d - '0';
            float cx = x + w * (.21f + .29f * (k % 3)), cy = y + h * (.2f + .3f * (k / 3));
            int color = n == 0 || k == 4 ? RED : k / 3 == 0 ? BLUE : k / 3 == 2 ? GREEN : BLUE;
            look.dot(c, cx, cy, r, color);
            look.dot(c, cx, cy, r * .6f, 0xFFFFF6E4);
            look.dot(c, cx, cy, r * .36f, color);
        }
    }

    private void bamboo(Canvas c, int n, float x, float y, float w, float h) {
        float bw = n == 0 ? w * .2f : w * .13f, bh = n == 0 ? h * .7f : h * .24f;
        for (char d : DOTS[n].toCharArray()) {
            int k = d - '0', color = n == 0 || k == 4 ? RED : GREEN;
            float cx = x + w * (.21f + .29f * (k % 3)), cy = y + h * (.2f + .3f * (k / 3));
            look.rect(c, cx - bw / 2, cy - bh / 2, bw, bh, color);
            look.rect(c, cx - bw * .7f, cy - bh * .5f, bw * 1.4f, bh * .13f, color);
            look.rect(c, cx - bw * .7f, cy - bh * .06f, bw * 1.4f, bh * .13f, color);
            look.rect(c, cx - bw * .7f, cy + bh * .37f, bw * 1.4f, bh * .13f, color);
        }
    }

    /** Four winds, three dragons, a flower and a sun. */
    private void special(Canvas c, int n, float x, float y, float w, float h) {
        float cx = x + w / 2, cy = y + h / 2;
        if (n < 6) {
            sign(c, SIGNS[n], cx, cy + h * .22f, h * .6f, n < 4 ? BLUE : n == 4 ? RED : GREEN);
        } else if (n == 6) {
            look.frame(c, x + w * .2f, y + h * .2f, w * .6f, h * .6f, w * .07f, BLUE);
        } else {
            int petal = n == 7 ? 0xFFE0527A : 0xFFE8952A;
            for (int i = 0; i < 8; i++) {
                double a = i * Math.PI / 4;
                look.dot(c, cx + (float) Math.cos(a) * w * .25f, cy + (float) Math.sin(a) * w * .25f, w * (n == 7 ? .13f : .06f), petal);
            }
            look.dot(c, cx, cy, w * (n == 7 ? .12f : .19f), n == 7 ? 0xFFFFC765 : petal);
        }
    }
}
