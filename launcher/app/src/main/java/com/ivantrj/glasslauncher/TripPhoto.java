package com.ivantrj.glasslauncher;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** A photo of the shared album with when it was taken and what was written under it. */
final class TripPhoto {

    /** Written by SharedAlbum beside the photos: file, time, words. */
    static final String NOTES = "album-notes.txt";

    final File file;
    final long taken;
    final String caption;

    private TripPhoto(File file, long taken, String caption) {
        this.file = file;
        this.taken = taken;
        this.caption = caption;
    }

    /** Those taken since that moment and already on the TV, the newest first. */
    static List<TripPhoto> since(File filesDir, long start) {
        List<TripPhoto> out = new ArrayList<>();
        try {
            for (String line : Files.readAllLines(new File(filesDir, NOTES).toPath(), StandardCharsets.UTF_8)) {
                String[] f = line.split("\t", 3);
                if (f.length < 3 || !f[0].matches("[0-9a-f]+\\.jpg") || !f[1].matches("\\d{1,15}")) continue;
                TripPhoto p = new TripPhoto(new File(new File(filesDir, PhotoStore.ALBUM), f[0]), Long.parseLong(f[1]), f[2]);
                if (p.taken >= start && p.file.isFile()) out.add(p);
            }
        } catch (IOException ignored) { // no album yet
        }
        Collections.sort(out, (a, b) -> Long.compare(b.taken, a.taken));
        return out;
    }
}
