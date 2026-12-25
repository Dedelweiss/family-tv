package com.ivantrj.glasslauncher;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/**
 * How somebody leaves the village, played like a puppet show in the middle of the square. When it
 * is over a werewolf shows its face, and somebody the village was wrong about floats away.
 */
final class WolfDeaths {

    static final float X = 960, FLOOR = 800, SIZE = 250;
    private static final float ACT = 2700, TRUTH = 1900, PUFF = 420;

    private final Look look;
    private final Party party;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();

    WolfDeaths(Look look, Party party) {
        this.look = look;
        this.party = party;
    }

    /** A vote ends in another way every day; the night keeps its secret unless the players chose otherwise. */
    static String act(WolfGame g, WolfTable.Death d) {
        boolean open = g.causesShown || d.cause == WolfTable.Cause.VOTE || d.cause == WolfTable.Cause.LOVE || d.cause == WolfTable.Cause.SHOT;
        return !open ? "taken" : d.scene;
    }

    private static boolean wolf(WolfGame g, WolfTable.Death d) { return d.cause == null ? became(d) : g.role[d.player].wolf(); }

    private static boolean became(WolfTable.Death d) { return d.scene.equals("bitten") || d.scene.equals("child"); }

    /** Only the vote says when it was wrong: at night everybody knows. */
    private static boolean truth(WolfGame g, WolfTable.Death d) { return wolf(g, d) || d.cause == WolfTable.Cause.VOTE; }

    static float length(WolfGame g, WolfTable.Death d) { return ACT + (truth(g, d) ? TRUTH : PUFF); }

    /** The sounds that begin between those two instants. */
    static void listen(WolfGame g, WolfTable.Death d, float from, float to) {
        if (from <= 0 && to > 0) Sounds.play(d.cause != null ? act(g, d) : d.scene.equals("child") ? "love" : "wolves");
        if (truth(g, d) && from < ACT && to >= ACT) Sounds.play(wolf(g, d) ? "turned" : "innocent");
    }

    /** From 0 to 1 between those two shares of the act. */
    private static float part(float t, float from, float to) { return Math.max(0, Math.min(1, (t - from) / (to - from))); }

    void draw(Canvas c, WolfGame g, WolfTable.Death d, float age, long now) {
        String pawn = party.pawn(d.player);
        if (age < ACT) {
            float t = age / ACT;
            switch (act(g, d)) {
                case "taken": taken(c, pawn, t, now); break;
                case "saved": case "shield": case "elder": guarded(c, g, d, t, now); break;
                case "bitten": case "child": bitten(c, pawn, t, now, d.scene.equals("bitten")); break;
                case "wolves": eaten(c, pawn, t, now); break;
                case "poison": poisoned(c, pawn, t, now); break;
                case "shot": shot(c, pawn, t); break;
                case "love": heartbroken(c, pawn, t); break;
                case "rust": cut(c, pawn, t); break;
                case "pyre": burnt(c, pawn, t, now); break;
                case "guillotine": beheaded(c, pawn, t, now); break;
                default: thrown(c, pawn, t); break;
            }
            return;
        }
        float u = Math.min(1, (age - ACT) / (truth(g, d) ? TRUTH : PUFF));
        if (wolf(g, d)) turned(c, became(d) ? "wolf" : g.role[d.player].art, u, now);
        else if (truth(g, d)) innocent(c, pawn, u);
        else if (d.cause == null) look.piece(c, pawn, X, FLOOR, SIZE);
        if (d.cause != null || became(d)) puff(c, truth(g, d) ? u * 1.7f : u, 0xFFE9E2CF);
    }

    private void pawn(Canvas c, String art, float x, float floor, float size, float angle) {
        c.save();
        c.rotate(angle, x, floor - size * .4f);
        look.piece(c, art, x, floor, size);
        c.restore();
    }

    private void line(Canvas c, int color, float... p) {
        path.rewind();
        path.moveTo(p[0], p[1]);
        for (int i = 2; i < p.length; i += 2) path.lineTo(p[i], p[i + 1]);
        path.close();
        paint.setColor(color);
        c.drawPath(path, paint);
    }

    // ---------------------------------------------------------------- what the night does

