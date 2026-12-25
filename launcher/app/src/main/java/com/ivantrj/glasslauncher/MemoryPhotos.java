package com.ivantrj.glasslauncher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.ImageDecoder;
import android.graphics.Rect;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Picks photos at random for the games, from the phone and the album, as squares. */
final class MemoryPhotos {

    static List<File> files(Context c) {
        List<File> out = new PhotoStore(c.getFilesDir(), PhotoStore.PHONE).list();
        out.addAll(new PhotoStore(c.getFilesDir(), PhotoStore.ALBUM).list());
        return out;
    }

    /** Off the main thread. Fewer than asked when files are damaged. */
    static List<Bitmap> load(Context c, int wanted, int side) {
        List<File> files = files(c);
        Collections.shuffle(files);
        List<Bitmap> out = new ArrayList<>();
        for (File f : files) {
            if (out.size() == wanted || Thread.currentThread().isInterrupted()) break;
            try {
                out.add(square(f, side));
            } catch (IOException ignored) { // removed or unreadable: take another
            }
        }
        return out;
    }

    /** The middle of the picture, a little higher when it is upright: that is where faces are. */
    private static Bitmap square(File f, int side) throws IOException {
        return ImageDecoder.decodeBitmap(ImageDecoder.createSource(f), (decoder, info, src) -> {
            int w = info.getSize().getWidth(), h = info.getSize().getHeight();
            float k = side / (float) Math.min(w, h);
            int tw = Math.max(side, Math.round(w * k)), th = Math.max(side, Math.round(h * k));
            decoder.setTargetSize(tw, th);
            int left = (tw - side) / 2, top = Math.round((th - side) * .35f);
            decoder.setCrop(new Rect(left, top, left + side, top + side));
        });
    }

    private MemoryPhotos() {}
}
