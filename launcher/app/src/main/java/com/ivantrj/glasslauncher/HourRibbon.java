package com.ivantrj.glasslauncher;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

import java.time.ZoneId;

/** The light of the whole day as two ribbons, here and in the far city: while the hour is pushed, and at rest. */
final class HourRibbon {

    private static final int INK = 0xFF0A211B, CREAM = 0xFFFFE9C4;
    private static final float RIBBON = 1728;

    private final HomeScene scene;
    private final Look look;
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final RectF box = new RectF();
    private final Bitmap[] ribbon = new Bitmap[2];
    private long ribbonDay;

    HourRibbon(HomeScene scene, Look look) {
        this.scene = scene;
        this.look = look;
    }

    private static boolean awake(float h) { return h >= 8 && h < 22; }

    void draw(Canvas c) {
        if (scene.pushing.v > .01f) hours(c);
        float rest = scene.view[HomeScene.REST].v;
        if (rest > .01f && scene.mode != HomeScene.PHOTO) day(c, rest);
    }

    /** At rest: today's light here and there, sunrise and sunset, and the hour gliding along while the day plays again. */
    private void day(Canvas c, float rest) {
        long ms = scene.time(), start = Sun.midnight(System.currentTimeMillis(), ZoneId.systemDefault());
        float y = 1080 - 148 * rest;
        paintRibbons(start);
        for (int i = 0; i < 2; i++) {
            if (ribbon[i] == null) continue;
            box.set(96, y + i * 34, 96 + RIBBON, y + 28 + i * 34);
            paint.setAlpha(Math.round(235 * rest));
            c.drawBitmap(ribbon[i], null, box, paint);
            paint.setAlpha(255);
        }
        int words = scene.mode == HomeScene.LIGHT && Daylight.inkOn(scene.light().row[1][3]) ? INK : CREAM;
        if (scene.places.home != null) {
            Sun.Day sun = scene.places.home.sun(System.currentTimeMillis());
            mark(c, "Lever du soleil ", sun.rise, start, y + 106, words);
            mark(c, "Coucher ", sun.set, start, y + 106, words);
        }
        float x = 96 + Math.max(0, Math.min(1, (ms - start) / (24 * HomeScene.HOUR))) * RIBBON;
        look.block(c, x - 5, y - 8, 10, ribbon[1] == null ? 44 : 78, 6, 0xFFEF4A26);
        look.say(c, scene.places.far == null ? "Ici" : "Ici, puis " + scene.places.far.name, 96, y + 106, 28, words, Paint.Align.LEFT);
    }

    private void mark(Canvas c, String what, long at, long start, float y, int color) {
        look.say(c, what + Places.clock(at, ZoneId.systemDefault()), 96 + (at - start) / (24 * HomeScene.HOUR) * RIBBON, y, 28, color, Paint.Align.CENTER);
    }

    private void hours(Canvas c) {
        float y = 1080 - 246 * scene.pushing.v;
        look.rect(c, 0, y, 1920, 246, INK);
        long ms = scene.clockTime(), start = Sun.midnight(ms, ZoneId.systemDefault());
        look.say(c, advice(ms, start), 96, y + 56, 34, CREAM, Paint.Align.LEFT);
        paintRibbons(start);
        bar(c, 0, "Ici", y + 86);
        if (ribbon[1] != null) bar(c, 1, scene.places.far.name, y + 140);
        look.rect(c, 92 + (ms - start) / (24 * HomeScene.HOUR) * RIBBON, y + 74, 8, 128, CREAM);
    }

    private void bar(Canvas c, int i, String who, float y) {
        if (ribbon[i] == null) return;
        box.set(96, y, 96 + RIBBON, y + 50);
        c.drawBitmap(ribbon[i], null, box, paint);
        look.rect(c, 110, y + 6, look.sayWidth(who, 28) + 20, 38, INK);
        look.say(c, who, 120, y + 35, 28, CREAM, Paint.Align.LEFT);
    }

    /** The colour of the light at every moment of the day, here and there. */
    private void paintRibbons(long start) {
        if (ribbonDay == start) return;
        ribbonDay = start;
        for (int k = 0; k < 2; k++) {
            WeatherData.City city = k == 0 ? scene.places.home : scene.places.far;
            if (city == null) continue;
            int n = 288;
            int[] pixels = new int[n];
            for (int i = 0; i < n; i++) {
                float[][] tone = Daylight.tone(Sun.at(start + i * 300_000L, city.latitude, city.longitude)[0], 0);
                pixels[i] = Daylight.argb(Daylight.mix(tone[1], tone[2], .5f), 1);
            }
            ribbon[k] = Bitmap.createBitmap(pixels, n, 1, Bitmap.Config.ARGB_8888);
        }
    }

    private String advice(long ms, long start) {
        String here = Places.clock(ms, ZoneId.systemDefault());
        WeatherData.City far = scene.places.far;
        if (far == null) return "Il est " + here + ". Gauche et droite reculent ou avancent l'heure.";
        ZoneId there = Places.zone(far);
        int first = -1, last = -1;
        for (int h = 0; h < 24; h++) {
            if (!awake(h) || !awake(Places.hour(start + h * 3_600_000L, there))) continue;
            if (first < 0) first = h;
            last = h + 1;
        }
        if (Math.abs(scene.shift.target()) < .01f) return "Il est " + Places.clock(ms, there) + " à " + far.name + ". Gauche et droite reculent ou avancent l'heure.";
        boolean up = awake(Places.hour(ms, ZoneId.systemDefault())), upThere = awake(Places.hour(ms, there));
        String when = first < 0 ? "" : " Appeler plutôt entre " + first + " h et " + last + " h.";
        return "Quand il est " + here + " ici, il est " + Places.clock(ms, there) + " à " + far.name + ". "
                + (up && upThere ? "C'est le bon moment pour appeler." : (upThere ? "Ici on dort." : "Là-bas on dort.") + when);
    }
}
