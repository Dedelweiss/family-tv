package com.ivantrj.glasslauncher;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

import static com.ivantrj.glasslauncher.FocusState.COLUMNS;

/** The solid blocks at the front: the dock, the other apps, the five days of a city. The chosen one stands up and lights. */
final class FrontBlocks {

    private static final int SLAB = 0xFF12392F, INK = 0xFF0A211B, CREAM = 0xFFFFE9C4, DIM = 0xFFA9C0B0;
    private static final float LEFT = 96, FLOOR = 1026, SIDE = .045f, HORIZON = 400;
    private static final int ROW_HEIGHT = 210;

    private final HomeScene scene;
    private final Look look;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    final Motion.Value scroll;

    FrontBlocks(HomeScene scene, Look look) {
        this.scene = scene;
        this.look = look;
        scroll = scene.motion.value(0, false);
    }

    void draw(Canvas c) {
        float apps = scene.view[HomeScene.APPS].v, days = scene.view[HomeScene.FORECAST].v;
        float sunk = Math.max(days, Math.max(scene.view[HomeScene.REST].v, scene.pushing.v));
        if (sunk < .99f) dock(c, sunk * 330 - apps * 440);
        // At home the tops of the next blocks show at the very bottom: there is more below
        if (sunk < .99f || apps > .01f) grid(c, (1 - apps) * 364 + sunk * 120);
        if (days > .01f && scene.only != null) days(c, (1 - days) * 330);
    }

