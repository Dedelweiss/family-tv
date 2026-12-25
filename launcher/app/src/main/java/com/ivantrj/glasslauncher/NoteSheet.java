package com.ivantrj.glasslauncher;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** One note ready to be drawn on a sheet of {@link NotePaper#W} by {@link NotePaper#H}. */
final class NoteSheet {

    private static final int PEN = 17;
    private static final float PAPER = .4f, W = NotePaper.W, H = NotePaper.H;

    final FamilyNote note;
    final Bitmap picture;
    private final List<Path> paths = new ArrayList<>();
    private final Path part = new Path();
    private final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG), fill = new Paint(Paint.ANTI_ALIAS_FLAG), ink = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);

    NoteSheet(FamilyNote note) {
        this.note = note;
        pen.setStyle(Paint.Style.STROKE);
        pen.setStrokeCap(Paint.Cap.ROUND);
        pen.setStrokeJoin(Paint.Join.ROUND);
        pen.setStrokeWidth(PEN);
        picture = note.picture == null ? null : open(note.picture);
        for (FamilyNote.Stroke s : note.strokes) paths.add(path(s.points, s.points.length / 2, new Path()));
    }

    /** Decoded for the size it has on the sheet; null when it is no picture after all. */
    private static Bitmap open(byte[] jpeg) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(jpeg, 0, jpeg.length, o);
        if (o.outWidth < 1 || o.outHeight < 1 || o.outWidth > FamilyNote.WIDTH || o.outHeight > FamilyNote.HEIGHT) return null;
        Bitmap b = BitmapFactory.decodeByteArray(jpeg, 0, jpeg.length);
        if (b != null) b.setHasMipMap(true); // the sheet is less than half as large: without it the picture crackles
        return b;
    }

    /** Through the middle of the points: a finger is never as jerky as its samples. */
    private static Path path(float[] p, int count, Path out) {
        out.rewind();
        out.moveTo(p[0], p[1]);
        if (count == 1) out.lineTo(p[0] + .1f, p[1]);
        for (int i = 1; i < count - 1; i++) {
            float x = p[i * 2], y = p[i * 2 + 1];
            out.quadTo(x, y, (x + p[i * 2 + 2]) / 2, (y + p[i * 2 + 3]) / 2);
        }
        if (count > 1) out.lineTo(p[count * 2 - 2], p[count * 2 - 1]);
        return out;
    }

    /** With the top left corner of the sheet at x, y; {@code written} is how much of the note is there. */
    void draw(Canvas c, float x, float y, float written) {
        c.save();
        c.translate(x + (W - FamilyNote.WIDTH * PAPER) / 2, y + (H - FamilyNote.HEIGHT * PAPER) / 2);
        c.scale(PAPER, PAPER);
        if (picture != null) {
            ink.setAlpha(Math.round(255 * Math.min(1, written * 3)));
            c.save();
            c.scale(W / PAPER / FamilyNote.WIDTH, W / PAPER / FamilyNote.WIDTH, FamilyNote.WIDTH / 2f, FamilyNote.HEIGHT / 2f); // to the very edge of the sheet
            c.drawBitmap(picture, (FamilyNote.WIDTH - picture.getWidth()) / 2f, (FamilyNote.HEIGHT - picture.getHeight()) / 2f, ink);
            c.restore();
        }
        strokes(c, Math.round(written * note.points));
        if (picture != null) print(c);
        c.restore();
    }

    /** The white margin of a printed photo. */
    private void print(Canvas c) {
        float x = -(W / PAPER - FamilyNote.WIDTH) / 2, y = -(H / PAPER - FamilyNote.HEIGHT) / 2, w = W / PAPER, h = H / PAPER, edge = 20;
        fill.setColor(0xFFFFF8EA);
        c.drawRect(x, y, x + w, y + edge, fill);
        c.drawRect(x, y + h - edge, x + w, y + h, fill);
        c.drawRect(x, y, x + edge, y + h, fill);
        c.drawRect(x + w - edge, y, x + w, y + h, fill);
    }

    private void strokes(Canvas c, int points) {
        for (int i = 0; i < paths.size() && points > 0; i++) {
            FamilyNote.Stroke s = note.strokes.get(i);
            int n = s.points.length / 2;
            Path p = points >= n ? paths.get(i) : path(s.points, points, part);
            if (picture != null) { // a pale rim, to be read over any photo
                pen.setColor(0xFFFFF3D9);
                pen.setStrokeWidth(PEN + 14);
                c.drawPath(p, pen);
                pen.setStrokeWidth(PEN);
            }
            pen.setColor(FamilyNote.PENS[s.pen]);
            c.drawPath(p, pen);
            points -= n;
        }
    }

    /** "Mot de Mamie, aujourd'hui". */
    String signature() {
        LocalDate day = Instant.ofEpochMilli(note.at).atZone(ZoneId.systemDefault()).toLocalDate(), today = LocalDate.now();
        String when = day.equals(today) ? "aujourd'hui" : day.equals(today.minusDays(1)) ? "hier"
                : "le " + day.format(DateTimeFormatter.ofPattern("d MMMM", Locale.FRANCE));
        return note.author.isEmpty() ? "Écrit " + when : "Mot de " + note.author + ", " + when;
    }
}
