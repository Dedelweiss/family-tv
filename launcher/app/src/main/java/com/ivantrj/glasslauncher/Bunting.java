package com.ivantrj.glasslauncher;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

import java.util.Locale;

/** A string of small flags hung across the clock, with a name on them, one letter each. */
final class Bunting {

    private static final int LEAST = 9, AROUND = 2;
    private static final int[] FACES = {0xFFEF4A26, 0xFFFFC765, 0xFF3AA893, 0xFF7A5FE0, 0xFF2E86D1};

    private final Look look;
    private final Paint string = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();

    Bunting(Look look) {
        this.look = look;
        string.setStyle(Paint.Style.STROKE);
        string.setStrokeWidth(4);
        string.setColor(0xFFFFF4E0);
    }

    /** From one corner to the other, {@code sag} lower in the middle; plain flags on both sides of the name. */
    void draw(Canvas c, String name, float left, float right, float top, float sag, float opacity) {
        String letters = name.toUpperCase(Locale.FRENCH);
        int n = Math.max(LEAST, letters.length() + AROUND);
        if ((n - letters.length()) % 2 != 0) n++; // the name stays in the middle
        float step = (right - left) / n, w = step * .88f, h = w * 1.2f;
        int first = (n - letters.length()) / 2;
        path.rewind();
        path.moveTo(left, top);
        path.quadTo((left + right) / 2, top + 2 * sag, right, top);
        string.setAlpha(Math.round(255 * opacity));
        c.drawPath(path, string);
        for (int i = 0; i < n; i++) {
            float t = (i + .5f) / n, x = left + (right - left) * t, y = top + 4 * sag * t * (1 - t);
            char letter = i >= first && i < first + letters.length() ? letters.charAt(i - first) : ' ';
            int face = FACES[i % FACES.length];
            c.save();
            c.translate(x, y);
            c.rotate((float) Math.toDegrees(Math.atan(4 * sag * (1 - 2 * t) / (right - left))));
            flag(c, 5, 6, w, h, Look.alpha(Look.INK, .4f * opacity));
            flag(c, 0, 0, w, h, Look.alpha(face, opacity));
            look.rect(c, -w / 2, 0, w, h * .07f, Look.alpha(0xFFFFFFFF, .35f * opacity));
            if (letter != ' ') look.title(c, String.valueOf(letter), 0, h * .66f, w * .84f, Look.alpha(Look.readableOn(face), opacity), Paint.Align.CENTER);
            c.restore();
        }
    }

    /** Cut like a swallow's tail, so that a letter has room. */
    private void flag(Canvas c, float dx, float dy, float w, float h, int color) {
        path.rewind();
        path.moveTo(dx - w / 2, dy);
        path.lineTo(dx + w / 2, dy);
        path.lineTo(dx + w / 2, dy + h);
        path.lineTo(dx, dy + h * .78f);
        path.lineTo(dx - w / 2, dy + h);
        path.close();
        look.shape(c, path, color);
    }
}
