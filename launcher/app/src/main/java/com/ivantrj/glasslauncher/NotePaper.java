package com.ivantrj.glasslauncher;

import android.graphics.Canvas;
import android.graphics.Paint;

/**
 * The family's sign: a sheet on two posts behind the far clock. When a note arrives, the former
 * sheet flies off, a blank one lands on the posts, and the pen writes in front of everybody.
 */
final class NotePaper {

    static final float X = 96, Y = 114, W = 440, H = 164;
    private static final float TILT = -1.6f, LARGE = .45f; // a picture comes forward when it is chosen

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private NoteSheet sheet, former; // the former one only while it leaves

    void set(FamilyNote n) {
        former = null;
        sheet = n == null ? null : new NoteSheet(n);
    }

    /** The same, but the sheet there is now will be seen leaving. */
    void replace(FamilyNote n) {
        NoteSheet before = sheet;
        set(n);
        former = before;
    }

    /**
     * {@code chosen} goes from 0 to 1 with the focus. {@code written} is how much of the note is on the
     * sheet; from -1 to 0 the sheets change places first.
     */
    void draw(Canvas c, Look look, float chosen, float written, float light) {
        c.save();
        c.rotate(TILT * (1 - chosen), X + W / 2, Y + H);
        float grow = pictured() ? LARGE : .05f;
        c.scale(1 + grow * chosen, 1 + grow * chosen, X, pictured() ? Y : Y + H);
        fill.setColor(0xFF0B2620);
        if (!pictured() || chosen < .02f) { // a chosen picture is held in front of the clock, off its posts
            c.drawRect(X + 70, Y + (written < 0 ? 40 : H - 4), X + 82, Y + H + 170, fill);
            c.drawRect(X + W - 82, Y + (written < 0 ? 40 : H - 4), X + W - 70, Y + H + 170, fill);
        }
        if (written >= 0) {
            paper(c, look, sheet, chosen, written, light);
        } else {
            float leaving = Math.min(1, (written + 1) * 1.7f), landing = Math.max(0, (written + 1) * 2.4f - 1.4f);
            if (landing > 0) {
                c.save();
                c.translate(0, -340 * (1 - landing) * (1 - landing));
                c.rotate(5 * (1 - landing), X + W / 2, Y);
                paper(c, look, sheet, chosen, 0, light);
                c.restore();
            }
            if (leaving < 1) {
                c.save();
                c.translate(620 * leaving * leaving, -430 * leaving * leaving + 26 * (float) Math.sin(Math.PI * Math.min(1, leaving * 2.5)));
                c.rotate(34 * leaving * leaving, X + W / 2, Y + H / 2);
                paper(c, look, former, chosen, 1, light);
                c.restore();
            }
        }
        c.restore();
    }

    private void paper(Canvas c, Look look, NoteSheet s, float chosen, float written, float light) {
        fill.setColor(0xFF9C8A68);
        c.drawRect(X + 7, Y + 7, X + W + 7, Y + H + 7, fill);
        if (chosen > .01f) look.frame(c, X, Y, W, H, 8 * chosen, 0xFFEF4A26);
        fill.setColor(Look.mix(0xFFD8C7A0, 0xFFFFF3D9, light));
        c.drawRect(X, Y, X + W, Y + H, fill);
        c.save();
        c.clipRect(X, Y, X + W, Y + H);
        if (s != null) {
            s.draw(c, X, Y, written);
        } else {
            look.title(c, "Un mot pour", X + 24, Y + 62, 42, Look.INK, Paint.Align.LEFT);
            look.title(c, "la famille ?", X + 24, Y + 107, 42, Look.INK, Paint.Align.LEFT);
            look.say(c, chosen > .5f ? "OK, puis le téléphone" : "Il s'écrit du téléphone", X + 24, Y + 147, 28, 0xFF3A5A4C, Paint.Align.LEFT);
        }
        c.restore();
    }

    boolean pictured() { return sheet != null && sheet.picture != null; }

    /** Takes the place of the date while the sheet is chosen. */
    String signature() { return sheet == null ? "" : sheet.signature(); }

    /** A note that came from far away, until somebody chooses the sheet. */
    boolean fresh() { return sheet != null && sheet.note.far; }

    void seen() { if (sheet != null) sheet.note.far = false; }

    String news() {
        FamilyNote n = sheet.note;
        String more = n.others == 0 ? "" : n.others == 1 ? ", un autre est dans Derniers mots" : ", " + n.others + " autres sont dans Derniers mots";
        return (n.author.isEmpty() ? "Un mot vient d'arriver de loin" : "Un mot de " + n.author + " vient d'arriver") + more;
    }

    boolean empty() { return sheet == null; }
}