    /** Night comes back over the square; when its mist lifts, nobody is there. Nothing says why. */
    private void taken(Canvas c, String pawn, float t, long now) {
        float dark = part(t, 0, .3f) * (1 - part(t, .78f, 1)), close = part(t, .08f, .48f), lift = part(t, .66f, .98f), gone = 1 - part(t, .46f, .6f);
        look.rect(c, 0, 0, Look.W, Look.H, Look.alpha(0xFF0B1230, .72f * dark));
        if (gone > 0) pawn(c, pawn, X + 4 * close * (float) Math.sin(now / 24.0), FLOOR, SIZE * gone, 0);
        for (int i = 0; i < 30; i++) {
            double a = i * 2.4 + now / 2100.0 * (i % 2 == 0 ? 1 : -1);
            float far = 640 - 500 * close + 460 * lift, r = far * (.35f + .65f * (i * 7 % 10) / 10f);
            look.dot(c, X + (float) Math.cos(a) * r, FLOOR - 120 + (float) Math.sin(a) * r * .5f - 120 * lift, 60 + i % 4 * 18, Look.alpha(i % 3 == 0 ? 0xFF8A93C4 : i % 3 == 1 ? 0xFF5D679E : 0xFF3C4678, .6f * close * (1 - lift)));
        }
    }

    /** The wolf creeps in, leaps at a third of the way, and only marks of claws stay. */
    private void eaten(Canvas c, String pawn, float t, long now) {
        float creep = part(t, 0, .3f), leap = part(t, .3f, .38f), away = part(t, .72f, 1);
        float shake = (creep < 1 ? 3 : t < .62f ? 14 * (1 - part(t, .4f, .62f)) : 0) * (float) Math.sin(now / 16.0);
        float gone = 1 - part(t, .48f, .66f);
        if (gone > 0) pawn(c, pawn, X + shake, FLOOR, SIZE * gone, shake);
        float wolfX = X + 620 - 330 * creep - 250 * leap + 700 * away, size = 300 + 110 * leap;
        if (away < 1) look.piece(c, "wolf", wolfX, FLOOR + 16 - 90 * (float) Math.sin(Math.PI * leap), size);
        float claw = part(t, .38f, .52f), fade = 1 - part(t, .8f, 1);
        if (claw == 0) return;
        for (int i = 0; i < 4; i++) {
            float x = X + 190 - i * 74, y = FLOOR - 300 + i * 12, dx = -150 * claw, dy = 300 * claw, w = 17;
            line(c, Look.alpha(0xFFD8331B, fade), x, y, x + dx * .5f + w, y + dy * .5f, x + dx, y + dy, x + dx * .5f - w, y + dy * .5f);
            line(c, Look.alpha(Look.CREAM, fade), x, y + 6, x + dx * .5f + 5, y + dy * .5f, x + dx, y + dy - 6, x + dx * .5f - 5, y + dy * .5f);
        }
    }

