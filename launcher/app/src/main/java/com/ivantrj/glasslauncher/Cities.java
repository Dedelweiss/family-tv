package com.ivantrj.glasslauncher;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** The cities of the home screen, as "name|latitude|longitude|time zone": those of places.txt, else of config.xml, until somebody changes them. */
final class Cities {

    static final int MOST = Places.MOST + 1;
    private static final String KEY = "cities";
    /** One press away in the menu, after the cities of the household. */
    private static final String[] IDEAS = {"Londres|51.509|-0.126|Europe/London", "New York|40.714|-74.006|America/New_York", "Montréal|45.509|-73.588|America/Toronto", "Bangkok|13.754|100.501|Asia/Bangkok", "Chiang Mai|18.790|98.985|Asia/Bangkok", "Luang Prabang|19.893|102.153|Asia/Vientiane",
            "Pékin|39.907|116.397|Asia/Shanghai", "Shanghai|31.222|121.458|Asia/Shanghai", "Séoul|37.566|126.978|Asia/Seoul"};

    private Cities() {}

    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences("glass", Context.MODE_PRIVATE); }

    /** The first one is home. */
    static List<String> usual(Context c) {
        List<String> own = OurPlaces.load(c).cities;
        return new ArrayList<>(own.isEmpty() ? Arrays.asList(c.getResources().getStringArray(R.array.weather_cities)) : own);
    }

    static List<String> rows(Context c) {
        String saved = prefs(c).getString(KEY, "");
        List<String> usual = usual(c);
        List<String> rows = saved.isEmpty() ? new ArrayList<>(usual) : new ArrayList<>(Arrays.asList(saved.split("\n")));
        rows.removeIf(r -> !valid(r));
        return rows.isEmpty() ? usual : rows;
    }

    static List<WeatherData.City> shown(Context c) { return WeatherData.parse(rows(c).toArray(new String[0])); }

    static void save(Context c, List<String> rows) { prefs(c).edit().putString(KEY, String.join("\n", rows)).apply(); }

    static String name(String row) { return row.substring(0, row.indexOf('|')); }

    /** A name, a place on Earth and a zone this TV knows: anything else would stop the home screen. */
    static boolean valid(String row) {
        String[] f = row.split("\\|");
        if (f.length < 3 || f[0].trim().isEmpty()) return false;
        try {
            if (Math.abs(Double.parseDouble(f[1])) > 90 || Math.abs(Double.parseDouble(f[2])) > 180) return false;
            if (f.length > 3) java.time.ZoneId.of(f[3]);
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** Known cities that are not shown yet. */
    static List<String> ideas(Context c, List<String> now) {
        List<String> all = usual(c);
        all.addAll(Arrays.asList(IDEAS));
        all.removeIf(r -> now.stream().anyMatch(n -> name(n).equals(name(r))));
        return all;
    }

    static boolean abroad(String row) { return Places.abroad(WeatherData.parse(new String[] {row}).get(0)); }

    /** The first city abroad has the large clock: this puts the next one in its place. */
    static List<String> nextFar(List<String> rows) {
        List<String> out = new ArrayList<>(rows), away = new ArrayList<>();
        for (String r : rows) if (abroad(r)) away.add(r);
        if (away.size() < 2) return out;
        java.util.Collections.rotate(away, -1);
        int k = 0;
        for (int i = 0; i < out.size(); i++) if (abroad(rows.get(i))) out.set(i, away.get(k++));
        return out;
    }

    /** Open-Meteo's geocoder: it only receives the name. */
    static String search(String name, int count) {
        return "https://geocoding-api.open-meteo.com/v1/search?count=" + count + "&language=fr&name=" + android.net.Uri.encode(name);
    }

    /** Null for an answer that cannot be shown. */
    static String row(JSONObject o) {
        if (o == null) return null;
        String row = o.optString("name").replaceAll("[|\\n]", " ") + String.format(Locale.ROOT, "|%.3f|%.3f|", o.optDouble("latitude", 999), o.optDouble("longitude", 999)) + o.optString("timezone", "?");
        return Cities.valid(row) ? row : null;
    }

    /** The town of that name closest to a point, else a hill or an island; under the name asked. Null when unknown. Off the main thread. */
    static String nearest(String name, double lat, double lon) {
        JSONArray answer = WeatherData.fetch(search(name, 10));
        JSONObject first = answer == null ? null : answer.optJSONObject(0);
        JSONArray found = first == null ? null : first.optJSONArray("results");
        String best = null;
        double least = Double.MAX_VALUE;
        for (int i = 0; found != null && i < found.length(); i++) {
            JSONObject o = found.optJSONObject(i);
            String row = row(o);
            double far = o == null ? 0 : Math.hypot(o.optDouble("latitude") - lat, (o.optDouble("longitude") - lon) * Math.cos(Math.toRadians(lat)));
            if (row == null) continue;
            if (!o.optString("feature_code").startsWith("PPL")) far += 1000;
            if (far >= least) continue;
            least = far;
            best = name.replace('|', ' ') + row.substring(row.indexOf('|'));
        }
        return best;
    }
}
