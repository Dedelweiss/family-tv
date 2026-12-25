package com.ivantrj.glasslauncher;

import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.os.Handler;
import android.view.View;
import android.widget.ImageView;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.function.Consumer;

/**
 * The household's photos behind the home screen: a new one every minute, or as often as chosen, with a slow
 * crossfade, each settling as it appears, then still: a zoom that never ends kept the stick redrawing everything.
 * Runs only while Glass is on screen, two bitmaps
 * at screen size in RGB_565 (about 4 MB each) at most.
 */
final class PhotoBackground {

    private static final long FADE_MS = 2500;

    private final ImageView[] views;
    private PhotoStore[] stores = {};
    private final ExecutorService io;
    private final Handler main;
    private final Consumer<File> onShown;
    private final Runnable next = this::showNext;
    private List<File> queue = Collections.emptyList();
    private int index = -1, front;
    private boolean running;
    private long showMs = 60_000;

    /** {@code shown} gets each photo as it appears, and null when they stop. */
    PhotoBackground(ImageView a, ImageView b, ExecutorService io, Handler main, Consumer<File> shown) {
        onShown = shown;
        views = new ImageView[] {a, b};
        this.io = io;
        this.main = main;
        for (ImageView v : views) v.setColorFilter(Color.argb(50, 0, 0, 0), PorterDuff.Mode.SRC_ATOP);
    }

    /** False when there is no photo to show in these stores. */
    boolean start(PhotoStore... from) {
        stores = from;
        reload();
        if (queue.isEmpty()) return false;
        running = true;
        showNext();
        return true;
    }

    /** Photos were added or removed: the next ones come from the new list, without a jump. */
    void reload() {
        List<File> all = new ArrayList<>();
        for (PhotoStore s : stores) all.addAll(s.list());
        Collections.shuffle(all);
        queue = all;
    }

    /** How long each photo stays; the one on screen starts its time again. */
    void every(int seconds) {
        showMs = seconds * 1000L;
        if (!running) return;
        main.removeCallbacks(next);
        main.postDelayed(next, showMs);
    }

    boolean running() { return running; }

    void stop() {
        running = false;
        onShown.accept(null);
        main.removeCallbacks(next);
        for (ImageView v : views) {
            v.animate().cancel();
            v.setImageDrawable(null);
            v.setVisibility(View.GONE);
        }
    }

    private void showNext() {
        if (!running || queue.isEmpty()) return;
        index = (index + 1) % queue.size();
        File file = queue.get(index);
        String path = file.getAbsolutePath();
        int screenW = views[0].getResources().getDisplayMetrics().widthPixels;
        io.execute(() -> {
            Bitmap bmp = Wallpaper.decode(path, screenW);
            main.post(() -> crossfade(bmp, file));
        });
    }

    private void crossfade(Bitmap bmp, File file) {
        if (!running) return;
        ImageView back = views[1 - front], shown = views[front];
        if (bmp != null) {
            onShown.accept(file);
            back.setImageBitmap(bmp);
            back.setAlpha(0f);
            back.setScaleX(1.05f);
            back.setScaleY(1.05f);
            back.setVisibility(View.VISIBLE);
            back.bringToFront();
            back.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(FADE_MS).withLayer().start();
            main.postDelayed(() -> { if (running && shown != views[front]) shown.setImageDrawable(null); }, FADE_MS + 100);
            front = 1 - front;
        }
        main.removeCallbacks(next); // stopped and restarted meanwhile: never two slideshows
        main.postDelayed(next, showMs);
    }
}
