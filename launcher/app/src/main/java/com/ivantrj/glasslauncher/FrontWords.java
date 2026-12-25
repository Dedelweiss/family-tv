package com.ivantrj.glasslauncher;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

import java.time.ZoneId;
import java.util.Arrays;

/** Everything written on the stage: the top line, the music and the cities. */
final class FrontWords {

    private static final int INK = 0xFF0A211B, CREAM = 0xFFFFE9C4, DIM = 0xFFA9C0B0;
    static final String[] TOP = {"Wi-Fi", "Ambiance", "Paramètres"};
    private static final float MUSIC_X = 640;

    private final HomeScene scene;
    private final Look look;
    private final NowPlaying music;
    private final NotePaper paper;
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final RectF box = new RectF();
    private final HourRibbon ribbon;
    private long minute = -1;
    private final String[] lines = new String[8];
    private final WeatherData.City[] about = new WeatherData.City[7 + 1];
    private ZoneId dateZone;
    private String said = "", credit = "";
    String wifi = "Wi-Fi";

    FrontWords(HomeScene scene, Look look, NowPlaying music, NotePaper paper) {
        this.scene = scene;
        this.look = look;
        this.music = music;
        this.paper = paper;
        ribbon = new HourRibbon(scene, look);
    }

    void draw(Canvas c) {
        float up = scene.view[HomeScene.APPS].v;
        if (up < .98f) {
            c.save();
            c.translate(0, -up * 260);
            top(c);
            music(c);
            c.restore();
        }
        if (scene.names() > .02f) names(c);
        if (scene.view[HomeScene.FORECAST].v > .01f && scene.only != null) place(c);
        ribbon.draw(c);
    }

    /** Who took the photo behind everything, when it came from the internet. */
    void credit(String text) {
        if (text.equals(credit)) return;
        credit = text;
        scene.motion.wake();
    }

    /** In place of the date, until told otherwise with an empty text. */
    void say(String text) {
        said = text;
        scene.motion.wake();
    }

    /** The sentences only change with the minute, the weather or the city: never written again for a mere movement. */
    void refresh() { minute = -1; }

    private String date(ZoneId zone) {
        renew();
        if (lines[7] == null || !zone.equals(dateZone)) {
            lines[7] = Places.date(scene.clockTime(), dateZone = zone);
            if (!scene.birthday.isEmpty()) lines[7] = wishes(lines[7].split(",")[0]);
        }
        return lines[7];
    }

    /** The day too when there is room before the music. */
    private String wishes(String day) {
        String whole = day + ", bon anniversaire " + scene.birthday, brief = "Bon anniversaire, " + scene.birthday;
        return look.sayWidth(whole, 34) < MUSIC_X - 110 ? whole : look.cut(brief, 34, MUSIC_X - 110);
    }

    private String line(int i, WeatherData.City city) {
        renew();
        if (lines[i] == null || about[i] != city) lines[i] = i > 0 && i < 6 ? Places.under(about[i] = city, scene.clockTime()) : Places.line(about[i] = city, scene.clockTime());
        return lines[i];
    }

    private void renew() {
        long now = scene.clockTime() / 60_000;
        if (now == minute) return;
        minute = now;
        Arrays.fill(lines, null);
    }

    private static int tint(boolean ink, float on) { return Look.mix(ink ? INK : CREAM, INK, Math.min(1, Math.max(0, on))); }

    /** The cream plate that rises behind chosen words. */
    private void plate(Canvas c, float x, float y, float w, float h, float on) {
        if (on > .01f) look.rect(c, x, y + h * (1 - on), w, h * on, CREAM);
    }

    // ---------------------------------------------------------------- top line

