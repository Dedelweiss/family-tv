package com.ivantrj.glasslauncher;

import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** The figures one may have at the foot of the clock, and those that are there. */
final class FamilyMembers {

    static final int PERSON = 0, PET = 1, WINGED = 2;
    private static final String KEY = "family_members";

    static final class Member {
        final String art, name;
        final int kind, size, every, hops; // hops: how many small jumps, every so many milliseconds
        final boolean usual;

        private Member(String art, String name, int kind, int size, int every, int hops, boolean usual) {
            this.art = art;
            this.name = name;
            this.kind = kind;
            this.size = size;
            this.every = every;
            this.hops = hops;
            this.usual = usual;
        }

        /** The picture in assets/family; a winged one has several. */
        String file() { return kind == WINGED ? art + 1 : art; }
    }

    static final Member[] ALL = {
            new Member("grandpa", "Papi", PERSON, 134, 41_000, 1, false), new Member("father", "Papa", PERSON, 142, 23_000, 1, true),
            new Member("mother", "Maman", PERSON, 131, 31_000, 1, true), new Member("daughter", "Fille", PERSON, 126, 19_000, 2, true),
            new Member("son", "Garçon", PERSON, 136, 27_000, 1, true), new Member("granny", "Mamie", PERSON, 130, 37_000, 1, false),
            new Member("baby", "Bébé", PERSON, 82, 13_000, 2, false),
            new Member("tabby", "Chat brun", PET, 68, 0, 0, true), new Member("ginger", "Chat roux", PET, 68, 0, 0, false), new Member("yorkie", "Yorkshire", PET, 62, 11_000, 3, true),
            new Member("labrador", "Labrador", PET, 86, 17_000, 2, false), new Member("greycat", "Chat gris", PET, 68, 0, 0, false),
            new Member("hens", "Poules", PET, 92, 9_000, 1, false), new Member("turtles", "Tortues", PET, 92, 0, 0, false),
            new Member("tuxedo", "Chat noir et blanc", PET, 68, 0, 0, true),
            new Member("angel_cat", "Chat ailé", WINGED, 124, 0, 0, true), new Member("angel_rabbit", "Lapin ailé", WINGED, 108, 0, 0, true)};

    static List<Member> shown(SharedPreferences prefs) {
        Set<String> chosen = prefs.getStringSet(KEY, null);
        List<Member> out = new ArrayList<>();
        for (Member m : ALL) if (chosen == null ? m.usual : chosen.contains(m.art)) out.add(m);
        return out;
    }

    /** Adds the figure, or takes it away. */
    static void toggle(SharedPreferences prefs, Member m) {
        Set<String> now = new HashSet<>();
        for (Member s : shown(prefs)) now.add(s.art);
        if (!now.remove(m.art)) now.add(m.art);
        prefs.edit().putStringSet(KEY, now).apply();
    }

    static List<Member> of(List<Member> from, int... kinds) {
        List<Member> out = new ArrayList<>(from);
        out.removeIf(m -> Arrays.stream(kinds).noneMatch(k -> k == m.kind));
        return out;
    }

    private FamilyMembers() {}
}
