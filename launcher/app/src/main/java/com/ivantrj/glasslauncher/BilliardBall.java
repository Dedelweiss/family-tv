package com.ivantrj.glasslauncher;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;

/** One ball, painted dot by dot as it rolls; nothing is computed again while it lies still. */
final class BilliardBall {

    private static final int SIDE = 44, SIGN = 48;
    private static final int[] COLORS = {0, 0xFFFFC02E, 0xFF2467D6, 0xFFE0301E, 0xFF6B45C8, 0xFFFF7A1A, 0xFF12805A, 0xFF7E2417, 0xFF12181A};
    private static final float IVORY_R = 255, IVORY_G = 246, IVORY_B = 226, DISC = .56f;

    final Bitmap picture = Bitmap.createBitmap(SIDE, SIDE, Bitmap.Config.ARGB_8888);
    private final int[] dots = new int[SIDE * SIDE];
    private final int[] sign = new int[SIGN * SIGN]; // the number, dark on nothing
    private final int color;
    private final boolean cue, stripe;
    private float[] m = {0, 0, 1, 1, 0, 0, 0, 1, 0};  // from the ball to the screen; the number starts towards us
    private boolean stale = true;

    BilliardBall(int number, Typeface face) {
        cue = number == 0;
        stripe = number > 8;
        color = cue ? 0xFFD8402A : COLORS[stripe ? number - 8 : number];
        if (cue) return;
        Bitmap b = Bitmap.createBitmap(SIGN, SIGN, Bitmap.Config.ARGB_8888);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTypeface(face);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(number > 9 ? 34 : 42);
        p.setColor(0xFF12181A);
        new Canvas(b).drawText(String.valueOf(number), SIGN / 2f, SIGN / 2f + (number > 9 ? 12 : 15), p);
        b.getPixels(sign, 0, SIGN, 0, 0, SIGN, SIGN);
    }

    /** It rolled by that much, in radians. */
    void roll(double dx, double dy) {
        double turn = Math.hypot(dx, dy);
        if (turn < 1e-4) return;
        // around the axis lying on the cloth, across the way it goes (z towards us)
        float ax = (float) (-dy / turn), ay = (float) (dx / turn), s = (float) Math.sin(turn), c = (float) Math.cos(turn), k = 1 - c;
        float[] r = {c + ax * ax * k, ax * ay * k, ay * s, ax * ay * k, c + ay * ay * k, -ax * s, -ay * s, ax * s, c}, out = new float[9];
        for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++) out[i * 3 + j] = r[i * 3] * m[j] + r[i * 3 + 1] * m[3 + j] + r[i * 3 + 2] * m[6 + j];
        m = out;
        stale = true;
    }

    Bitmap paint() {
        if (!stale) return picture;
        stale = false;
        float half = SIDE / 2f;
        for (int j = 0; j < SIDE; j++) {
            for (int i = 0; i < SIDE; i++) {
                float x = (i + .5f - half) / (half - 1), y = (j + .5f - half) / (half - 1), d = x * x + y * y;
                float edge = (1 - (float) Math.sqrt(d)) * (half - 1) + .5f; // softens the rim
                dots[j * SIDE + i] = edge <= 0 ? 0 : dot(x, y, (float) Math.sqrt(Math.max(0, 1 - d)), Math.min(1, edge));
            }
        }
        picture.setPixels(dots, 0, SIDE, 0, 0, SIDE, SIDE);
        return picture;
    }

    private int dot(float x, float y, float z, float opacity) {
        float bx = m[0] * x + m[3] * y + m[6] * z, by = m[1] * x + m[4] * y + m[7] * z, bz = m[2] * x + m[5] * y + m[8] * z; // on the ball itself
        int face = skin(bx, by, bz);
        float light = Math.max(0, -.42f * x - .58f * y + .7f * z), shine = light > .955f ? (light - .955f) / .045f : 0;
        float k = .42f + .66f * light;
        int r = (int) Math.min(255, Color.red(face) * k + 235 * shine), g = (int) Math.min(255, Color.green(face) * k + 235 * shine), b = (int) Math.min(255, Color.blue(face) * k + 235 * shine);
        return (int) (255 * opacity) << 24 | r << 16 | g << 8 | b;
    }

    /** The number is on both ends of the x axis; a stripe runs around z. */
    private int skin(float x, float y, float z) {
        int ivory = Color.rgb((int) IVORY_R, (int) IVORY_G, (int) IVORY_B);
        if (cue) { // six small marks show how it spins
            return Math.max(Math.abs(x), Math.max(Math.abs(y), Math.abs(z))) > .975f ? color : ivory;
        }
        if (y * y + z * z < DISC * DISC) {
            int u = (int) (((x > 0 ? y : -y) / DISC * .5f + .5f) * SIGN), v = (int) ((z / DISC * .5f + .5f) * SIGN);
            int ink = sign[Math.min(SIGN - 1, v) * SIGN + Math.min(SIGN - 1, u)];
            return Look.mix(ivory, 0xFF12181A, (ink >>> 24) / 255f);
        }
        return stripe && Math.abs(z) > .62f ? ivory : color;
    }
}
