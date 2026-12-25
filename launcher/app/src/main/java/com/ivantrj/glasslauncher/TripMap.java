package com.ivantrj.glasslauncher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.graphics.RectF;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Asia as a model on a table (assets/trip/asia.webp, made by tools/map), with the real night
 * moving over it, the way already done in coral and the way to come in dashes.
 */
final class TripMap {

    /** How tools/map/render.py looked at the ground: these numbers must stay the same. */
    private static final double SQUEEZE = .9135, TILT = Math.toRadians(34), LON = 100.5, LAT = 21.5, WIDE = 71.1, RAISED = .34;
    private static final int COLS = 64, ROWS = 36, DONE = 0xFFEF4A26;

    private final Look look;
    private final Trip trip;
    private final Bitmap ground;
    private final Bitmap night = Bitmap.createBitmap(COLS, ROWS, Bitmap.Config.ARGB_8888);
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final DashPathEffect dashes = new DashPathEffect(new float[] {20, 15}, 0);
    private final Path path = new Path(), part = new Path();
    private final RectF box = new RectF();
    private float x = 960, y = 540, zoom = 1; // the point of the map at the centre of the screen
    private float grown;                      // how much of the way has been drawn

    TripMap(Context context, Look look, Trip trip) {
        this.look = look;
        this.trip = trip;
        Bitmap b = null;
        try (InputStream in = context.getAssets().open("trip/asia.webp")) {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inPreferredConfig = Bitmap.Config.RGB_565; // half the memory; the relief hides the steps
            b = BitmapFactory.decodeStream(in, null, o);
        } catch (IOException ignored) { // the sea alone
        }
        ground = b;
    }

    // ---------------------------------------------------------------- where things are

    private static float east(double lon) { return (float) (((lon - LON) * SQUEEZE / WIDE + .5) * 1920); }

    private static float south(double lat) { return (float) (540 - ((lat - LAT) * Math.cos(TILT) + RAISED * Math.sin(TILT)) / WIDE * 1920); }

    private float sx(double lon) { return (east(lon) - x) * zoom + 960; }

    private float sy(double lat) { return (south(lat) - y) * zoom + 540; }

    /** Glides to that place, or to the whole map for null. True while it moves or draws. */
    boolean move(double[] place, float dt) {
        float to = place == null ? 1 : 1.75f, half = 960 / to, tall = 540 / to;
        // the place stands to the right of the words and above the steps
        float tx = place == null ? 960 : Math.max(half, Math.min(1920 - half, east(place[1]) - 200 / to));
        float ty = place == null ? 540 : Math.max(tall, Math.min(1080 - tall, south(place[0]) + 60 / to));
        float was = x + y + zoom * 500 + grown;
        zoom = GameScreen.ease(zoom, to, dt, 380);
        x = GameScreen.ease(x, tx, dt, 380);
        y = GameScreen.ease(y, ty, dt, 380);
        x = Math.max(960 / zoom, Math.min(1920 - 960 / zoom, x)); // never past the edge on the way
        y = Math.max(540 / zoom, Math.min(1080 - 540 / zoom, y));
        grown = Math.min(1, grown + dt / 1900);
        return was != x + y + zoom * 500 + grown;
    }

    /** Where the sun is gone. Once a minute is enough. */
    void light(long ms) {
        int[] pixels = new int[COLS * ROWS];
        for (int r = 0; r < ROWS; r++) {
            double lat = LAT + ((ROWS / 2.0 - r - .5) / ROWS * 1080 * WIDE / 1920) / Math.cos(TILT);
            for (int k = 0; k < COLS; k++) {
                double sun = Sun.at(ms, lat, LON + ((k + .5) / COLS - .5) * WIDE / SQUEEZE)[0];
                float dark = (float) Math.max(0, Math.min(1, (3 - sun) / 14)), warm = (float) Math.max(0, 1 - Math.abs(sun - 1) / 6);
                dark = dark * dark * (3 - 2 * dark);
                pixels[r * COLS + k] = Look.alpha(Look.mix(0xFF050F26, 0xFFE0642A, warm * (1 - dark)), Math.max(.5f * dark, .3f * warm));
            }
        }
        night.setPixels(pixels, 0, COLS, 0, 0, COLS, ROWS);
    }