    private void dock(Canvas c, float dy) {
        List<AppInfo> apps = scene.state.dockApps;
        c.save();
        c.clipRect(0, 0, 1920, FLOOR + Math.min(0, dy));
        int chosen = scene.state.zone == FocusState.DOCK ? scene.state.dockIdx : -1;
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < apps.size(); i++) {
                if (i == chosen != (pass == 1)) continue;
                float on = scene.raised(HomeScene.app(true, i));
                app(c, apps.get(i), LEFT + i * 350.4f, 786 + dy + 112 - 88 * on, 326.4f, 300, on, 52, 24, scene.moving && i == chosen);
            }
        }
        c.restore();
    }

    private void grid(Canvas c, float dy) {
        List<AppInfo> apps = scene.state.gridApps;
        for (int row = 0; row * COLUMNS < apps.size(); row++) {
            float top = 634 + row * ROW_HEIGHT - scroll.v * ROW_HEIGHT + dy;
            if (top < 600 - ROW_HEIGHT || top > 1080 || row < scroll.v - .4f) continue;
            c.save();
            c.clipRect(0, 0, 1920, top + 176);
            for (int i = row * COLUMNS; i < Math.min(apps.size(), (row + 1) * COLUMNS); i++) {
                float on = scene.raised(HomeScene.app(false, i));
                app(c, apps.get(i), LEFT + (i % COLUMNS) * 292, top + 62 - 52 * on, 268, 200, on, 38, 18, false);
            }
            c.restore();
        }
    }

    /** Two rows are visible; the chosen one is never the hidden one. */
    void scrollToFocus() {
        int row = scene.state.zone == FocusState.GRID ? scene.state.gridIdx / COLUMNS : 0;
        scroll.go(Math.max(0, row - 1), 420, Motion.TRAVEL);
    }

    private void app(Canvas c, AppInfo app, float x, float top, float w, float h, float on, float size, float pad, boolean arrows) {
        float lit = Math.min(1, on);
        block(c, x, top, w, h, app.color, Look.mix(SLAB, app.color, lit));
        int words = Look.mix(CREAM, Look.readableOn(app.color), lit);
        float room = w - pad * 2, big = size * (1 + (w > 300 ? .12f : .08f) * on);
        String name = arrows ? "‹ " + app.name + " ›" : app.name;
        if (scene.feast != null && h > 200) FeastTrim.block(c, scene.feast, x, top, w);
        if (top > 1040) return; // only its top shows: no half-cut words
        float y = top + size * 1.36f + 26 * on;
        if (arrows) look.say(c, "OK pour poser ici", x + pad, top + 168, 28, words, Paint.Align.LEFT);
        int cut = look.titleWidth(name, big) > room * 1.25f ? middle(name) : -1;
        if (cut < 0) {
            look.titleFit(c, name, x + pad, y, big, room, words, Paint.Align.LEFT);
        } else { // a long name takes two lines rather than becoming tiny
            look.titleFit(c, name.substring(0, cut), x + pad, y - size * .3f, big * .72f, room, words, Paint.Align.LEFT);
            look.titleFit(c, name.substring(cut + 1), x + pad, y + size * .48f, big * .72f, room, words, Paint.Align.LEFT);
        }
    }

    /** The space nearest to the middle of a name, or -1. */
    private static int middle(String name) {
        int best = -1;
        for (int i = name.indexOf(' '); i >= 0; i = name.indexOf(' ', i + 1)) {
            if (best < 0 || Math.abs(i - name.length() / 2) < Math.abs(best - name.length() / 2)) best = i;
        }
        return best;
    }

    /** A block seen from the middle of the room: lit top, inner side, front. */
    private void block(Canvas c, float x, float top, float w, float h, int color, int face) {
        float dx0 = (960 - x) * SIDE, dx1 = (960 - x - w) * SIDE, up = (HORIZON - top) * SIDE;
        if (up < 0) quad(c, Look.mix(color, Color.WHITE, .12f), x, top, x + dx0, top + up, x + w + dx1, top + up, x + w, top);
        int side = Look.mix(color, Color.BLACK, .48f);
        if (x + w / 2 < 960) quad(c, side, x + w, top, x + w + dx1, top + up, x + w + dx1, top + h, x + w, top + h);
        else quad(c, side, x, top, x + dx0, top + up, x + dx0, top + h, x, top + h);
        paint.setColor(face);
        c.drawRect(x, top, x + w, top + h, paint);
    }

    private void quad(Canvas c, int color, float... p) {
        path.rewind();
        path.moveTo(p[0], p[1]);
        for (int i = 2; i < p.length; i += 2) path.lineTo(p[i], p[i + 1]);
        path.close();
        paint.setColor(color);
        c.drawPath(path, paint);
    }

    // ---------------------------------------------------------------- the five days

    private void days(Canvas c, float dy) {
        WeatherData.City city = scene.only;
        double low = 99, high = -99;
        for (WeatherData.Day d : city.days) {
            low = Math.min(low, d.max);
            high = Math.max(high, d.max);
        }
        c.save();
        c.clipRect(0, 0, 1920, FLOOR);
        for (int i = 0; i < 5; i++) {
            WeatherData.Day d = i < city.days.size() ? city.days.get(i) : null;
            float t = d == null || high - low < .5 ? .5f : (float) ((d.max - low) / (high - low));
            float x = LEFT + i * 350.4f, top = 860 - t * 46 + dy;
            block(c, x, top, 326.4f, 300, Look.mix(0xFF3F7A4C, 0xFFFFC765, t), INK);
            day(c, city, d, i, x + 24, top);
        }
        c.restore();
    }

    private void day(Canvas c, WeatherData.City city, WeatherData.Day d, int i, float x, float top) {
        ZoneId zone = Places.zone(city);
        String name = i == 0 ? "aujourd'hui" : Instant.ofEpochMilli(System.currentTimeMillis()).atZone(zone).plusDays(i)
                .format(DateTimeFormatter.ofPattern("EEEE", Locale.FRANCE));
        look.say(c, Character.toUpperCase(name.charAt(0)) + name.substring(1), x, top + 42, 30, CREAM, Paint.Align.LEFT);
        if (d == null) {
            look.say(c, "pas de réseau", x, top + 100, 28, DIM, Paint.Align.LEFT);
            return;
        }
        String max = Math.round(d.max) + "°";
        look.title(c, max, x, top + 102, 62, CREAM, Paint.Align.LEFT);
        look.say(c, Math.round(d.min) + "°", x + 130, top + 102, 34, DIM, Paint.Align.LEFT);
        String sky = d.rainChance >= WeatherData.RAIN_THRESHOLD ? (WeatherData.isSnow(d.code) ? "neige " : "pluie ") + d.rainChance + " %"
                : d.code <= 1 ? "soleil" : d.code == 2 ? "éclaircies" : d.code == 45 || d.code == 48 ? "brouillard" : "nuages";
        look.say(c, sky, x, top + 141, 28, DIM, Paint.Align.LEFT);
    }
}
