package com.ivantrj.glasslauncher;

import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The family's cities as they stand on the stage: one far away on the left with its own
 * clock, the others in a row from east to west. The first one in config.xml is home.
 */
final class Places {

    static final int ROW = 4, MOST = 5; // lights mixed for the row, cities it can hold
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm");

    final WeatherData.City home, far;       // far is null when every city shares the TV's time
    final List<WeatherData.City> row = new ArrayList<>();

    Places(List<WeatherData.City> cities) {
        WeatherData.City distant = null;
        for (WeatherData.City c : cities) if (distant == null && abroad(c)) distant = c;
        far = distant;
        for (WeatherData.City c : cities) if (c != far) row.add(c);
        home = row.isEmpty() ? null : row.get(0);
        while (row.size() > MOST) row.remove(row.size() - 1);
        row.sort((a, b) -> Double.compare(b.longitude, a.longitude));
    }

    static boolean abroad(WeatherData.City c) {
        Instant now = Instant.now();
        return !zone(c).getRules().getOffset(now).equals(ZoneId.systemDefault().getRules().getOffset(now));
    }

    static ZoneId zone(WeatherData.City c) { return c == null || c.zone == null ? ZoneId.systemDefault() : c.zone; }

    /** The cities that give their light to the ground: a night from the other side of the world would only soil it. */
    List<WeatherData.City> lights() {
        List<WeatherData.City> near = new ArrayList<>(row);
        near.removeIf(Places::abroad);
        return near.isEmpty() ? row : near;
    }

    /** 0 is the far city, then the row. Null when there is nothing there. */
    WeatherData.City at(int i) { return i == 0 ? far : i > 0 && i <= row.size() ? row.get(i - 1) : null; }

    /** Under a city of the row: its own time when it is not ours. */
    static String under(WeatherData.City c, long ms) { return abroad(c) ? clock(ms, zone(c)) + " là-bas" : line(c, ms); }

    static String clock(long ms, ZoneId zone) { return ZonedDateTime.ofInstant(Instant.ofEpochMilli(ms), zone).format(CLOCK); }

    static float hour(long ms, ZoneId zone) {
        ZonedDateTime t = ZonedDateTime.ofInstant(Instant.ofEpochMilli(ms), zone);
        return t.getHour() + t.getMinute() / 60f;
    }

    /** One plain sentence about the rain or the light over a city. */
    static String line(WeatherData.City c, long ms) {
        ZoneId zone = zone(c);
        if (c.loaded() && WeatherData.isWet(c.code)) return WeatherData.isSnow(c.code) ? "il neige" : "il pleut";
        if (c.loaded() && ms < c.rainAt * 1000 + 3_600_000) {
            long at = c.rainAt * 1000;
            return at - ms < 15 * 60_000 ? "pluie bientôt" : "pluie vers " + (int) hour(at, zone) + " h";
        }
        Sun.Day day = c.sun(ms);
        if (ms < day.rise) return "le jour se lève à " + clock(day.rise, zone);
        if (ms < day.set) return (c.loaded() && c.cloud() <= .4f ? "soleil" : "jour") + " jusqu'à " + clock(day.set, zone);
        return "nuit depuis " + clock(day.set, zone);
    }

    /** "Jeudi 24 décembre", and the next feast when it is close. */
    static String date(long ms, ZoneId zone) {
        ZonedDateTime t = ZonedDateTime.ofInstant(Instant.ofEpochMilli(ms), zone);
        String day = t.format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.FRANCE));
        return Character.toUpperCase(day.charAt(0)) + day.substring(1) + feast(t);
    }

    private static String feast(ZonedDateTime t) {
        boolean christmas = t.getMonthValue() < 12 || t.getDayOfMonth() <= 25;
        int target = christmas ? t.withMonth(12).withDayOfMonth(25).getDayOfYear() : t.toLocalDate().lengthOfYear() + 1;
        int days = target - t.getDayOfYear();
        if (t.getDayOfYear() == 1) return ", bonne année";
        if (days > 40) return "";
        return (christmas && days == 0 ? ", joyeux Noël" : (christmas ? ", Noël " : ", Nouvel An ") + (days == 1 ? "demain" : "dans " + days + " jours"));
    }
}
