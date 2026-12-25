package com.ivantrj.glasslauncher;

import android.content.Context;
import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Path;
import android.graphics.Shader;
import android.graphics.Typeface;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * How the games look: solid blocks standing on a floor, lit by the time of day. Everything
 * is drawn for a 1920 x 1080 screen; GameScreen scales the canvas to the real one.
 */
final class Look {

    static final int W = 1920, H = 1080, INK = 0xFF0A211B, CREAM = 0xFFFFE9C4;
    static final int[] PLAYERS = {0xFFEF4A26, 0xFFFFC765, 0xFF3AA893, 0xFF7A5FE0, 0xFF2E86D1, 0xFFFFF4E0};
    static final String[] PLAYER_NAMES = {"Rouge", "Jaune", "Vert", "Violet", "Bleu", "Blanc"};
    static final int SLAB = 0xFF12392F;
    private static final int HORIZON = 430;

    /** Top of the sky, horizon, far floor, middle, near floor: from morning to deep night. */
    private static final int[][] LIGHT = {
            {0xFF3A9F8C, 0xFFFFCB70, 0xFFC3B44E, 0xFF5F9A52, 0xFF1D5A42},
            {0xFF2AA59C, 0xFFD8EFD2, 0xFFD6D377, 0xFF86BD68, 0xFF22734F},
            {0xFF3AA893, 0xFFF3E3A0, 0xFFCDC866, 0xFF6FAE5E, 0xFF1F6A4C},
            {0xFF2A8479, 0xFFF79A48, 0xFFA99043, 0xFF3F7A4C, 0xFF123F33},
            {0xFF17594F, 0xFFE0743A, 0xFF6D6A3C, 0xFF214A3A, 0xFF0B2A24},
            {0xFF0D3A40, 0xFF7C5A48, 0xFF2B4B3F, 0xFF0D2C2B, 0xFF061614},
            {0xFF061F24, 0xFF17504E, 0xFF123F3C, 0xFF071F20, 0xFF030D0D}};
    static final int HOURS = LIGHT.length;

    final Typeface display, text;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Path path = new Path();
    private final AssetManager assets;
    private final Map<String, Bitmap> pieces = new HashMap<>();

    Look(Context c) {
        assets = c.getAssets();
        display = font(c, "fonts/Anybody.ttf", "'wght' 850, 'wdth' 75");
        text = font(c, "fonts/InstrumentSans.ttf", "'wght' 600, 'wdth' 92");
    }

    private static Typeface font(Context c, String file, String axes) {
        return new Typeface.Builder(c.getAssets(), file).setFontVariationSettings(axes).build();
    }

    /** Past six players, the colours come back. */
    static int player(int i) { return PLAYERS[i % PLAYERS.length]; }

