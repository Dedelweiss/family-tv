package com.ivantrj.glasslauncher;

import android.graphics.Canvas;
import android.graphics.Paint;

/** While everyone walks on their phone: a road each on the TV, and how far one has gone. It tells nothing of the place. */
final class GeoLanes {

    private static final float LEFT = 96, ROAD = 470, END = 1824, TOP = 300, BOTTOM = 1010, SHORTEST = 400;

    private final Look look;
    private final Party party;
    private final GeoGame game;
    private final GeoStreet street;
    private final float[] at, hop;
    private float scale = SHORTEST; // metres from one end of the road to the other

    GeoLanes(Look look, Party party, GeoGame game, GeoStreet street) {
        this.look = look;
        this.party = party;
        this.game = game;
        this.street = street;
        at = new float[party.size()];
        hop = new float[party.size()];
    }

    void draw(Canvas c, float dt) {
        if (street.watch() != null) {
            under(c);
            return;
        }
        double far = SHORTEST;
        for (double m : street.walked) far = Math.max(far, m * 1.2);
        float ease = Math.min(1, dt / 260);
        scale += (far - scale) * ease;
        look.solidTitle(c, "Promenez-vous", LEFT, 232, 150, Look.INK, Look.PLAYERS[0]);
        float step = Math.min(220, (BOTTOM - TOP) / party.size());
        for (int p = 0; p < at.length; p++) {
            float before = at[p];
            at[p] += (street.walked[p] - at[p]) * ease;
            hop[p] = Math.abs(street.walked[p] - before) > 1 ? hop[p] + dt : 0; // walks while it catches up
            lane(c, p, TOP + p * step, step - 16);
        }
    }

    /** The names around the views: each one under its own. */
    private void under(Canvas c) {
        look.title(c, "Où sont-ils ?", LEFT, 132, 72, Look.INK, Paint.Align.LEFT);
        int n = party.size();
        float w = (Look.W - 2 * LEFT + 24) / n;
        for (int p = 0; p < n; p++) {
            street.watch().out(p, game.out(p));
            card(c, p, LEFT + p * w, 884, w - 24, 150);
        }
    }

    private void card(Canvas c, int p, float x, float y, float w, float h) {
        boolean sure = game.sure[p];
        int face = sure ? Look.player(p) : Look.SLAB, ink = Look.readableOn(face);
        look.block(c, x, y + 14, w, h - 14, 14, face);
        look.piece(c, party.pawn(p), x + 74, y + h - 8, 140);
        look.titleFit(c, party.names[p], x + 150, y + 78, 52, w - 290, ink, Paint.Align.LEFT);
        look.say(c, state(p) + (game.out(p) ? "" : ", " + length(street.walked[p])), x + 150, y + 118, 30, ink, Paint.Align.LEFT);
        if (!game.out(p)) compass(c, x + w - 66, y + 82, 46, street.watch().heading[p]);
        if (game.life == null) return;
        look.rect(c, x, y + h - 10, w, 10, Look.alpha(Look.INK, .5f));
        look.rect(c, x, y + h - 10, w * game.life[p] / GeoGame.LIFE, 10, sure ? Look.CREAM : Look.player(p));
    }

    /** What is above is straight ahead of the one who walks; the red point shows the north. */
    private void compass(Canvas c, float x, float y, float r, float heading) {
        look.dot(c, x, y, r, Look.INK);
        c.save();
        c.rotate(-heading, x, y);
        needle(c, x, y, r * .5f, -1, Look.PLAYERS[0]);
        needle(c, x, y, r * .5f, 1, Look.CREAM);
        look.title(c, "N", x, y - r * .54f, 21, Look.CREAM, Paint.Align.CENTER);
        c.restore();
    }

    private void needle(Canvas c, float x, float y, float r, int way, int ink) {
        for (int i = 0; i < r; i++) look.rect(c, x - (r - i) * .3f, y + way * i - .5f, (r - i) * .6f, 1.6f, ink);
    }

    private String state(int p) { return game.out(p) ? "à terre" : game.sure[p] ? "pion posé" : game.guess[p] != null ? "hésite encore" : "cherche"; }

    private void lane(Canvas c, int p, float y, float h) {
        boolean sure = game.sure[p], out = game.out(p);
        int face = sure ? Look.player(p) : Look.SLAB, ink = Look.alpha(Look.readableOn(face), out ? .5f : 1);
        look.block(c, LEFT, y, ROAD - LEFT - 30, h, 12, face);
        look.titleFit(c, party.names[p], LEFT + 22, y + h * .5f, Math.min(48, h * .42f), ROAD - LEFT - 74, ink, Paint.Align.LEFT);
        look.say(c, state(p), LEFT + 22, y + h * .82f, Math.min(30, h * .26f), ink, Paint.Align.LEFT);
        if (game.life != null) {
            look.rect(c, LEFT, y + h - 8, ROAD - LEFT - 30, 8, Look.alpha(Look.INK, .5f));
            look.rect(c, LEFT, y + h - 8, (ROAD - LEFT - 30) * game.life[p] / GeoGame.LIFE, 8, sure ? Look.CREAM : Look.player(p));
        }
        if (out) return;
        look.rect(c, ROAD, y, END - ROAD, h, Look.alpha(Look.INK, .82f));
        look.rect(c, ROAD, y, END - ROAD, 4, Look.alpha(Look.CREAM, .7f));
        look.rect(c, ROAD, y + h - 4, END - ROAD, 4, Look.alpha(Look.CREAM, .7f));
        for (float x = ROAD + 24; x < END - 250; x += 96) look.rect(c, x, y + h / 2 - 3, 48, 6, Look.alpha(Look.PLAYERS[1], .75f));
        float size = Math.min(190, h * 1.05f), x = ROAD + size * .6f + (END - ROAD - size * 1.2f - 210) * Math.min(1, at[p] / scale);
        look.rect(c, ROAD, y + h / 2 - 5, x - ROAD, 10, Look.player(p));
        look.footing(c, x, y + h * .9f, size);
        look.piece(c, party.pawn(p), x, y + h * .9f - 14 * (float) Math.abs(Math.sin(hop[p] / 90)), size);
        look.title(c, at[p] < 1 ? "0 m" : length(at[p]), END - 24, y + h * .5f + 15, Math.min(46, h * .5f), Look.CREAM, Paint.Align.RIGHT);
    }

    /** "340 m", "1,2 km". */
    static String length(double m) {
        return m < 995 ? Math.round(m / 10) * 10 + " m" : String.format(java.util.Locale.FRANCE, "%.1f km", m / 1000);
    }
}
