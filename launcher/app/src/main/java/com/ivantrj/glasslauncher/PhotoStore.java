package com.ivantrj.glasslauncher;

import android.graphics.Bitmap;
import android.graphics.ImageDecoder;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * One folder of photos in the app's private files dir: those sent from a phone, or the
 * copy of the shared iCloud album. Every photo is re-encoded on
 * arrival: at most 1920 px wide, JPEG, so nothing but a decodable picture is ever kept,
 * and the stick's storage holds a few hundred of them at about 300 KB each.
 */
final class PhotoStore implements AlbumSync.Shelf {

    static final String PHONE = "photos", ALBUM = "photos-album";

    static final int MAX_PHOTOS = 300;
    private static final int MAX_SIDE = 1920;

    private final File dir;

    PhotoStore(File filesDir, String folder) {
        dir = new File(filesDir, folder);
    }

    List<File> list() {
        File[] files = dir.listFiles((d, name) -> name.endsWith(".jpg"));
        List<File> out = new ArrayList<>(files == null ? new ArrayList<>() : Arrays.asList(files));
        out.sort((a, b) -> a.getName().compareTo(b.getName()));
        return out;
    }

    File folder() { return dir; }

    int count() { return list().size(); }

    /** Stores one uploaded picture; false when it is not an image or the store is full. */
    boolean add(byte[] data) {
        return count() < MAX_PHOTOS && add(System.currentTimeMillis() + ".jpg", data);
    }

    @Override
    public Set<String> names() {
        Set<String> out = new HashSet<>();
        for (File f : list()) out.add(f.getName());
        return out;
    }

    @Override
    public void remove(String name) {
        //noinspection ResultOfMethodCallIgnored
        new File(dir, name).delete();
    }

    @Override
    public synchronized boolean add(String name, byte[] data) {
        Bitmap bmp;
        try {
            // Reads JPEG, PNG and HEIC, turns the picture the right way up, and scales as it decodes
            bmp = ImageDecoder.decodeBitmap(ImageDecoder.createSource(ByteBuffer.wrap(data)), (decoder, info, src) -> {
                int w = info.getSize().getWidth(), h = info.getSize().getHeight();
                float k = Math.min(1f, MAX_SIDE / (float) Math.max(w, h));
                decoder.setTargetSize(Math.max(1, Math.round(w * k)), Math.max(1, Math.round(h * k)));
                decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
            });
        } catch (IOException e) {
            return false; // not a picture, or cut short
        }
        boolean ok = save(bmp, name);
        bmp.recycle();
        return ok;
    }

    /** Written aside then renamed: a photo cut short by a power loss never shows. */
    private boolean save(Bitmap bmp, String name) {
        //noinspection ResultOfMethodCallIgnored
        dir.mkdirs();
        File part = new File(dir, "incoming.part");
        boolean written;
        try (FileOutputStream out = new FileOutputStream(part)) {
            written = bmp.compress(Bitmap.CompressFormat.JPEG, 85, out);
        } catch (Exception e) {
            written = false;
        }
        if (written && part.renameTo(new File(dir, name))) return true;
        //noinspection ResultOfMethodCallIgnored
        part.delete();
        return false;
    }

    void deleteAll() {
        for (File f : list()) {
            //noinspection ResultOfMethodCallIgnored
            f.delete();
        }
    }
}