    /** Drawn once into a bitmap: only the light changes, and rarely. */
    Bitmap scene(int hour) {
        int[] l = LIGHT[Math.max(0, Math.min(HOURS - 1, hour))];
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.BLACK);
        paint.setShader(new LinearGradient(0, 0, 0, HORIZON, l[0], l[1], Shader.TileMode.CLAMP));
        c.drawRect(0, 0, W, HORIZON, paint);
        paint.setShader(new LinearGradient(0, HORIZON, 0, H, new int[] {l[2], l[3], l[4]}, new float[] {0, .35f, 1}, Shader.TileMode.CLAMP));
        c.drawRect(0, HORIZON, W, H, paint);
        paint.setShader(null);
        paint.setColor(alpha(INK, .16f));
        paint.setStrokeWidth(2);
        for (int i = -24; i <= 24; i++) c.drawLine(W / 2f + i * 24, HORIZON, W / 2f + i * 330, H, paint);
        for (int z = 1; z < 14; z++) {
            float y = HORIZON + (H - HORIZON) / (z * .6f + .4f);
            c.drawLine(0, y, W, y, paint);
        }
        return bmp;
    }

    /** A bitmap stretched to a rectangle. */
    void sheet(Canvas c, Bitmap bmp, float x, float y, float w, float h) {
        paint.setColor(Color.BLACK);
        c.drawBitmap(bmp, null, new RectF(x, y, x + w, y + h), paint);
    }

    /** A block seen from slightly above and to the left: front, top and right side. */
    void block(Canvas c, float x, float y, float w, float h, float depth, int color) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(mix(color, Color.WHITE, .28f));
        quad(c, x, y, x + depth, y - depth, x + w + depth, y - depth, x + w, y);
        paint.setColor(mix(color, Color.BLACK, .5f));
        quad(c, x + w, y, x + w + depth, y - depth, x + w + depth, y + h - depth, x + w, y + h);
        paint.setColor(color);
        c.drawRect(x, y, x + w, y + h, paint);
    }

    /** The shadow a block throws on the floor, towards the viewer. */
    void shadow(Canvas c, float x, float bottom, float w, float length) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(alpha(INK, .38f));
        quad(c, x, bottom, x + w, bottom, x + w - length, bottom + length, x - length, bottom + length);
    }

    private void quad(Canvas c, float... p) {
        path.rewind();
        path.moveTo(p[0], p[1]);
        for (int i = 2; i < p.length; i += 2) path.lineTo(p[i], p[i + 1]);
        path.close();
        c.drawPath(path, paint);
    }

    void rect(Canvas c, float x, float y, float w, float h, int color) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);
        c.drawRect(x, y, x + w, y + h, paint);
    }

    /** The line is drawn outside the rectangle. */
    void frame(Canvas c, float x, float y, float w, float h, float line, int color) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(line);
        paint.setColor(color);
        c.drawRect(x - line / 2, y - line / 2, x + w + line / 2, y + h + line / 2, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    /** Lets the pictures go; those still needed come back when they are drawn. */
    void forget() { pieces.clear(); }

    /** A piece from assets/pieces, standing on {@code floor}, centred on {@code x}. */
    void piece(Canvas c, String name, float x, float floor, float size) {
        Bitmap bmp = pieces.get(name);
        if (bmp == null) {
            try (InputStream in = assets.open("pieces/" + name + ".webp")) {
                pieces.put(name, bmp = BitmapFactory.decodeStream(in));
            } catch (IOException e) {
                return;
            }
        }
        picture(c, bmp, x - size / 2, floor - size * .97f, size, 1);
    }

    /** The soft patch of shade under a piece. */
    void footing(Canvas c, float x, float floor, float size) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(alpha(INK, .35f));
        c.drawOval(x - size * .36f, floor - size * .17f, x + size * .42f, floor + size * .06f, paint);
    }

    void picture(Canvas c, Bitmap bmp, float x, float y, float size, float opacity) {
        paint.setColor(Color.BLACK);
        paint.setAlpha(Math.round(255 * opacity));
        c.save();
        c.translate(x, y);
        c.scale(size / bmp.getWidth(), size / bmp.getHeight());
        c.drawBitmap(bmp, 0, 0, paint);
        c.restore();
        paint.setAlpha(255);
    }

    void scenery(Canvas c, Bitmap scene, float opacity) {
        paint.setColor(Color.BLACK);
        paint.setAlpha(Math.round(255 * opacity));
        c.drawBitmap(scene, 0, 0, paint);
        paint.setAlpha(255);
    }

    void say(Canvas c, String s, float x, float baseline, float size, int color, Paint.Align align) {
        write(c, text, s, x, baseline, size, color, align);
    }

    void title(Canvas c, String s, float x, float baseline, float size, int color, Paint.Align align) {
        if (s.length() > 1 && s.endsWith("+") && align == Paint.Align.LEFT) { // the plus of this font is tiny
            String word = s.substring(0, s.length() - 1);
            write(c, display, word, x, baseline, size, color, align);
            write(c, text, "+", x + width(display, word, size), baseline, size * 1.05f, color, align);
            return;
        }
        write(c, display, s, x, baseline, size, color, align);
    }

    /** Smaller when the words are wider than the room they have. */
    void titleFit(Canvas c, String s, float x, float baseline, float size, float room, int color, Paint.Align align) {
        float wide = width(display, s, size);
        title(c, s, x, baseline, wide > room ? size * room / wide : size, color, align);
    }

    float sayWidth(String s, float size) { return width(text, s, size); }

    float titleWidth(String s, float size) { return width(display, s, size); }

    /** Ends with an ellipsis when the words are wider than their room. */
    String cut(String s, float size, float room) {
        if (s == null) return "";
        if (width(text, s, size) <= room) return s;
        int n = s.length();
        while (n > 1 && width(text, s.substring(0, n).trim() + "…", size) > room) n--;
        return s.substring(0, n).trim() + "…";
    }

    private float width(Typeface face, String s, float size) {
        paint.setTypeface(face);
        paint.setTextSize(size);
        return paint.measureText(s);
    }

    /** Cuts a text into lines, at spaces and after hyphens. */
    List<String> wrap(String s, float size, float room) {
        List<String> lines = new ArrayList<>();
        String line = "";
        for (String word : s.split("(?<=[ -])")) {
            if (!line.isEmpty() && width(text, (line + word).trim(), size) > room) {
                lines.add(line.trim());
                line = "";
            }
            line += word;
        }
        if (!line.trim().isEmpty()) lines.add(line.trim());
        return lines;
    }

    /** Letters with a side, like the blocks. */
    void solidTitle(Canvas c, String s, float x, float baseline, float size, int face, int side) {
        int depth = Math.round(size * .09f);
        for (int i = depth; i > 0; i--) title(c, s, x + i, baseline - i * .55f, size, side, Paint.Align.LEFT);
        title(c, s, x, baseline, size, face, Paint.Align.LEFT);
    }

    private void write(Canvas c, Typeface face, String s, float x, float baseline, float size, int color, Paint.Align align) {
        paint.setTypeface(face);
        paint.setTextSize(size);
        paint.setTextAlign(align);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);
        c.drawText(s, x, baseline, paint);
    }

    void shape(Canvas c, Path p, int color) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);
        c.drawPath(p, paint);
    }

    void dot(Canvas c, float x, float y, float radius, int color) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);
        c.drawCircle(x, y, radius, paint);
    }

    static int alpha(int color, float a) {
        return color & 0xFFFFFF | Math.round(255 * Math.max(0, Math.min(1, a))) << 24;
    }

    static int mix(int a, int b, float t) {
        return Color.rgb(Math.round(Color.red(a) + (Color.red(b) - Color.red(a)) * t),
                Math.round(Color.green(a) + (Color.green(b) - Color.green(a)) * t),
                Math.round(Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t));
    }

    /** Cream on dark blocks, ink on light ones. */
    static int readableOn(int color) {
        return Color.luminance(color) > .3f ? INK : CREAM;
    }
}
