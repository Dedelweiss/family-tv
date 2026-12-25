package com.ivantrj.glasslauncher;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.Handler;
import android.os.Looper;

import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Sky and ground. The light of every city is painted at its own place, east on the left:
 * very small pictures, mixed away from the main thread and stretched to the whole screen,
 * so a moving sun stays cheap. While the next light is being mixed the last one is shown.
 */
final class StageLight {

    /** What the painting depends on. */
    static final class Scene {
        final float[][][] row = new float[Places.ROW][][]; // the colours of each city of the row
        float[][] far;                                     // of the far city, or null
        float farShare, horizon, sunX;
        boolean inkLeft, inkRight, inkRow, inkFar;         // which words are dark
        float top;                                         // how much the top line shows
        float veil;                                        // how much the words of the cities show
    }

    private static final int GW = 64, GH = 40, W = 1920, H = 1080;
    private static final float[] ROW_X = {250, 700, 1150, 1600};

    /** One light, mixed: the sky, the ground, and the clear ground under the words. */
    private static final class Sheet {
        final int[] skyPixels = new int[GW * GH], groundPixels = new int[GW * GH], veilPixels = new int[GW * GH];
        final Bitmap sky = Bitmap.createBitmap(GW, GH, Bitmap.Config.ARGB_8888);
        final Bitmap ground = Bitmap.createBitmap(GW, GH, Bitmap.Config.ARGB_8888);
        final Bitmap veil = Bitmap.createBitmap(GW, GH, Bitmap.Config.ARGB_8888);
    }

