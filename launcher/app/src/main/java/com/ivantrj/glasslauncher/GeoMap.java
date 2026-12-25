package com.ivantrj.glasslauncher;

import android.content.Context;
import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * The map of assets/geo (made by tools/geo), drawn once into a picture for each view: coasts and borders
 * stay sharp however near one comes. Places are in Web Mercator, from 0 to 1 across the world.
 * Made and drawn off the main thread.
 */
final class GeoMap {

    /** What is seen: the place at the centre of the screen, and how much of the world crosses its width. */
    static final class View {
        final double x, y, wide;

        View(double x, double y, double wide) {
            this.x = x;
            this.y = y;
            this.wide = wide;
        }

        /** On the 1920 x 1080 screen. The world goes round: the copy nearest to the centre. */
        float sx(double lon) {
            double d = east(lon) - x;
            return (float) (960 + (d - Math.rint(d)) / wide * Look.W);
        }

        float sy(double lat) { return (float) (540 + (south(lat) - y) / wide * Look.W); }
    }

    private static final class Name {
        final String text;
        final double x, y;
        final int rank;

        private Name(String text, double x, double y, int rank) {
            this.text = text;
            this.x = x;
            this.y = y;
            this.rank = rank;
        }
    }

    private static final double DETAIL = .32; // nearer than this, the fine coasts

    private final List<float[]> farLand, nearLand, farBorders, nearBorders, departments; // x, y, x, y…
    private final List<Name> countries = new ArrayList<>(), cities = new ArrayList<>();
    private final Bitmap ground;
    private final Look look;

    GeoMap(Context context) throws IOException, JSONException {
        AssetManager assets = context.getAssets();
        look = new Look(context); // its own: this one works on another thread
        JSONObject o = new JSONObject(new String(bytes(assets, "geo/map.json"), StandardCharsets.UTF_8));
        double unit = o.getDouble("unit");
        farLand = lines(o.getJSONObject("far").getJSONArray("land"), unit);
        farBorders = lines(o.getJSONObject("far").getJSONArray("borders"), unit);
        nearLand = lines(o.getJSONObject("near").getJSONArray("land"), unit);
        nearBorders = lines(o.getJSONObject("near").getJSONArray("borders"), unit);
        departments = lines(o.getJSONArray("departments"), unit);
        names(o.getJSONArray("countries"), unit, countries);
        names(o.getJSONArray("cities"), unit, cities);
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inPreferredConfig = Bitmap.Config.RGB_565; // half the memory
        byte[] image = bytes(assets, "geo/ground.webp");
        ground = BitmapFactory.decodeByteArray(image, 0, image.length, options);
    }

