package com.ivantrj.glasslauncher;

import android.content.SharedPreferences;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/** Whose birthday it is, by the dates given in Jeux, Famille. The decoration lasts the day; Ambiance can put it away sooner. */
final class Birthdays {

    static final String[] MONTHS = {"janvier", "février", "mars", "avril", "mai", "juin", "juillet", "août", "septembre", "octobre", "novembre", "décembre"};
    private static final String KEY = "birthday_away"; // the day it was put away for

    private Birthdays() {}

    static Family family(File filesDir) {
        try {
            return Family.read(new String(Files.readAllBytes(new File(filesDir, "family.txt").toPath()), StandardCharsets.UTF_8));
        } catch (IOException e) {
            return Family.read(""); // nobody yet
        }
    }

    /** The day it is kept that year: the 29th of February becomes the 28th when there is none. */
    static LocalDate day(int born, int year) {
        LocalDate first = LocalDate.of(year, born / 100, 1);
        return first.withDayOfMonth(Math.min(born % 100, first.lengthOfMonth()));
    }

    /** "Maman", "Maman et Papa", "" on any other day. */
    static String today(Family family, LocalDate day) {
        List<String> names = new ArrayList<>();
        for (Family.Person p : family.people) if (p.born > 0 && day(p.born, day.getYear()).equals(day)) names.add(p.name);
        return names.size() < 2 ? String.join("", names) : String.join(", ", names.subList(0, names.size() - 1)) + " et " + names.get(names.size() - 1);
    }

    /** "Maman, demain", "Papa, 12 mai"; "" when no date was given. */
    static String next(Family family, LocalDate day) {
        Family.Person who = null;
        long least = Long.MAX_VALUE;
        for (Family.Person p : family.people) {
            if (p.born == 0) continue;
            LocalDate at = day(p.born, day.getYear());
            long days = ChronoUnit.DAYS.between(day, at.isBefore(day) ? day(p.born, day.getYear() + 1) : at);
            if (days >= least) continue;
            least = days;
            who = p;
        }
        return who == null ? "" : who.name + ", " + (least == 0 ? "aujourd'hui" : least == 1 ? "demain" : date(who.born));
    }

    static String date(int born) { return (born % 100 == 1 ? "1er" : born % 100) + " " + MONTHS[born / 100 - 1]; }

    /** "25/12", where there is little room. */
    static String brief(int born) { return born % 100 + "/" + born / 100; }

    static String shown(SharedPreferences prefs, Family family, LocalDate day) { return prefs.getLong(KEY, 0) == day.toEpochDay() ? "" : today(family, day); }

    static void toggle(SharedPreferences prefs, LocalDate day) { prefs.edit().putLong(KEY, prefs.getLong(KEY, 0) == day.toEpochDay() ? 0 : day.toEpochDay()).apply(); }
}
