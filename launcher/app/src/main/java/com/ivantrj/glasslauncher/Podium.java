package com.ivantrj.glasslauncher;

import android.graphics.Canvas;
import android.graphics.Paint;

import java.util.ArrayList;
import java.util.List;

/** The three best on their steps, which rise one after the other; the others stand beside with their points. */
final class Podium {

    private static final int[] FACES = {0xFFFFC765, 0xFF3AA893, 0xFFEF4A26}, HEIGHTS = {400, 290, 200};

    private final Look look;
    private final Party party;
    private final int[] scores, place; // place: 1 for the first; equal points share it
    private final List<Integer> order = new ArrayList<>();
    private final float[] grow = new float[3];
    private float age;

    Podium(Look look, Party party, int[] scores) {
        this.look = look;
        this.party = party;
        this.scores = scores;
        place = places(scores, party.team);
        for (int i = 0; i < scores.length; i++) if (party.mates(i).get(0) == i) order.add(i); // one for each team
        order.sort((a, b) -> scores[b] - scores[a]);
    }

    static int[] places(int[] scores) { return places(scores, null); }

    /** A team ahead counts once. */
    static int[] places(int[] scores, int[] team) {
        int[] place = new int[scores.length];
        for (int i = 0; i < place.length; i++) {
            place[i] = 1;
            for (int k = 0; k < scores.length; k++) {
                boolean first = true;
                for (int j = 0; j < k; j++) if (Teams.same(team, j, k)) first = false;
                if (first && scores[k] > scores[i]) place[i]++;
            }
        }
        return place;
    }

    int place(int player) { return place[player]; }

    int first() { return order.get(0); }

    boolean moving() { return grow[0] < 1; }

    /** {@code x}: the left of the three steps; they take 900 px. */
    void draw(Canvas c, float x, float floor, float dt) {
        age += dt;
        for (int i = 0; i < 3; i++) if (age > (2 - i) * 700) grow[i] = GameScreen.ease(grow[i], 1, dt, 190); // the winner last
        for (int k : new int[] {1, 2, 0}) {
            if (k >= order.size()) continue;
            int p = order.get(k), step = Math.min(2, place[p] - 1); // equal points, equal steps
            float w = 280, left = x + (k == 0 ? 300 : k == 1 ? 0 : 600), h = HEIGHTS[step] * grow[k];
            look.shadow(c, left, floor, w, 90);
            look.block(c, left, floor - h, w, h, 28, FACES[step]);
            int ink = Look.readableOn(FACES[step]);
            List<Integer> who = party.mates(p);
            float size = who.size() == 1 ? 250 : who.size() == 2 ? 190 : 150, apart = who.size() == 1 ? 0 : Math.min(130, 190f / (who.size() - 1));
            for (int m = 0; m < who.size(); m++) look.piece(c, party.pawn(who.get(m)), left + w / 2 + (m - (who.size() - 1) / 2f) * apart, floor - h + 6, size);
            if (h < 170) continue;
            look.title(c, String.valueOf(place[p]), left + w / 2, floor - h + 120, 130, ink, Paint.Align.CENTER);
            look.titleFit(c, party.side(p), left + w / 2, floor - 20, 44, w - 30, ink, Paint.Align.CENTER);
        }
    }

    /** From this place to the last; 0 for everyone. */
    void table(Canvas c, int from, float x, float y, float w) {
        float step = Math.min(96, 620f / order.size());
        for (int k = from; k < order.size(); k++) {
            int p = order.get(k);
            float top = y + (k - from) * step;
            look.block(c, x, top, w, step - 14, 12, Look.SLAB);
            look.rect(c, x, top, 12, step - 14, Look.player(p));
            float base = top + (step - 14) / 2 + 14;
            look.title(c, String.valueOf(place[p]), x + 32, base, 40, Look.PLAYERS[1], Paint.Align.LEFT);
            look.titleFit(c, party.side(p), x + 78, base, 40, w - 240, Look.CREAM, Paint.Align.LEFT);
            look.title(c, BlocksPainter.points(scores[p]), x + w - 22, base, 42, Look.CREAM, Paint.Align.RIGHT);
        }
    }
}