    private static byte[] bytes(AssetManager assets, String name) throws IOException {
        try (InputStream in = assets.open(name)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] b = new byte[32_768];
            for (int n; (n = in.read(b)) > 0; ) out.write(b, 0, n);
            return out.toByteArray();
        }
    }

    /** The first point, then steps. */
    private static List<float[]> lines(JSONArray all, double unit) throws JSONException {
        List<float[]> out = new ArrayList<>(all.length());
        for (int i = 0; i < all.length(); i++) {
            JSONArray a = all.getJSONArray(i);
            float[] p = new float[a.length()];
            long x = 0, y = 0;
            for (int k = 0; k + 1 < p.length; k += 2) {
                p[k] = (float) ((x += a.getInt(k)) / unit);
                p[k + 1] = (float) ((y += a.getInt(k + 1)) / unit);
            }
            out.add(p);
        }
        return out;
    }

    private static void names(JSONArray all, double unit, List<Name> out) throws JSONException {
        for (int i = 0; i < all.length(); i++) {
            JSONArray a = all.getJSONArray(i);
            out.add(new Name(a.getString(0), a.getInt(1) / unit, a.getInt(2) / unit, a.getInt(3)));
        }
    }

    static double east(double lon) { return (lon + 180) / 360; }

    static double south(double lat) {
        double r = Math.toRadians(Math.max(-85, Math.min(85, lat)));
        return (1 - Math.log(Math.tan(r) + 1 / Math.cos(r)) / Math.PI) / 2;
    }

    // ---------------------------------------------------------------- what to look at

    /** Shows all these places inside the free part of the screen, never nearer than {@code least} of the world. */
    static View around(List<double[]> places, RectF free, double least) {
        double first = east(places.get(0)[1]), west = 0, east = 0, north = 1, south = 0;
        for (double[] p : places) {
            double d = east(p[1]) - first, y = south(p[0]);
            d -= Math.rint(d); // the short way round
            west = Math.min(west, d);
            east = Math.max(east, d);
            north = Math.min(north, y);
            south = Math.max(south, y);
        }
        double wide = Math.max(least, Math.max((east - west) * Look.W / free.width(), (south - north) * Look.W / free.height()));
        double tall = wide * Look.H / Look.W;
        double x = first + (west + east) / 2 - (free.centerX() - 960) / Look.W * wide, y = (north + south) / 2 - (free.centerY() - 540) / Look.W * wide;
        return new View(x, Math.max(tall / 2, Math.min(1 - tall / 2, y)), Math.min(1, wide));
    }

    // ---------------------------------------------------------------- drawing

    Bitmap draw(View v) {
        Bitmap bmp = Bitmap.createBitmap(Look.W, Look.H, Bitmap.Config.RGB_565);
        Canvas c = new Canvas(bmp);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
        paint.setShader(new LinearGradient(0, 0, 0, Look.H, 0xFF236E70, 0xFF124C55, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, Look.W, Look.H, paint);
        paint.setShader(null);
        boolean near = v.wide < DETAIL;
        Path land = new Path();
        for (int turn = -1; turn <= 1; turn++) for (float[] p : near ? nearLand : farLand) add(land, p, v, turn, true);
        land.setFillType(Path.FillType.EVEN_ODD);
        for (int i = 0; i < 2; i++) { // the shallow water, then the side of the land
            c.save();
            if (i == 0) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeJoin(Paint.Join.ROUND);
                paint.setStrokeWidth(22);
                paint.setColor(0x2E9BE0CF);
            } else {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(0xFF0C343B);
                c.translate(4, 9);
            }
            c.drawPath(land, paint);
            c.restore();
        }
        BitmapShader colours = new BitmapShader(ground, Shader.TileMode.REPEAT, Shader.TileMode.CLAMP);
        float k = (float) (Look.W / v.wide / ground.getWidth());
        Matrix m = new Matrix();
        m.setScale(k, k);
        m.postTranslate((float) (960 - v.x / v.wide * Look.W), (float) (540 - v.y / v.wide * Look.W));
        colours.setLocalMatrix(m);
        paint.setColor(0xFF000000);
        paint.setShader(colours);
        c.drawPath(land, paint);
        paint.setShader(null);
        if (v.wide < .06) stroke(c, paint, departments, v, 0x50143A2C, 1.6f);
        stroke(c, paint, near ? nearBorders : farBorders, v, 0xB0143A2C, near ? 3.4f : 2.2f);
        names(c, v);
        return bmp;
    }

    /** Left out when it is not on the screen; points less than a pixel from the last one too. */
    private static void add(Path path, float[] p, View v, int turn, boolean closed) {
        double k = Look.W / v.wide, dx = 960 + (turn - v.x) * k, dy = 540 - v.y * k;
        float left = 1e9f, right = -1e9f, top = 1e9f, bottom = -1e9f;
        for (int i = 0; i + 1 < p.length; i += 2) {
            left = Math.min(left, p[i]);
            right = Math.max(right, p[i]);
            top = Math.min(top, p[i + 1]);
            bottom = Math.max(bottom, p[i + 1]);
        }
        if (left * k + dx > Look.W + 30 || right * k + dx < -30 || top * k + dy > Look.H + 30 || bottom * k + dy < -30) return;
        float lx = 0, ly = 0;
        for (int i = 0; i + 1 < p.length; i += 2) {
            float x = (float) (p[i] * k + dx), y = (float) (p[i + 1] * k + dy);
            if (i == 0) path.moveTo(x, y);
            else if (Math.abs(x - lx) + Math.abs(y - ly) < .9f && i + 2 < p.length) continue;
            else path.lineTo(x, y);
            lx = x;
            ly = y;
        }
        if (closed) path.close();
    }

    private static void stroke(Canvas c, Paint paint, List<float[]> lines, View v, int color, float width) {
        Path path = new Path();
        for (int turn = -1; turn <= 1; turn++) for (float[] p : lines) add(path, p, v, turn, false);
        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(color);
        paint.setStrokeWidth(width);
        c.drawPath(path, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    /** The most important first; one that would touch another is left out. */
    private void names(Canvas c, View v) {
        List<RectF> used = new ArrayList<>();
        double zoom = -Math.log(v.wide) / Math.log(2); // 0: the whole world
        for (Name n : countries) if (n.rank <= 2 + zoom * 1.5) name(c, v, n, zoom > 1.5 ? 36 : 28, 0xC8FFF4E0, false, used);
        for (Name n : cities) if (n.rank <= zoom * 1.55 - 2.6) name(c, v, n, 25, 0xFF0A211B, true, used);
    }

    private void name(Canvas c, View v, Name n, float size, int color, boolean dot, List<RectF> used) {
        double d = n.x - v.x;
        float x = (float) (960 + (d - Math.rint(d)) / v.wide * Look.W), y = (float) (540 + (n.y - v.y) / v.wide * Look.W);
        if (x < 40 || x > Look.W - 40 || y < 40 || y > Look.H - 30) return;
        float w = dot ? look.sayWidth(n.text, size) : look.titleWidth(n.text, size);
        RectF box = dot ? new RectF(x - 8, y - size * .7f, x + 16 + w, y + size * .5f) : new RectF(x - w / 2, y - size, x + w / 2, y + 8);
        for (RectF u : used) if (RectF.intersects(u, box)) return;
        used.add(box);
        if (!dot) {
            look.title(c, n.text, x + 1.5f, y + 2, size, 0x900A211B, Paint.Align.CENTER);
            look.title(c, n.text, x, y, size, color, Paint.Align.CENTER);
            return;
        }
        look.dot(c, x, y, 5.5f, 0xFF0A211B);
        look.dot(c, x, y, 3, 0xFFFFF4E0);
        look.say(c, n.text, x + 12, y + size * .34f, size, color, Paint.Align.LEFT);
    }
}
