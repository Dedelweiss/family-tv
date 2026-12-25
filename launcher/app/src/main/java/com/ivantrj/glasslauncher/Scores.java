package com.ivantrj.glasslauncher;

import android.content.Context;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

/** The family and its results, in two small files that stay on the TV. */
final class Scores {

    final Family family;
    final Results results;
    private final File familyFile, resultsFile;
    java.util.function.Consumer<int[]> heard = values -> {}; // the evening under way, which also counts for guests

    Scores(Context context) {
        familyFile = new File(context.getFilesDir(), "family.txt");
        resultsFile = new File(context.getFilesDir(), "results.txt");
        family = Family.read(read(familyFile));
        results = Results.read(read(resultsFile));
    }

    void saveFamily() { write(familyFile, family.write()); }

    List<Integer> ids() {
        List<Integer> ids = new ArrayList<>();
        for (Family.Person p : family.people) ids.add(p.id);
        return ids;
    }

    /** Keeps the result; returns how the two players stand when there are only two, or "". */
    String record(String game, Party party, int... values) { return record(game, 0, party, values); }

    /** {@code level}: from 1, for the games of Results.levels; each has its own ranking. */
    String record(String game, int level, Party party, int... values) {
        Sounds.play("win");
        Glow.show(Glow.GOLD);
        heard.accept(values);
        int known = 0;
        for (int id : party.ids) if (id > 0) known++;
        if (known == 0) return "";
        results.add(level > 0 ? game + "." + level : game, party.ids, values);
        write(resultsFile, results.write());
        if (party.size() != 2 || known < 2) return "";
        Results.Duel d = results.duel(party.ids[0], party.ids[1], null);
        if (d.wonA == d.wonB) return " Égalité entre vous : " + d.wonA + " partout.";
        int ahead = d.wonA > d.wonB ? 0 : 1;
        return " " + party.names[ahead] + " mène " + Math.max(d.wonA, d.wonB) + " à " + Math.min(d.wonA, d.wonB) + ".";
    }

    private static String read(File f) {
        try {
            return f.isFile() ? new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8) : "";
        } catch (IOException e) {
            return "";
        }
    }

    /** Through a second file: a power cut leaves the old results or the new ones, never half. */
    private static void write(File f, String text) {
        File fresh = new File(f.getPath() + ".new");
        try {
            Files.write(fresh.toPath(), text.getBytes(StandardCharsets.UTF_8));
            Files.move(fresh.toPath(), f.toPath(), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ignored) { // the screen still shows them; the next game tries again
        }
    }
}