    /** The wolf leaps, and something throws it back. */
    private void guarded(Canvas c, WolfGame g, WolfTable.Death d, float t, long now) {
        float creep = part(t, 0, .28f), leap = part(t, .3f, .38f), back = part(t, .38f, .66f), ring = part(t, .37f, .62f), stand = part(t, .05f, .22f);
        look.piece(c, party.pawn(d.player), X + (creep < 1 ? 3 * (float) Math.sin(now / 16.0) : 0), FLOOR, SIZE);
        if (back < 1) pawn(c, "wolf", X + 620 - 330 * creep - 150 * leap + 720 * back, FLOOR + 16 - 90 * (float) Math.sin(Math.PI * leap) - 240 * (float) Math.sin(Math.PI * back), 300 + 40 * leap, 200 * back);
        if (!d.scene.equals("elder")) look.piece(c, d.scene.equals("saved") ? "witch" : "saviour", X - 230, FLOOR + 10, 210 * stand * (1 + .18f * (float) Math.sin(Math.PI * ring)));
        if (ring <= 0 || ring >= 1) return;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(26 * (1 - ring));
        paint.setColor(Look.alpha(d.scene.equals("saved") ? 0xFF9BE870 : 0xFFFFE08A, 1 - ring));
        c.drawCircle(X, FLOOR - SIZE * .45f, 150 + 190 * ring, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    /** One bite, or a great sorrow: the pawn shivers, then turned() shows what it became. */
    private void bitten(Canvas c, String pawn, float t, long now, boolean bite) {
        float creep = part(t, 0, .28f), leap = part(t, .3f, .38f), away = part(t, .44f, .7f), ill = part(t, bite ? .4f : .1f, 1);
        look.piece(c, pawn, X + 13 * ill * (float) Math.sin(now / 19.0), FLOOR, SIZE * (1 + .1f * ill * (float) Math.sin(now / 90.0)));
        if (bite && away < 1) look.piece(c, "father", X + 620 - 330 * creep - 150 * leap + 620 * away, FLOOR + 16 - 90 * (float) Math.sin(Math.PI * leap), 320);
    }

    private void poisoned(Canvas c, String pawn, float t, long now) {
        float pour = part(t, .02f, .2f), sick = part(t, .18f, .6f), gone = 1 - part(t, .72f, .95f);
        look.footing(c, X, FLOOR, SIZE * gone);
        if (gone > 0) pawn(c, pawn, X, FLOOR, SIZE * gone, 13 * sick * (float) Math.sin(now / 130.0));
        if (t < .34f) pawn(c, "witch", X - 210 + 40 * pour, FLOOR - 160, 190 * (1 - part(t, .28f, .34f)), 62 * pour);
        for (int i = 0; i < 26; i++) {
            float at = (i * 37 % 100) / 100f * .62f + .14f, life = part(t, at, at + .26f);
            if (life == 0 || life == 1) continue;
            float x = X + (i * 53 % 230 - 115) * (1 + .3f * life) + 9 * (float) Math.sin(life * 9 + i), y = FLOOR - 20 - 330 * life, r = 7 + i * 7 % 17;
            look.dot(c, x, y, r, Look.alpha(i % 3 == 0 ? 0xFFB06BEA : 0xFF7FE05A, .85f * (1 - life)));
            look.dot(c, x - r * .3f, y - r * .35f, r * .26f, Look.alpha(0xFFFFFFFF, .8f * (1 - life)));
        }
        float cloud = part(t, .55f, .8f);
        for (int i = 0; i < 9 && cloud > 0; i++) look.dot(c, X + (i % 5 - 2) * 62, FLOOR - 50 - i % 3 * 66, 78 * cloud, Look.alpha(i % 2 == 0 ? 0xFF6CC24A : 0xFF8AD96A, .42f * (1 - part(t, .85f, 1))));
    }

    /** Aimed at, then hit: it flies away over the roofs. */
    private void shot(Canvas c, String pawn, float t) {
        float aim = part(t, 0, .18f), flash = part(t, .2f, .3f), fly = part(t, .21f, .72f);
        if (fly < 1) pawn(c, pawn, X + 560 * fly, FLOOR - 1500 * fly * (1 - fly * .62f), SIZE * (1 - .55f * fly), 900 * fly);
        if (t < .21f) {
            float r = 320 - 190 * aim;
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(9);
            paint.setColor(0xFFD8331B);
            c.drawCircle(X, FLOOR - SIZE * .45f, r, paint);
            paint.setStyle(Paint.Style.FILL);
            for (int i = 0; i < 4; i++) look.rect(c, X - 4 + (i == 0 ? -r : i == 1 ? r - 60 : 0), FLOOR - SIZE * .45f - 4 + (i == 2 ? -r : i == 3 ? r - 60 : 0), i < 2 ? 68 : 9, i < 2 ? 9 : 68, 0xFFD8331B);
        }
        if (flash > 0 && flash < 1) {
            look.rect(c, 0, 0, Look.W, Look.H, Look.alpha(0xFFFFF6D8, .7f * (1 - flash)));
            for (int i = 0; i < 12; i++) {
                double a = i * Math.PI / 6;
                float s = (float) Math.sin(a), k = (float) Math.cos(a), r = 90 + 210 * flash, y = FLOOR - SIZE * .45f;
                line(c, i % 2 == 0 ? 0xFFFFC765 : 0xFFEF4A26, X + k * r, y + s * r, X + k * 60 - s * 20, y + s * 60 + k * 20, X + k * 60 + s * 20, y + s * 60 - k * 20);
            }
        }
    }

    /** The heart beats, breaks, and its two halves fall apart. */
    private void heartbroken(Canvas c, String pawn, float t) {
        float broken = part(t, .16f, .24f), falls = part(t, .24f, .8f), gone = 1 - part(t, .55f, .95f);
        if (gone > 0) pawn(c, pawn, X, FLOOR + 10 * part(t, .3f, .6f), SIZE * gone, -12 * part(t, .3f, .6f));
        float beat = 1 + .1f * (float) Math.sin(t * 60) * (1 - broken), fade = 1 - part(t, .6f, .82f);
        for (int side = -1; side < 2; side += 2) {
            c.save();
            c.translate(X + side * (10 * broken + 90 * falls), FLOOR - 350 + 210 * falls * falls);
            c.rotate(side * 38 * falls);
            c.scale(side * beat, beat);
            path.rewind();
            path.moveTo(0, -36);
            path.cubicTo(20, -100, 122, -84, 104, -4);
            path.cubicTo(94, 40, 40, 72, 0, 108);
            if (broken > 0) {
                path.lineTo(side * 18, 70);
                path.lineTo(side * -14, 32);
                path.lineTo(side * 18, -4);
            }
            path.close();
            paint.setColor(Look.alpha(side < 0 ? 0xFFEF4A6A : 0xFFD93458, fade));
            c.drawPath(path, paint);
            c.restore();
        }
    }

    /** The rusty sword of the knight. */
    private void cut(Canvas c, String pawn, float t) {
        float swing = part(t, .1f, .22f), gone = 1 - part(t, .6f, .9f), shake = 16 * (1 - part(t, .22f, .5f)) * (swing == 1 ? 1 : 0);
        if (gone > 0) pawn(c, pawn, X + shake * (float) Math.sin(t * 160), FLOOR, SIZE * gone, 0);
        if (t < .4f) pawn(c, "knight", X - 330 + 180 * swing, FLOOR - 70, 230, -40 + 100 * swing);
        float fade = 1 - part(t, .3f, .6f), len = 460 * swing;
        if (swing > 0) line(c, Look.alpha(0xFFFFE3B0, fade), X - 230, FLOOR - 320, X - 230 + len * .5f, FLOOR - 320 + len * .32f + 13, X - 230 + len, FLOOR - 320 + len * .66f, X - 230 + len * .5f, FLOOR - 320 + len * .32f - 13);
        for (int i = 0; i < 22 && swing == 1; i++) {
            float life = part(t, .22f + i % 5 * .03f, .72f + i % 5 * .04f);
            look.dot(c, X + (i * 47 % 300 - 150) * (.5f + life), FLOOR - 210 - i * 29 % 110 + 260 * life * life, 5 + i % 4 * 2, Look.alpha(i % 2 == 0 ? 0xFFB5532A : 0xFFD98445, 1 - life));
        }
    }

    // ---------------------------------------------------------------- what the village does

    private void burnt(Canvas c, String pawn, float t, long now) {
        float fire = part(t, .12f, .5f), gone = 1 - part(t, .62f, .86f), out = 1 - part(t, .88f, 1);
        look.piece(c, "stake", X, FLOOR - 40, 330);
        flames(c, fire * out, now, true);
        if (gone > 0) pawn(c, pawn, X + (fire > 0 ? 5 * (float) Math.sin(now / 34.0) : 0), FLOOR - 138 + 90 * (1 - gone), SIZE * .86f * gone, 0);
        look.piece(c, "pyre", X, FLOOR + 40, 380);
        flames(c, fire * out, now + 777, false);
        for (int i = 0; i < 20 && fire > 0; i++) {
            float life = (now / 1300f + i * .137f) % 1;
            look.dot(c, X + (i * 61 % 300 - 150) * (1 - .5f * life) + 16 * (float) Math.sin(life * 8 + i), FLOOR - 60 - 460 * life, 5, Look.alpha(0xFFFFC04A, (1 - life) * fire * out));
        }
    }

    private void flames(Canvas c, float size, long now, boolean behind) {
        if (size <= 0) return;
        int[] colors = {0xFFE8431E, 0xFFF98A22, 0xFFFFD45E};
        for (int layer = 0; layer < 3; layer++) {
            for (int i = 0; i < 7; i++) {
                float lick = .72f + .28f * (float) Math.sin(now / (92.0 + 9 * i) + i * 2.1 + layer), h = (behind ? 400 : 250) * size * lick * (1 - Math.abs(i - 3) * .15f) * (1 - layer * .27f);
                float x = X + (i - 3) * 50, w = 46 * (1 - layer * .24f), floor = FLOOR + (behind ? -20 : 26), sway = 16 * (float) Math.sin(now / 150.0 + i);
                path.rewind();
                path.moveTo(x - w, floor);
                path.cubicTo(x - w * 1.25f, floor - h * .45f, x - w * .1f + sway, floor - h * .55f, x + sway, floor - h);
                path.cubicTo(x + w * .5f + sway * .4f, floor - h * .55f, x + w * 1.3f, floor - h * .4f, x + w, floor);
                path.close();
                paint.setColor(Look.alpha(colors[layer], behind ? .95f : .86f));
                c.drawPath(path, paint);
            }
        }
    }

    /** Falls with the drum: the blade drops at 1.38 seconds. */
    private void beheaded(Canvas c, String pawn, float t, long now) {
        float fall = part(t, .455f, .512f), high = FLOOR - 335, gone = part(t, .512f, .6f), shake = fall == 1 ? 10 * (1 - part(t, .512f, .62f)) * (float) Math.sin(now / 14.0) : 0;
        float fear = t < .455f ? 4 * (float) Math.sin(now / 22.0) : 0;
        look.footing(c, X, FLOOR + 30, 420);
        look.piece(c, "guillotine", X + shake, FLOOR + 40, 560);
        if (gone < 1) pawn(c, pawn, X - 4 + fear, FLOOR - 6, SIZE * .72f * (1 - gone), 0);
        look.piece(c, "blade", X - 8 + shake, high + 60 + 258 * fall * fall, 186);
        if (fall == 1) puff(c, part(t, .512f, .8f), 0xFFE9E2CF);
    }

    /** The arm lets go at 1.12 seconds; a star twinkles where the pawn has gone. */
    private void thrown(Canvas c, String pawn, float t) {
        float swing = part(t, .415f, .47f), fly = part(t, .455f, .86f), wind = part(t, .02f, .38f), angle = -14 * wind + 104 * swing;
        float ax = X + 16, ay = FLOOR - 236, a = (float) Math.toRadians(angle), k = (float) Math.cos(a), s = (float) Math.sin(a), arm = 262;
        if (fly == 0) pawn(c, pawn, ax - arm * k + 34 * s, ay - arm * s - 34 * k + 8, 176, angle);
        else if (fly < 1) pawn(c, pawn, X + 60 + 520 * fly, 330 - 1000 * fly * (.62f - fly * .42f), 176 * (1 - .9f * fly), 1300 * fly);
        c.save();
        c.rotate(angle, ax, ay);
        look.piece(c, "spoon", ax - 118, ay + 92, 400);
        c.restore();
        look.footing(c, X, FLOOR + 20, 420);
        look.piece(c, "catapult", X, FLOOR + 40, 420);
        float star = part(t, .86f, .98f);
        if (star == 0 || star == 1) return;
        float r = 64 * (float) Math.sin(Math.PI * star), x = X + 580, y = 130;
        line(c, Look.CREAM, x, y - r, x + r * .16f, y - r * .16f, x + r, y, x + r * .16f, y + r * .16f, x, y + r, x - r * .16f, y + r * .16f, x - r, y, x - r * .16f, y - r * .16f);
    }

    // ---------------------------------------------------------------- the truth

    private void puff(Canvas c, float t, int color) {
        if (t >= 1) return;
        for (int i = 0; i < 14; i++) {
            double a = i * 2.4;
            float r = 40 + 190 * (float) Math.sqrt(t) * (.55f + .45f * (i * 7 % 10) / 10f);
            look.dot(c, X + (float) Math.cos(a) * r, FLOOR - 120 + (float) Math.sin(a) * r * .72f - 50 * t, 74 * (1 - .45f * t), Look.alpha(i % 3 == 0 ? Look.mix(color, 0xFF000000, .14f) : color, .8f * (1 - t)));
        }
    }

    /** A werewolf comes out of the smoke, too large, then settles. */
    private void turned(Canvas c, String art, float u, long now) {
        float up = part(u, .05f, .3f), size = SIZE * 1.3f * (float) (1 + .35 * Math.sin(Math.PI * up)) * up, shake = up < 1 ? 0 : 7 * (1 - part(u, .3f, .9f)) * (float) Math.sin(now / 18.0);
        for (int i = 0; i < 12; i++) {
            double a = i * Math.PI / 6 + now / 2600.0;
            float far = 430 * up, y = FLOOR - 150;
            line(c, Look.alpha(0xFFFF6A3A, .3f * (1 - part(u, .75f, 1))), X, y, X + far * (float) Math.cos(a - .09), y + far * (float) Math.sin(a - .09), X + far * (float) Math.cos(a + .09), y + far * (float) Math.sin(a + .09));
        }
        if (up > 0) look.piece(c, art, X + shake, FLOOR, size);
    }

    /** Pale, with a halo, on its way up. */
    private void innocent(Canvas c, String pawn, float u) {
        float up = part(u, .1f, 1), size = SIZE * (.95f - .25f * up), floor = FLOOR - 60 - 300 * up, x = X + 22 * (float) Math.sin(up * 7);
        int alpha = Math.round(200 * Math.min(1, up * 5) * (1 - part(up, .72f, 1)));
        c.saveLayerAlpha(x - size, floor - size * 1.5f, x + size, floor + 20, alpha);
        look.piece(c, pawn, x, floor, size);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(12);
        paint.setColor(0xFFFFD45E);
        c.drawOval(x - 62, floor - size - 40, x + 62, floor - size - 4, paint);
        paint.setStyle(Paint.Style.FILL);
        c.restore();
    }
}
