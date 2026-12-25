package com.ivantrj.glasslauncher;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

/**
 * The word somebody wrote with a finger on the phone: felt pen strokes on a sheet of
 * 1000 by 400, perhaps over a picture, who wrote it and when. One note at a time, kept on the
 * TV: the picture lives and goes with it, and never joins the photos.
 */
final class FamilyNote {

    static final int WIDTH = 1000, HEIGHT = 400;
    static final int[] PENS = {0xFF14322A, 0xFFD93A1B, 0xFF1D62B5, 0xFF1F8A5B};
    static final int MAX_BYTES = 700_000;
    private static final int MAX_STROKES = 400, MAX_POINTS = 12_000, MAX_NAME = 14, MAX_PICTURE = 400_000;

    static final class Stroke {
        int pen;
        float[] points; // x, y, x, y…
    }

    byte[] picture; // a JPEG that fits the sheet, or null
    String author = "";
    long at;
    int points;
    boolean far; // just came from the relay
    int others;  // came with it
    final List<Stroke> strokes = new ArrayList<>();

    /** Null when this is not a note: what the phone sends is never trusted. */
    static FamilyNote read(byte[] json) {
        try {
            JSONObject o = new JSONObject(new String(json, StandardCharsets.UTF_8));
            FamilyNote note = new FamilyNote();
            String name = o.optString("by", "").replaceAll("[\\p{Cntrl}]", "").trim();
            note.author = name.length() > MAX_NAME ? name.substring(0, MAX_NAME) : name;
            note.at = o.optLong("at", 0);
            if (o.has("img")) note.picture = picture(o.getString("img"));
            JSONArray lines = o.getJSONArray("lines");
            if (lines.length() == 0 && note.picture == null || lines.length() > MAX_STROKES) return null;
            for (int i = 0; i < lines.length(); i++) note.strokes.add(stroke(lines.getJSONObject(i)));
            for (Stroke s : note.strokes) note.points += s.points.length / 2;
            return note.points > MAX_POINTS ? null : note;
        } catch (Exception e) {
            return null;
        }
    }

    private static byte[] picture(String base64) {
        byte[] b = Base64.getDecoder().decode(base64);
        if (b.length < 4 || b.length > MAX_PICTURE || (b[0] & 0xFF) != 0xFF || (b[1] & 0xFF) != 0xD8) throw new IllegalArgumentException("picture");
        return b;
    }

    private static Stroke stroke(JSONObject o) throws Exception {
        JSONArray p = o.getJSONArray("p");
        if (p.length() < 2 || p.length() % 2 != 0 || p.length() > MAX_POINTS * 2) throw new IllegalArgumentException("points");
        Stroke s = new Stroke();
        s.pen = Math.max(0, Math.min(PENS.length - 1, o.optInt("c", 0)));
        s.points = new float[p.length()];
        for (int i = 0; i < p.length(); i++) {
            double v = p.getDouble(i);
            if (Double.isNaN(v)) throw new IllegalArgumentException("point");
            s.points[i] = (float) Math.max(0, Math.min(i % 2 == 0 ? WIDTH : HEIGHT, v));
        }
        return s;
    }

    private byte[] write() throws Exception {
        JSONArray lines = new JSONArray();
        for (Stroke s : strokes) {
            JSONArray p = new JSONArray();
            for (float v : s.points) p.put(Math.round(v));
            lines.put(new JSONObject().put("c", s.pen).put("p", p));
        }
        JSONObject o = new JSONObject().put("by", author).put("at", at).put("lines", lines);
        if (picture != null) o.put("img", Base64.getEncoder().encodeToString(picture));
        return o.toString().getBytes(StandardCharsets.UTF_8);
    }

    // ---------------------------------------------------------------- the file on the TV

    private static File file(File dir) { return new File(dir, "note.json"); }

    static FamilyNote load(File dir) { return readFrom(file(dir)); }

    static FamilyNote readFrom(File f) {
        if (!f.isFile() || f.length() > MAX_BYTES * 2) return null;
        byte[] b = new byte[(int) f.length()];
        try (FileInputStream in = new FileInputStream(f)) {
            int n = 0;
            for (int r; n < b.length && (r = in.read(b, n, b.length - n)) > 0; ) n += r;
            return read(b);
        } catch (Exception e) {
            return null;
        }
    }

    /** To a temporary file, then renamed: a crash never leaves half a note. */
    boolean save(File dir) { return writeTo(file(dir)); }

    boolean writeTo(File f) {
        File tmp = new File(f.getPath() + ".tmp");
        try (FileOutputStream out = new FileOutputStream(tmp)) {
            out.write(write());
        } catch (Exception e) {
            return false;
        }
        return tmp.renameTo(f);
    }

    static void delete(File dir) {
        //noinspection ResultOfMethodCallIgnored
        file(dir).delete();
    }
}
