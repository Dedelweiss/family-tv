package com.ivantrj.glasslauncher;

import org.json.JSONException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;

/**
 * Makes the local copy match an online album: downloads what is new, then drops what left it.
 * An interrupted sync carries on where it stopped. The source fails rather than return half a
 * list, so an outage never empties the slideshow, while an emptied album does empty it.
 */
final class AlbumSync {

    interface Source {
        /** File name to image address, the whole album. */
        Map<String, String> list(BooleanSupplier cancelled) throws IOException, JSONException;
        byte[] image(String url) throws IOException;
    }

    /** Where the copies live (PhotoStore on the TV). */
    interface Shelf {
        Set<String> names();
        boolean add(String name, byte[] data);
        void remove(String name);
    }

    private final Source source;
    private final Shelf shelf;
    private final int maxPhotos;

    AlbumSync(Source source, Shelf shelf, int maxPhotos) {
        this.source = source;
        this.shelf = shelf;
        this.maxPhotos = maxPhotos;
    }

    /** True when it went to the end; false when it was cancelled. */
    boolean run(BooleanSupplier cancelled) throws IOException, JSONException {
        Map<String, String> wanted = source.list(cancelled);
        Set<String> have = shelf.names();
        // What left the album goes first: whoever removed a photo wants it off the screen
        for (String name : have) if (!wanted.containsKey(name)) shelf.remove(name);
        int count = 0, added = 0, failed = 0;
        for (Map.Entry<String, String> e : wanted.entrySet()) {
            if (count++ >= maxPhotos) break;
            if (have.contains(e.getKey())) continue;
            if (cancelled.getAsBoolean()) return false;
            if (download(e.getKey(), e.getValue())) added++;
            else failed++;
        }
        if (added == 0 && failed > 0) throw new IOException("no photo could be downloaded");
        return true;
    }

    /** One bad photo must not stop the others. */
    private boolean download(String name, String url) {
        try {
            return shelf.add(name, source.image(url));
        } catch (IOException e) {
            return false;
        }
    }

    /** Ids come from outside: hashed, so they can never be a path. */
    static String fileName(String id) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(id.getBytes(StandardCharsets.UTF_8));
            StringBuilder s = new StringBuilder();
            for (int i = 0; i < 16; i++) s.append(String.format("%02x", hash[i]));
            return s.append(".jpg").toString();
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