    private void top(Canvas c) {
        StageLight.Scene light = scene.light();
        ZoneId zone = scene.only == null ? ZoneId.systemDefault() : Places.zone(scene.only);
        boolean signed = scene.raised("note") > .5f && !paper.empty();
        if (signed) paper.seen();
        look.say(c, signed ? paper.signature() : !said.isEmpty() ? said : paper.fresh() ? paper.news() : date(zone), 96, 88, 34, light.inkLeft ? INK : CREAM, Paint.Align.LEFT);
        float gone = scene.view[HomeScene.REST].v, x = 1824;
        if (!credit.isEmpty()) look.say(c, look.cut(credit, 24, 600), x, 134, 24, Look.alpha(light.inkRight ? INK : CREAM, .8f), Paint.Align.RIGHT);
        if (gone > .98f) return;
        for (int i = TOP.length - 1; i >= 0; i--) {
            String s = i == 0 ? wifi : TOP[i];
            float w = look.sayWidth(s, 32), on = scene.raised("top" + i);
            plate(c, x - w - 18, 44, w + 36, 62, on);
            look.say(c, s, x - w, 87, 32, Look.alpha(tint(light.inkRight, on), 1 - gone), Paint.Align.LEFT);
            x -= w + 46;
        }
    }

    /** Between the date and the words on the right, only while something plays. */
    private void music(Canvas c) {
        if (!music.shown()) return;
        boolean ink = scene.light().inkRight;
        float on = scene.raised("music"), x = MUSIC_X, room = 430;
        String title = look.cut(music.title(), 30, room), artist = look.cut(state(on), 28, room);
        float w = 84 + Math.max(look.sayWidth(title, 30), look.sayWidth(artist, 28));
        plate(c, x - 10, 36, w + 30, 88, on);
        if (music.cover() != null) {
            box.set(x, 46, x + 68, 114);
            c.drawBitmap(music.cover(), null, box, paint);
        } else {
            look.rect(c, x, 46, 68, 68, 0xFFEF4A26);
        }
        look.say(c, title, x + 84, 74, 30, tint(ink, on), Paint.Align.LEFT);
        look.say(c, artist, x + 84, 110, 28, tint(ink, on), Paint.Align.LEFT);
    }

    private String state(float on) {
        if (on > .5f) return music.playing() ? "OK pour mettre en pause" : "OK pour reprendre";
        return music.playing() ? music.artist() : "En pause";
    }

    // ---------------------------------------------------------------- cities

    private void names(Canvas c) {
        float opacity = scene.names(), step = Math.min(432, 1756f / Math.max(1, scene.places.row.size()));
        for (int i = 1; i <= scene.places.row.size(); i++) {
            float y = scene.horizon() + 268;
            name(c, i, 96 + (i - 1) * step, y, 52, step - 22, opacity, scene.light().inkRow);
        }
        if (scene.places.far == null) return;
        float show = opacity * scene.far(), k = 1 / (1.36f - scene.step());
        if (show > .02f) name(c, 0, 96 + scene.farNameX(), scene.horizon() + GiantClock.GROUND * k - 47, 48, 290, show, scene.light().inkFar);
    }

    private void name(Canvas c, int i, float x, float y, float size, float room, float opacity, boolean ink) {
        WeatherData.City city = scene.places.at(i);
        float on = scene.raised("city" + i), base = y + size * .86f;
        String temp = city.loaded() ? Math.round(city.temp) + "°" : "";
        float tempSize = 42, tempWide = temp.isEmpty() ? 0 : look.sayWidth(temp, tempSize) + 14;
        float fit = Math.min(size, size * (room - tempWide) / look.titleWidth(city.name, size)), wide = look.titleWidth(city.name, fit);
        plate(c, x - 14, y - 9, wide + tempWide + 28, size + 20, on);
        int words = Look.alpha(tint(ink, on), opacity);
        look.title(c, city.name, x, base, fit, words, Paint.Align.LEFT);
        look.say(c, temp, x + wide + 14, base, tempSize, words, Paint.Align.LEFT);
        look.say(c, look.cut(line(i, city), 30, room + 14), x, y + size + 45 + 5 * Math.min(1, on), 30, Look.alpha(ink ? INK : CREAM, opacity), Paint.Align.LEFT);
    }

    /** One city has taken the stage: its name, large, where its clock was. */
    private void place(Canvas c) {
        WeatherData.City city = scene.only;
        float x = 96 - (1 - scene.view[HomeScene.FORECAST].v) * 760;
        int words = scene.light().inkLeft ? INK : CREAM;
        look.titleFit(c, city.name, x, 300, 100, 600, words, Paint.Align.LEFT);
        String now = city.loaded() ? Math.round(city.temp) + "°, " : "";
        look.say(c, now + line(6, city), x, 352, 34, words, Paint.Align.LEFT);
    }
}
