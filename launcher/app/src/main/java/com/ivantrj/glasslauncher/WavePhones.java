package com.ivantrj.glasslauncher;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;

/** The phones that ring for a greeting, and which of them saw the last one. Two of the same name ring together. */
final class WavePhones {

    static final class Someone {
        final String name;
        final List<String> ids = new ArrayList<>();
        long sent, seen; // of the last greeting to that person; 0 when none, or not seen yet

        private Someone(String name) { this.name = name; }
    }

    final List<Someone> people = new ArrayList<>();
    int nameless; // these only ring for everybody
    private final JSONArray phones;

    private WavePhones(JSONArray phones) {
        this.phones = phones;
        for (int i = 0; i < phones.length(); i++) {
            JSONObject p = phones.optJSONObject(i);
            String name = p == null ? "" : p.optString("name");
            if (name.isEmpty()) nameless++;
            else join(name, p);
        }
    }

    private void join(String name, JSONObject p) {
        Someone found = null;
        for (Someone s : people) if (s.name.equalsIgnoreCase(name)) found = s;
        if (found == null) people.add(found = new Someone(name));
        found.ids.add(p.optString("id"));
        long sent = p.optLong("sent"), seen = p.optLong("seen");
        if (sent > found.sent) {
            found.sent = sent;
            found.seen = seen;
        } else if (sent == found.sent && seen > 0) {
            found.seen = found.seen == 0 ? seen : Math.min(found.seen, seen);
        }
    }

    /** What the relay answers, with the names opened. */
    static WavePhones open(byte[] answer, RelayLetter letter) throws JSONException {
        JSONArray phones = new JSONArray(new String(answer, StandardCharsets.UTF_8));
        for (int i = 0; i < phones.length(); i++) {
            JSONObject p = phones.getJSONObject(i);
            p.put("name", p.isNull("name") ? "" : name(p.getString("id"), p.getString("name"), letter));
        }
        return new WavePhones(phones);
    }

    private static String name(String id, String sealed, RelayLetter letter) {
        try {
            byte[] plain = letter.open("phone:" + id, Base64.getUrlDecoder().decode(sealed));
            String name = plain == null ? "" : new JSONObject(new String(plain, StandardCharsets.UTF_8)).optString("name");
            name = name.replaceAll("\\p{Cntrl}", " ").trim();
            return name.substring(0, Math.min(20, name.length()));
        } catch (IllegalArgumentException | JSONException e) {
            return "";
        }
    }

    static WavePhones read(String saved) {
        try {
            return new WavePhones(new JSONArray(saved));
        } catch (JSONException e) {
            return new WavePhones(new JSONArray());
        }
    }

    String write() { return phones.toString(); }

    /** "Ana et Bob ont vu votre coucou", or "" when nobody new has since {@code before}. */
    String news(WavePhones before) {
        List<String> names = new ArrayList<>();
        boolean other = false;
        for (int i = 0; i < phones.length(); i++) {
            JSONObject p = phones.optJSONObject(i);
            if (p.optLong("seen") == 0 || before.seen(p.optString("id")) == p.optLong("seen")) continue;
            String name = p.optString("name");
            if (name.isEmpty()) other = true;
            else if (names.stream().noneMatch(name::equalsIgnoreCase)) names.add(name);
        }
        if (names.isEmpty()) return other ? "Votre coucou a été vu" : "";
        int last = names.size() - 1;
        if (last == 0) return names.get(0) + " a vu votre coucou";
        return String.join(", ", names.subList(0, last)) + " et " + names.get(last) + " ont vu votre coucou";
    }

    private long seen(String id) {
        for (int i = 0; i < phones.length(); i++) if (phones.optJSONObject(i).optString("id").equals(id)) return phones.optJSONObject(i).optLong("seen");
        return 0;
    }

    /** "vu à 18:40", "vu hier", "pas encore vu", or nothing before the first greeting. */
    static String state(Someone s, long now, ZoneId zone) {
        if (s.sent == 0) return "";
        if (s.seen == 0) return "pas encore vu";
        ZonedDateTime at = Instant.ofEpochMilli(s.seen).atZone(zone);
        LocalDate today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate(), day = at.toLocalDate();
        return day.equals(today) ? "vu à " + at.format(DateTimeFormatter.ofPattern("HH:mm"))
                : day.equals(today.minusDays(1)) ? "vu hier" : "vu le " + at.format(DateTimeFormatter.ofPattern("d MMMM", Locale.FRANCE));
    }
}
