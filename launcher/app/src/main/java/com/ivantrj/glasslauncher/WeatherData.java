package com.ivantrj.glasslauncher;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

/**
 * The weather model and its one Open-Meteo request (no key): now, the rain chance for the
 * next six hours, and five days with sunrise and sunset, for every city at once.
 */
final class WeatherData {

    static final int RAIN_THRESHOLD = 50; // % chance that counts as "rain expected"

    static final class Day {
        long time; // start of the day, epoch seconds
        int code, rainChance;
        double min, max;
        long sunrise, sunset;
    }

    static final class City {
        final String name, lat, lon;
        final double latitude, longitude;
        double temp = Double.NaN;
        int code = -1;
        boolean day = true;
        ZoneId zone;
        long rainAt; // first hour with a likely shower in the next six, epoch seconds; 0 = none
        final List<Day> days = new ArrayList<>();

        private Sun.Day sun;

        City(String name, String lat, String lon, ZoneId zone) {
            this.name = name;
            this.lat = lat;
            this.lon = lon;
            this.zone = zone;
            latitude = Double.parseDouble(lat);
            longitude = Double.parseDouble(lon);
        }

        boolean loaded() { return !Double.isNaN(temp); }

        /** Sunrise and sunset of the local day, computed here: no network needed. */
        Sun.Day sun(long ms) {
            ZoneId local = zone == null ? ZoneId.systemDefault() : zone;
            if (sun == null || sun.start != Sun.midnight(ms, local)) sun = Sun.day(ms, latitude, longitude, local);
            return sun;
        }

        /** How covered the sky is, 0 to 1. */
        float cloud() {
            if (!loaded() || code <= 1) return 0;
            return code == 2 ? .4f : code == 3 ? .8f : 1;
        }
    }

    private WeatherData() {}

    /** "name|latitude|longitude|time zone" rows from res/values/config.xml. */
    static List<City> parse(String[] items) {
        List<City> cities = new ArrayList<>();
        for (String item : items) {
            String[] f = item.split("\\|");
            if (f.length < 3) continue;
            ZoneId zone = f.length > 3 ? ZoneId.of(f[3].trim()) : null;
            cities.add(new City(f[0].trim(), f[1].trim(), f[2].trim(), zone));
        }
        return cities;
    }

    static String url(List<City> cities) {
        StringBuilder lat = new StringBuilder(), lon = new StringBuilder();
        for (City c : cities) {
            if (lat.length() > 0) { lat.append(','); lon.append(','); }
            lat.append(c.lat);
            lon.append(c.lon);
        }
        return "https://api.open-meteo.com/v1/forecast?latitude=" + lat + "&longitude=" + lon
                + "&current=temperature_2m,weather_code,is_day"
                + "&hourly=precipitation_probability&forecast_hours=7"
                + "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max,sunrise,sunset"
                + "&forecast_days=5&timezone=auto&timeformat=unixtime";
    }

    /** Several coordinates answer with an array, a single one with an object. Null when offline. */
    static JSONArray fetch(String url) {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setConnectTimeout(8000);
            conn.setReadTimeout(8000);
            if (conn.getResponseCode() != 200) return null;
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            try (InputStream in = conn.getInputStream()) {
                byte[] buf = new byte[8192];
                for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
            }
            String body = out.toString("UTF-8").trim();
            return body.startsWith("[") ? new JSONArray(body) : new JSONArray().put(new JSONObject(body));
        } catch (Exception e) {
            return null;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    static void apply(List<City> cities, JSONArray data) {
        for (int i = 0; i < cities.size() && i < data.length(); i++) {
            JSONObject o = data.optJSONObject(i);
            if (o == null || o.optJSONObject("current") == null) continue;
            City c = cities.get(i);
            applyCurrent(c, o);
            applyHourly(c, o.optJSONObject("hourly"));
            applyDaily(c, o.optJSONObject("daily"));
        }
    }

    private static void applyCurrent(City c, JSONObject o) {
        JSONObject cur = o.optJSONObject("current");
        c.temp = cur.optDouble("temperature_2m", Double.NaN);
        c.code = cur.optInt("weather_code", -1);
        c.day = cur.optInt("is_day", 1) == 1;
        try {
            c.zone = ZoneId.of(o.optString("timezone", ""));
        } catch (Exception ignored) {
            // keeps the zone written in config.xml
        }
    }

    private static void applyHourly(City c, JSONObject h) {
        c.rainAt = 0;
        if (h == null) return;
        JSONArray time = h.optJSONArray("time"), chance = h.optJSONArray("precipitation_probability");
        if (time == null || chance == null) return;
        long now = Instant.now().getEpochSecond();
        for (int i = 0; i < time.length() && i < chance.length(); i++) {
            long t = time.optLong(i);
            if (t + 3600 > now && chance.optInt(i) >= RAIN_THRESHOLD) {
                c.rainAt = Math.max(t, now);
                return;
            }
        }
    }

    private static void applyDaily(City c, JSONObject d) {
        c.days.clear();
        if (d == null) return;
        JSONArray time = d.optJSONArray("time");
        for (int i = 0; time != null && i < time.length(); i++) {
            Day day = new Day();
            day.time = time.optLong(i);
            day.code = at(d, "weather_code", i).intValue();
            day.max = at(d, "temperature_2m_max", i).doubleValue();
            day.min = at(d, "temperature_2m_min", i).doubleValue();
            day.rainChance = at(d, "precipitation_probability_max", i).intValue();
            day.sunrise = at(d, "sunrise", i).longValue();
            day.sunset = at(d, "sunset", i).longValue();
            c.days.add(day);
        }
    }

    private static Number at(JSONObject d, String key, int i) {
        JSONArray a = d.optJSONArray(key);
        return a == null ? 0 : a.optDouble(i, 0);
    }

    /** Rain, drizzle, snow or a storm right now: the umbrella would only repeat it. */
    static boolean isWet(int code) { return code >= 51; }

    static boolean isSnow(int code) { return code >= 71 && code <= 77 || code == 85 || code == 86; }
}