    private final ExecutorService mixer = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable onMixed;
    private Sheet shown = new Sheet(), next = new Sheet();
    private Scene waiting;
    private boolean mixing, ready;
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG), lines = new Paint(Paint.ANTI_ALIAS_FLAG), grain = new Paint();
    private final RectF place = new RectF();
    private final float[] joints = new float[4 * 72];

    StageLight(Runnable onMixed) {
        this.onMixed = onMixed;
        lines.setColor(0x24063024);
        lines.setStrokeWidth(2);
        int n = 256;
        int[] noise = new int[n * n];
        Random dice = new Random(7);
        for (int i = 0; i < noise.length; i++) noise[i] = (dice.nextBoolean() ? 0xFFFFFF : 0) | dice.nextInt(13) << 24;
        grain.setShader(new BitmapShader(Bitmap.createBitmap(noise, n, n, Bitmap.Config.ARGB_8888), Shader.TileMode.REPEAT, Shader.TileMode.REPEAT));
    }

    private static float farWeight(Scene s, float x, float y) {
        if (s.far == null || s.farShare == 0) return 0;
        return (1 - Daylight.smooth(470, 900, x + (y - 300) * .35f)) * (1 - Daylight.smooth(s.horizon + 195, s.horizon + 300, y)) * s.farShare;
    }

    void release() { mixer.shutdownNow(); }

    /** Asks for the light of this scene. Only the latest request waits. */
    void mix(Scene s) {
        if (mixing) {
            waiting = s;
            return;
        }
        if (mixer.isShutdown()) return;
        mixing = true;
        Sheet sheet = next;
        mixer.execute(() -> {
            mixSky(s, sheet);
            mixGround(s, sheet);
            main.post(this::swap);
        });
    }

    private void swap() {
        Sheet old = shown;
        shown = next;
        next = old;
        mixing = false;
        ready = true;
        Scene s = waiting;
        waiting = null;
        if (s != null) mix(s);
        onMixed.run();
    }

    private static void mixSky(Scene s, Sheet sheet) {
        float[][] tone = new float[4][];
        for (int i = 0; i < GW; i++) {
            float x = (i + .5f) * W / GW;
            int n = 0;
            while (n < 2 && x > ROW_X[n + 1]) n++;
            float t = Daylight.clamp((x - ROW_X[n]) / (ROW_X[n + 1] - ROW_X[n]));
            for (int k = 0; k < 4; k++) tone[k] = Daylight.mix(s.row[n][k], s.row[n + 1][k], t);
            // Only behind the words, fading out where the sides meet
            float side = x < W / 2f ? 1 - Daylight.smooth(560, 900, x) : Daylight.smooth(960, 1200, x);
            boolean ink = x < W / 2f ? s.inkLeft : s.inkRight;
            float near = (float) Math.exp(-Math.pow((x - s.sunX) / 620, 2)); // the horizon is brighter on the sun's side
            for (int j = 0; j < GH; j++) {
                float v = (j + .5f) / GH, y = v * s.horizon;
                float[] c = Daylight.mix(tone[0], tone[1], (float) Math.pow(v, 2.5 - near * 1.1));
                float share = farWeight(s, x, y);
                if (share > 0) c = Daylight.mix(c, Daylight.mix(s.far[0], s.far[1], (float) Math.pow(v, 2.4)), share);
                float words = (1 - Daylight.smooth(70, 230, y)) * side * s.top;
                if (words > 0) c = Daylight.mix(c, Daylight.under(c, ink), words);
                sheet.skyPixels[j * GW + i] = Daylight.argb(c, 1);
            }
        }
        sheet.sky.setPixels(sheet.skyPixels, 0, GW, 0, 0, GW, GH);
    }

    private static void mixGround(Scene s, Sheet sheet) {
        float[][] tone = new float[4][];
        for (int i = 0; i < GW; i++) {
            float x = (i + .5f) * W / GW;
            int n = 0;
            while (n < 2 && x > ROW_X[n + 1]) n++;
            float t = Daylight.clamp((x - ROW_X[n]) / (ROW_X[n + 1] - ROW_X[n]));
            for (int k = 2; k < 4; k++) tone[k] = Daylight.mix(s.row[n][k], s.row[n + 1][k], t);
            for (int j = 0; j < GH; j++) {
                float v = (j + .5f) / GH, y = s.horizon + v * (H - s.horizon), share = farWeight(s, x, y);
                float[] c = Daylight.mix(tone[2], tone[3], (float) Math.pow(v, .8));
                if (share > 0) c = Daylight.mix(c, Daylight.mix(s.far[2], s.far[3], (float) Math.sqrt(v)), share);
                sheet.groundPixels[j * GW + i] = Daylight.argb(c, 1);
                sheet.veilPixels[j * GW + i] = veilAt(s, c, x, y - s.horizon);
            }
        }
        sheet.ground.setPixels(sheet.groundPixels, 0, GW, 0, 0, GW, GH);
        sheet.veil.setPixels(sheet.veilPixels, 0, GW, 0, 0, GW, GH);
    }

    /** Clear ground under the words of the cities, so that no shadow ever makes them hard to read. */
    private static int veilAt(Scene s, float[] c, float x, float below) {
        float row = Daylight.smooth(205, 262, below) * (1 - Daylight.smooth(392, 450, below));
        float far = s.far == null ? 0 : (1 - Daylight.smooth(430, 640, x)) * Daylight.smooth(80, 108, below) * (1 - Daylight.smooth(200, 232, below)) * s.farShare;
        float a = Math.max(row, far) * s.veil;
        return a == 0 ? 0 : Daylight.argb(Daylight.under(c, far > row ? s.inkFar : s.inkRow), a * .82f);
    }

    void drawGround(Canvas c, float horizon) {
        if (!ready) return;
        place.set(0, 0, W, horizon);
        c.drawBitmap(shown.sky, null, place, paint);
        place.set(0, horizon, W, H);
        c.drawBitmap(shown.ground, null, place, paint);
        int n = 0;
        for (int i = -26; i <= 26; i++) n = joint(n, 960 + i * 14, horizon, 960 + i * 344, H);
        for (float r = 3.4f; r > .27f && n < joints.length; r -= .17f) n = joint(n, 0, horizon + GiantClock.GROUND / r, W, horizon + GiantClock.GROUND / r);
        c.drawLines(joints, 0, n, lines);
    }

    private int joint(int n, float x0, float y0, float x1, float y1) {
        joints[n] = x0;
        joints[n + 1] = y0;
        joints[n + 2] = x1;
        joints[n + 3] = y1;
        return n + 4;
    }

    void drawVeil(Canvas c, float horizon) {
        place.set(0, horizon, W, H);
        c.drawBitmap(shown.veil, null, place, paint);
    }

    /** A print grain, which also hides the steps of the gradients. */
    void drawGrain(Canvas c) { c.drawRect(0, 0, W, H, grain); }
}
