package com.ivantrj.glasslauncher;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Somebody's journey, from voyage.txt: who, then the steps with their dates. Plain Java, tested without a TV. */
final class Trip {

    static final class Stop {
        final String name;
        final double lat, lon;
        final ZoneId zone;
        final LocalDate from, to;
        final List<double[]> via = new ArrayList<>(); // passed on the way here

        private Stop(String[] f) {
            name = f[0].trim();
            lat = Double.parseDouble(f[1]);
            lon = Double.parseDouble(f[2]);
            zone = ZoneId.of(f[3].trim());
            from = LocalDate.parse(f[4].trim());
            to = LocalDate.parse(f[5].trim());
        }
    }

    final String who;
    final List<Stop> stops = new ArrayList<>();

    private Trip(String who) { this.who = who; }

    /** Null when there is nothing to show; a line that cannot be read is left out. */
    static Trip read(List<String> lines) {
        Trip trip = null;
        List<double[]> via = new ArrayList<>();
        for (String raw : lines) {
            String line = raw.trim();
            if (line.isEmpty() || line.startsWith("#")) continue;
            if (trip == null) {
                trip = new Trip(line);
                continue;
            }
            try {
                String[] f = line.replaceFirst("^>", "").split("\\|");
                if (line.startsWith(">")) {
                    via.add(new double[] {Double.parseDouble(f[0]), Double.parseDouble(f[1])});
                    continue;
                }
                Stop s = new Stop(f);
                s.via.addAll(via);
                via.clear();
                trip.stops.add(s);
            } catch (RuntimeException ignored) { // a typing mistake must not take the whole journey away
            }
        }
        return trip == null || trip.stops.isEmpty() ? null : trip;
    }

    /** The step of that moment, by the calendar over there; -1 before the departure. */
    int at(long ms) {
        int now = -1;
        for (int i = 0; i < stops.size(); i++) if (!day(ms, stops.get(i).zone).isBefore(stops.get(i).from)) now = i;
        return now;
    }

    boolean over(long ms) {
        Stop last = stops.get(stops.size() - 1);
        return day(ms, last.zone).isAfter(last.to);
    }

    static LocalDate day(long ms, ZoneId zone) { return Instant.ofEpochMilli(ms).atZone(zone).toLocalDate(); }

    long daysBefore(int stop, long ms) { return ChronoUnit.DAYS.between(day(ms, ZoneId.systemDefault()), stops.get(stop).from); }

    /** "Du 2 mars au 26 mai", with the year when it is not this one. */
    static String dates(Stop s, long ms) {
        int year = day(ms, s.zone).getYear();
        return "Du " + date(s.from, s.from.getYear() != s.to.getYear() ? year : 0) + " au " + date(s.to, year);
    }

    static String date(LocalDate d, int year) {
        String text = d.format(DateTimeFormatter.ofPattern("d MMMM", Locale.FRANCE)).replaceFirst("^1 ", "1er ");
        return year == 0 || d.getYear() == year ? text : text + " " + d.getYear();
    }

    /** "départ dans 68 jours", "en ce moment : Krabi", "terminé". */
    String where(long ms, ZoneId home) {
        if (over(ms)) return "terminé";
        int i = at(ms);
        if (i >= 0) return "en ce moment : " + stops.get(i).name;
        long days = ChronoUnit.DAYS.between(Instant.ofEpochMilli(ms).atZone(home).toLocalDate(), stops.get(0).from);
        return days <= 0 ? "départ aujourd'hui" : days == 1 ? "départ demain" : "départ dans " + days + " jours";
    }

    /** "aujourd'hui", "hier", "il y a 4 jours", then the date. */
    static String ago(long then, long ms, ZoneId zone) {
        long days = ChronoUnit.DAYS.between(day(then, zone), day(ms, zone));
        return days <= 0 ? "aujourd'hui" : days == 1 ? "hier" : days < 8 ? "il y a " + days + " jours" : "le " + date(day(then, zone), day(ms, zone).getYear());
    }

    /** When both sides are awake, 8 to 22: the hours of the family. */
    static String call(ZoneId here, ZoneId there, long ms) {
        long start = Sun.midnight(ms, here);
        int first = -1, last = -1;
        for (int h = 8; h < 22; h++) {
            if (!awake(start + h * 3_600_000L, there)) continue;
            if (first < 0) first = h;
            last = h + 1;
        }
        if (first < 0) return awake(ms, there) ? "" : "Là-bas, c'est la nuit.";
        float now = Places.hour(ms, here);
        if (now >= first && now < last && awake(ms, there)) return "Bon moment pour appeler, jusqu'à " + last + " h.";
        return (awake(ms, there) ? "Là-bas on est debout." : "Là-bas on dort.") + " Appeler plutôt entre " + first + " h et " + last + " h.";
    }

    private static boolean awake(long ms, ZoneId zone) {
        float h = Places.hour(ms, zone);
        return h >= 8 && h < 22;
    }

    /** The place somebody wrote before a colon under a photo ("Luang Prabang : le marché"), or null. */
    static String told(String caption) {
        int at = caption.indexOf(':');
        String place = at < 0 ? "" : caption.substring(0, at).trim();
        return place.length() >= 2 && place.length() <= 40 && place.matches("[\\p{L}' .-]+") ? place : null;
    }

    /** What stands after the place. */
    static String words(String caption) {
        String text = told(caption) == null ? caption.trim() : caption.substring(caption.indexOf(':') + 1).trim();
        return text.isEmpty() ? text : Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }
}
