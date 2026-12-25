package com.ivantrj.glasslauncher;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/** The last notes of the family, one file each, named after when it was written. The oldest leave by themselves. */
final class NoteBook {

    static final int KEPT = 12;

    private NoteBook() {}

    private static File dir(File filesDir) { return new File(filesDir, "notes"); }

    private static File file(File filesDir, FamilyNote note) { return new File(dir(filesDir), note.at + ".json"); }

    /** The newest first. */
    private static List<File> files(File filesDir) {
        File[] found = dir(filesDir).listFiles((d, name) -> name.matches("\\d{1,15}\\.json"));
        List<File> files = new ArrayList<>(found == null ? List.of() : Arrays.asList(found));
        files.sort(Comparator.comparingLong(NoteBook::time).reversed());
        return files;
    }

    private static long time(File f) { return Long.parseLong(f.getName().replace(".json", "")); }

    static int count(File filesDir) { return files(filesDir).size(); }

    static List<FamilyNote> all(File filesDir) {
        List<FamilyNote> notes = new ArrayList<>();
        for (File f : files(filesDir)) {
            FamilyNote note = FamilyNote.readFrom(f);
            if (note != null) notes.add(note);
        }
        return notes;
    }

    /** The first time only: the note already on the sign goes into the book. */
    static synchronized void open(File filesDir) {
        if (!dir(filesDir).mkdirs()) return;
        FamilyNote before = FamilyNote.load(filesDir);
        if (before != null) before.writeTo(file(filesDir, before));
    }

    static synchronized void add(File filesDir, FamilyNote note) {
        open(filesDir);
        note.writeTo(file(filesDir, note));
        List<File> files = files(filesDir);
        for (int i = KEPT; i < files.size(); i++) files.get(i).delete();
    }

    static synchronized void remove(File filesDir, FamilyNote note) {
        //noinspection ResultOfMethodCallIgnored
        file(filesDir, note).delete();
    }
}
