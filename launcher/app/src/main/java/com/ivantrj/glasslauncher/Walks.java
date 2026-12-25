package com.ivantrj.glasslauncher;

import android.content.Context;
import android.content.SharedPreferences;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDate;
import java.time.ZoneId;

/**
 * The right to use Google Street View: the key of the family (./configure.sh street), and how many views are left.
 * The first 5,000 of a month are free. Google stops at the daily limit set in its console; the TV stops before.
 */
final class Walks {

    static final int DAY = 150, MONTH = 4600;
    private static final ZoneId GOOGLE = ZoneId.of("America/Los_Angeles"); // its days begin there

    private final SharedPreferences kept;
    final String key; // null: no walks on this TV. Never logged

    Walks(Context context) {
        kept = context.getSharedPreferences("walks", Context.MODE_PRIVATE);
        key = key(new File(context.getFilesDir(), "street.txt"));
    }

    private static String key(File file) {
        try {
            String k = file.isFile() ? new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8).trim() : "";
            return k.matches("AIza[\\w-]{35}") ? k : null;
        } catch (IOException e) {
            return null;
        }
    }

    /** Views left with {@code day} already used today and {@code month} this month. */
    static int left(int day, int month) { return Math.max(0, Math.min(DAY - day, MONTH - month)); }

    int left() {
        String today = LocalDate.now(GOOGLE).toString();
        if (today.equals(kept.getString("spent", ""))) return 0;
        return left(today.equals(kept.getString("day", "")) ? kept.getInt("today", 0) : 0, today.substring(0, 7).equals(kept.getString("month", "")) ? kept.getInt("total", 0) : 0);
    }

    boolean monthOver() {
        return LocalDate.now(GOOGLE).toString().substring(0, 7).equals(kept.getString("month", "")) && kept.getInt("total", 0) >= MONTH;
    }

    /** A phone has opened a view. */
    void count() {
        String today = LocalDate.now(GOOGLE).toString(), month = today.substring(0, 7);
        int day = today.equals(kept.getString("day", "")) ? kept.getInt("today", 0) : 0, all = month.equals(kept.getString("month", "")) ? kept.getInt("total", 0) : 0;
        kept.edit().putString("day", today).putInt("today", day + 1).putString("month", month).putInt("total", all + 1).apply();
    }

    /** Google says that the limit is reached: nothing more before its next day. */
    void spent() { kept.edit().putString("spent", LocalDate.now(GOOGLE).toString()).apply(); }
}
