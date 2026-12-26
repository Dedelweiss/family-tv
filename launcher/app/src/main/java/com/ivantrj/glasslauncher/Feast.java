package com.ivantrj.glasslauncher;

import android.content.SharedPreferences;

import java.time.LocalDate;

/**
 * The feasts that dress the home screen: each comes and goes with the calendar, Ambiance can
 * put it away sooner, or show any of them for a day.
 */
enum Feast {
    CHRISTMAS("Noël", "Décor de Noël", "jusqu'au 1er janvier", "joyeux Noël", "christmas_tree", "christmas_lamps"),
    VALENTINE("Saint-Valentin", "Décor de Saint-Valentin", "jusqu'au 14 février", "bonne Saint-Valentin", "valentine", "valentine_lights"),
    EASTER("Pâques", "Décor de Pâques", "jusqu'au lundi", "joyeuses Pâques", "easter", "easter_lights"),
    JULY("Fête nationale", "Décor du 14 juillet", "jusqu'au 14 juillet", "bonne fête nationale", "july", "july_lights"),
    HALLOWEEN("Halloween", "Décor d'Halloween", "jusqu'au 31 octobre", "joyeux Halloween", "halloween", "halloween_lights");

    private static final String TRIED = "feast_tried", TRIED_ON = "feast_tried_on";
    private static final int SOON = 10, CHRISTMAS_SOON = 40; // days

    /** Its name, its row in Ambiance, how long it stays, what is said on the day, and its picture with what shines in it. */
    final String name, label, until, wish, piece, lamps;

    Feast(String name, String label, String until, String wish, String piece, String lamps) {
        this.name = name;
        this.label = label;
        this.until = until;
        this.wish = wish;
        this.piece = piece;
        this.lamps = lamps;
    }

    // ---------------------------------------------------------------- the calendar

    /** Easter Sunday, by the Gregorian reckoning of Meeus. */
    static LocalDate easter(int year) {
        int a = year % 19, b = year / 100, c = year % 100;
        int h = (19 * a + b - b / 4 - (b - (b + 8) / 25 + 1) / 3 + 15) % 30, l = (32 + 2 * (b % 4) + 2 * (c / 4) - h - c % 4) % 7;
        int m = (a + 11 * h + 22 * l) / 451, n = h + l - 7 * m + 114;
        return LocalDate.of(year, n / 31, n % 31 + 1);
    }

    /** The day it is wished. */
    private LocalDate day(int year) {
        switch (this) {
            case VALENTINE: return LocalDate.of(year, 2, 14);
            case EASTER: return easter(year);
            case JULY: return LocalDate.of(year, 7, 14);
            case HALLOWEEN: return LocalDate.of(year, 10, 31);
            default: return LocalDate.of(year, 12, 25);
        }
    }

    private boolean season(LocalDate day) {
        LocalDate feast = day(day.getYear());
        switch (this) {
            case CHRISTMAS: return day.getMonthValue() == 12 || day.getDayOfYear() == 1;
            case HALLOWEEN: return between(day, feast.minusDays(16), feast);
            case EASTER: return between(day, feast.minusDays(7), feast.plusDays(1));
            default: return between(day, feast.minusDays(6), feast);
        }
    }

    private static boolean between(LocalDate day, LocalDate first, LocalDate last) { return !day.isBefore(first) && !day.isAfter(last); }

    /** The one whose season it is, or null. */
    static Feast at(LocalDate day) {
        for (Feast f : values()) if (f.season(day)) return f;
        return null;
    }

    /** ", Halloween dans 3 jours", ", joyeux Halloween", or "" when none is near. */
    static String words(LocalDate day) {
        if (day.getDayOfYear() == 1) return ", bonne année";
        for (Feast f : values()) {
            long days = f.day(day.getYear()).toEpochDay() - day.toEpochDay();
            if (days == 0) return ", " + f.wish;
            if (days > 0 && days <= (f == CHRISTMAS ? CHRISTMAS_SOON : SOON)) return ", " + f.name + in(days);
        }
        return day.getMonthValue() == 12 ? ", Nouvel An" + in(day.lengthOfYear() + 1 - day.getDayOfYear()) : "";
    }

    private static String in(long days) { return days == 1 ? " demain" : " dans " + days + " jours"; }

    // ---------------------------------------------------------------- what was chosen

    /** The year a season began: the first of January belongs to the winter before. */
    static int year(LocalDate day) { return day.getDayOfYear() == 1 ? day.getYear() - 1 : day.getYear(); }

    private String key() { return name().toLowerCase(java.util.Locale.ROOT) + "_away"; } // the year it was put away for

    /** The one put up by hand for today, or null. */
    static Feast tried(SharedPreferences prefs, LocalDate day) {
        if (prefs.getLong(TRIED_ON, 0) != day.toEpochDay()) return null;
        String name = prefs.getString(TRIED, "");
        for (Feast f : values()) if (f.name().equals(name)) return f;
        return null;
    }

    /** Until midnight; null goes back to the calendar. */
    static void attempt(SharedPreferences prefs, Feast f, LocalDate day) {
        if (f == null) prefs.edit().remove(TRIED).remove(TRIED_ON).apply();
        else prefs.edit().putString(TRIED, f.name()).putLong(TRIED_ON, day.toEpochDay()).apply();
    }

    /** What dresses the screen that day, or null. */
    static Feast shown(SharedPreferences prefs, LocalDate day) {
        Feast tried = tried(prefs, day), now = at(day);
        return tried != null ? tried : now != null && now.up(prefs, day) ? now : null;
    }

    boolean up(SharedPreferences prefs, LocalDate day) { return prefs.getInt(key(), 0) != year(day); }

    void toggle(SharedPreferences prefs, LocalDate day) { prefs.edit().putInt(key(), up(prefs, day) ? year(day) : 0).apply(); }
}
