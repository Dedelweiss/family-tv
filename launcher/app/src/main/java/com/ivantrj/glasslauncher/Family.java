package com.ivantrj.glasslauncher;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The people who play on this TV: a first name and a favourite pawn, found again each time. */
final class Family {

    static final int MAX = 10, NAME = 12;

    static final class Person {
        final int id; // kept in the results, so that a name can change
        String name;
        int shape, born; // born: month x 100 + day, 0 when nobody said

        private Person(int id, String name, int shape) {
            this.id = id;
            this.name = name;
            this.shape = shape;
        }
    }

    final List<Person> people = new ArrayList<>();
    private int nextId = 1;

    /** One "id shape name" per line, after the next free id: a number is never used twice. Then "born id 512" for the 12th of May. */
    static Family read(String saved) {
        Family f = new Family();
        for (String line : saved.split("\n")) {
            String[] p = line.trim().split(" ", 3);
            if (p.length == 2 && p[0].equals("next") && p[1].matches("\\d{1,6}")) f.nextId = Math.max(f.nextId, Integer.parseInt(p[1]));
            if (p.length == 3 && p[0].equals("born") && p[1].matches("\\d{1,6}") && f.byId(Integer.parseInt(p[1])) != null) f.byId(Integer.parseInt(p[1])).born = born(p[2]);
            if (p.length < 3 || !p[0].matches("\\d{1,6}") || !p[1].matches("\\d{1,2}") || Integer.parseInt(p[1]) >= Party.SHAPES.length || f.people.size() >= MAX) continue;
            Person person = new Person(Integer.parseInt(p[0]), clean(p[2]), Integer.parseInt(p[1]));
            f.people.add(person);
            f.nextId = Math.max(f.nextId, person.id + 1);
        }
        return f;
    }

    String write() {
        StringBuilder s = new StringBuilder("next ").append(nextId).append('\n');
        for (Person p : people) s.append(p.id).append(' ').append(p.shape).append(' ').append(p.name).append('\n');
        for (Person p : people) if (p.born > 0) s.append("born ").append(p.id).append(' ').append(p.born).append('\n');
        return s.toString();
    }

    /** 0 for a day that does not exist. */
    private static int born(String s) {
        int n = s.matches("\\d{3,4}") ? Integer.parseInt(s) : 0, month = n / 100, day = n % 100;
        return month >= 1 && month <= 12 && day >= 1 && day <= java.time.Month.of(month).maxLength() ? n : 0;
    }

    Person find(String name) {
        String wanted = clean(name).toLowerCase(Locale.FRENCH);
        for (Person p : people) if (p.name.toLowerCase(Locale.FRENCH).equals(wanted)) return p;
        return null;
    }

    Person byId(int id) {
        for (Person p : people) if (p.id == id) return p;
        return null;
    }

    /** The person of that name, new if needed; null when the name is empty or the family is full. */
    Person add(String name, int shape) {
        Person known = find(name);
        if (known != null) return known;
        String clean = clean(name);
        if (clean.isEmpty() || people.size() >= MAX) return null;
        Person p = new Person(nextId++, clean, shape);
        people.add(p);
        return p;
    }

    /** The pawn the fewest people have chosen. */
    int freeShape() {
        int[] used = new int[Party.SHAPES.length];
        for (Person p : people) used[p.shape]++;
        int best = 0;
        for (int i = 1; i < used.length; i++) if (used[i] < used[best]) best = i;
        return best;
    }

    static String clean(String name) {
        String s = name.replaceAll("[^\\p{L}\\p{N} '-]", "").replaceAll(" +", " ").trim();
        return s.length() > NAME ? s.substring(0, NAME).trim() : s;
    }
}
