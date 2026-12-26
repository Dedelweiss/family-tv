package com.ivantrj.glasslauncher;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;

/** Snow lying on what looks up: every ledge of a shape gets a soft heap, thin at both ends and hanging a little. */
final class SnowCap {

    private static final int SNOW = 0xFFF6FAFC, UNDER = 0xFFAFC8D2;
    private static final int STEP = 2, STEEP = 3, SHORT = 9; // pixels of the reading grid

    /** One ledge: where it starts, and its height column after column. */
    static final class Ledge {
        final int x;
        final List<Integer> ys = new ArrayList<>();

        Ledge(int x) { this.x = x; }

        int last() { return ys.get(ys.size() - 1); }
    }

    private SnowCap() {}

    /** Heaps about {@code thick} pixels high on the figures drawn by {@code shape}. */
    static void on(Canvas c, Path shape, int w, int h, float thick) { for (float[][] l : shelves(shape, w, h)) heap(c, l[0], l[1], thick); }

    /** Every ledge of a shape, as its points from left to right: the xs, then the ys. */
    static List<float[][]> shelves(Path shape, int w, int h) {
        List<float[][]> found = new ArrayList<>();
        int gw = w / STEP, gh = h / STEP;
        Bitmap small = Bitmap.createBitmap(gw, gh, Bitmap.Config.ALPHA_8);
        Canvas s = new Canvas(small);
        s.scale(1f / STEP, 1f / STEP);
        s.drawPath(shape, new Paint(Paint.ANTI_ALIAS_FLAG));
        int row = small.getRowBytes();
        ByteBuffer bytes = ByteBuffer.allocate(row * gh);
        small.copyPixelsToBuffer(bytes);
        small.recycle();
        byte[] ink = bytes.array();
        for (Ledge l : ledges((x, y) -> (ink[y * row + x] & 0xFF) > 127, gw, gh)) {
            float[] xs = new float[l.ys.size()], ys = new float[l.ys.size()];
            for (int i = 0; i < xs.length; i++) {
                xs[i] = (l.x + i + .5f) * STEP;
                ys[i] = l.ys.get(i) * STEP;
            }
            found.add(new float[][] {xs, ys});
        }
        return found;
    }

    /** On the straight top of a block. */
    static void on(Canvas c, float x, float y, float w, float thick) {
        int n = Math.round(w / 6) + 1;
        float[] xs = new float[n], ys = new float[n];
        for (int i = 0; i < n; i++) {
            xs[i] = x + w * i / (n - 1);
            ys[i] = y;
        }
        heap(c, xs, ys, thick);
    }

    interface Mask { boolean at(int x, int y); }

    /** Follows the upper edges from left to right; a slope too steep for snow ends the ledge. */
    static List<Ledge> ledges(Mask mask, int w, int h) {
        List<Ledge> open = new ArrayList<>(), done = new ArrayList<>();
        for (int x = 0; x < w; x++) {
            List<Ledge> still = new ArrayList<>();
            for (int y = 1; y < h; y++) {
                if (!mask.at(x, y) || mask.at(x, y - 1)) continue;
                Ledge mine = null;
                for (Ledge l : open) if (Math.abs(l.last() - y) <= STEEP && !still.contains(l)) mine = l;
                if (mine == null) mine = new Ledge(x);
                mine.ys.add(y);
                still.add(mine);
            }
            for (Ledge l : open) if (!still.contains(l)) done.add(l);
            open = still;
        }
        done.addAll(open);
        done.removeIf(l -> l.ys.size() < SHORT);
        return done;
    }

    private static void heap(Canvas c, float[] xs, float[] ys, float thick) {
        int n = xs.length;
        float wide = xs[n - 1] - xs[0], most = Math.min(thick, wide * .3f);
        float[] up = new float[n], down = new float[n];
        for (int i = 0; i < n; i++) {
            float x = xs[i], end = Math.min(x - xs[0], xs[n - 1] - x) / (most * 1.6f);
            float soft = end >= 1 ? 1 : (float) Math.sqrt(1 - (1 - end) * (1 - end));
            int a = Math.max(0, i - 4), b = Math.min(n - 1, i + 4);
            float slope = Math.abs(ys[b] - ys[a]) / Math.max(1, xs[b] - xs[a]);
            float holds = soft / (1 + slope * slope * 1.6f);
            up[i] = most * holds * (.8f + .13f * (float) Math.sin(x / 31) + .07f * (float) Math.sin(x / 12 + 1));
            float drip = .5f + .5f * (float) Math.sin(x / 15 + 2 * Math.sin(x / 47));
            down[i] = most * holds * (.16f + .5f * drip * drip);
        }
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(UNDER);
        c.drawPath(outline(xs, ys, up, down, most * .13f), paint);
        paint.setColor(SNOW);
        c.drawPath(outline(xs, ys, up, down, 0), paint);
    }

    private static Path outline(float[] xs, float[] ys, float[] up, float[] down, float lower) {
        Path p = new Path();
        int n = xs.length;
        p.moveTo(xs[0], ys[0]);
        for (int i = 0; i < n; i++) p.lineTo(xs[i], ys[i] - up[i]);
        for (int i = n - 1; i >= 0; i--) p.lineTo(xs[i], ys[i] + down[i] + lower);
        p.close();
        return p;
    }
}