    // ---------------------------------------------------------------- drawing

    /** {@code now}: the step of today, -1 before the departure. {@code here}: where the traveller is, or null. */
    void draw(Canvas c, int now, int focus, double[] here) {
        box.set((0 - x) * zoom + 960, (0 - y) * zoom + 540, (1920 - x) * zoom + 960, (1080 - y) * zoom + 540);
        paint.setColor(Color.BLACK);
        if (ground == null) c.drawColor(0xFF0F434A);
        else c.drawBitmap(ground, null, box, paint);
        c.drawBitmap(night, null, box, paint);
        way(c, now);
        for (int i = 0; i < trip.stops.size(); i++) pin(c, trip.stops.get(i), i <= now, i == focus);
        if (here == null) return;
        float size = 84 + 34 * zoom;
        look.footing(c, sx(here[1]), sy(here[0]) + 6, size);
        look.piece(c, "suitcase0", sx(here[1]), sy(here[0]) + 6, size);
    }

    /** One smooth line through the steps and what is passed on the way: done up to today, in dashes after. */
    private void way(Canvas c, int now) {
        List<float[]> points = new ArrayList<>();
        int reached = 0;
        for (int i = 0; i < trip.stops.size(); i++) {
            Trip.Stop s = trip.stops.get(i);
            for (double[] v : s.via) points.add(new float[] {sx(v[1]), sy(v[0])});
            points.add(new float[] {sx(s.lon), sy(s.lat)});
            if (i <= now) reached = points.size() - 1;
        }
        path.rewind();
        path.moveTo(points.get(0)[0], points.get(0)[1]);
        float done = 0;
        for (int i = 1; i < points.size(); i++) {
            float[] a = points.get(Math.max(0, i - 2)), b = points.get(i - 1), d = points.get(i), e = points.get(Math.min(points.size() - 1, i + 1));
            path.cubicTo(b[0] + (d[0] - a[0]) / 6, b[1] + (d[1] - a[1]) / 6, d[0] - (e[0] - b[0]) / 6, d[1] - (e[1] - b[1]) / 6, d[0], d[1]);
            if (i == reached) done = new PathMeasure(path, false).getLength();
        }
        PathMeasure line = new PathMeasure(path, false);
        float shown = grown * line.getLength();
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        stroke(c, line, done, shown, 5, Look.alpha(Look.INK, .5f), 7, null);
        stroke(c, line, done, shown, 0, Look.CREAM, 6, dashes);
        stroke(c, line, 0, Math.min(done, shown), 5, 0xFF8E2A14, 10, null); // its lower side
        stroke(c, line, 0, Math.min(done, shown), 0, DONE, 10, null);
        paint.setPathEffect(null);
        paint.setStyle(Paint.Style.FILL);
    }

    private void stroke(Canvas c, PathMeasure line, float from, float to, float lower, int color, float width, DashPathEffect effect) {
        if (to <= from) return;
        part.rewind();
        line.getSegment(from, to, part, true);
        part.offset(0, lower);
        paint.setColor(color);
        paint.setStrokeWidth(width);
        paint.setPathEffect(effect);
        c.drawPath(part, paint);
    }

    /** A small drum standing on the ground. */
    private void pin(Canvas c, Trip.Stop s, boolean done, boolean focus) {
        float px = sx(s.lon), py = sy(s.lat), r = focus ? 21 : 14, h = focus ? 15 : 9;
        int color = focus ? Look.PLAYERS[1] : done ? DONE : Look.CREAM;
        paint.setColor(Look.alpha(Look.INK, .45f));
        c.drawOval(px - r * .9f, py - r * .3f, px + r * 1.5f, py + r * .9f, paint);
        paint.setColor(Look.mix(color, Color.BLACK, .45f));
        c.drawOval(px - r, py - r * .62f, px + r, py + r * .62f, paint);
        c.drawRect(px - r, py - h, px + r, py, paint);
        paint.setColor(color);
        c.drawOval(px - r, py - h - r * .62f, px + r, py - h + r * .62f, paint);
    }
}
