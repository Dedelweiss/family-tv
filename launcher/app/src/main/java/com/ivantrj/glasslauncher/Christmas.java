package com.ivantrj.glasslauncher;

import android.content.SharedPreferences;

import java.time.LocalDate;

/** The Christmas set: it comes and goes with the calendar, and Ambiance can put it away sooner. */
final class Christmas {

    private static final String KEY = "christmas_away"; // the winter it was put away for

    private Christmas() {}

    /** From the first of December to New Year's Day. */
    static boolean season(LocalDate day) { return day.getMonthValue() == 12 || day.getDayOfYear() == 1; }

    /** The year a winter began: the first of January belongs to the one before. */
    static int winter(LocalDate day) { return day.getMonthValue() == 12 ? day.getYear() : day.getYear() - 1; }

    static boolean shown(SharedPreferences prefs, LocalDate day) { return season(day) && prefs.getInt(KEY, 0) != winter(day); }

    static void toggle(SharedPreferences prefs, LocalDate day) {
        prefs.edit().putInt(KEY, shown(prefs, day) ? winter(day) : 0).apply();
    }
}
