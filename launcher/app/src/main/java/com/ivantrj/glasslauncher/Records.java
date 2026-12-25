package com.ivantrj.glasslauncher;

import java.util.ArrayList;
import java.util.List;

/** The family's five best scores, kept as one short text: "Léa 4200,Papi 3100". */
final class Records {

    static final int KEPT = 5;

    static final class Entry {
        final String name;
        final int score;

        Entry(String name, int score) {
            this.name = name;
            this.score = score;
        }
    }

    final List<Entry> entries = new ArrayList<>();

    Records(String saved) {
        for (String part : saved.split(",")) {
            if (part.matches("[\\p{L}\\p{N} '-]{1,12} \\d{1,8}")) {
                int cut = part.lastIndexOf(' ');
                entries.add(new Entry(part.substring(0, cut), Integer.parseInt(part.substring(cut + 1))));
            }
        }
    }

    /** The place this score would take, from 0, or -1 when it is not among the best. */
    int place(int score) {
        if (score <= 0) return -1;
        int i = 0;
        while (i < entries.size() && entries.get(i).score >= score) i++;
        return i < KEPT ? i : -1;
    }

    void add(String name, int score) {
        int at = place(score);
        if (at < 0) return;
        entries.add(at, new Entry(name, score));
        if (entries.size() > KEPT) entries.remove(KEPT);
    }

    String save() {
        StringBuilder s = new StringBuilder();
        for (Entry e : entries) s.append(s.length() == 0 ? "" : ",").append(e.name).append(' ').append(e.score);
        return s.toString();
    }
}
