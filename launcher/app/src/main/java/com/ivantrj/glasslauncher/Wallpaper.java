package com.ivantrj.glasslauncher;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.os.Handler;
import android.view.View;
import android.widget.ImageView;

import java.io.File;
import java.util.concurrent.ExecutorService;

/** Optional wallpaper: wallpaper.jpg or wallpaper.png in the app's files dir (see configure.sh). */
final class Wallpaper {

    private final ImageView view;
    private final File dir;
    private final ExecutorService io;
    private final Handler main;
    private long stamp = -1;

    Wallpaper(ImageView view, File dir, ExecutorService io, Handler main) {
        this.view = view;
        this.dir = dir;
        this.io = io;
        this.main = main;
    }

    void forceReload() {
        stamp = -1;
        load();
    }

    /** wallpaper.jpg or wallpaper.png, or null. */
    private File file() {
        for (String name : new String[] {"wallpaper.jpg", "wallpaper.png"}) {
            File f = new File(dir, name);
            if (f.isFile()) return f;
        }
        return null;
    }

    boolean present() { return file() != null; }

    void load() {
        File file = file();
        long newStamp = file == null ? 0 : file.lastModified() + file.length();
        if (newStamp == stamp) return;
        stamp = newStamp;
        if (file == null) {
            view.setImageDrawable(null);
            view.setVisibility(View.GONE);
            return;
        }
        String path = file.getAbsolutePath();
        int screenW = view.getResources().getDisplayMetrics().widthPixels;
        io.execute(() -> {
            Bitmap bmp = decode(path, screenW);
            main.post(() -> {
                view.setImageBitmap(bmp);
                view.setColorFilter(Color.argb(110, 0, 0, 0), PorterDuff.Mode.SRC_ATOP);
                view.setVisibility(bmp == null ? View.GONE : View.VISIBLE);
            });
        });
    }

    /** Decodes at roughly screen width, in RGB_565: half the memory, fine for a dimmed photo. */
    static Bitmap decode(String path, int screenW) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(path, o);
        o.inSampleSize = 1;
        while (o.outWidth / (o.inSampleSize * 2) >= screenW) o.inSampleSize *= 2;
        o.inJustDecodeBounds = false;
        o.inPreferredConfig = Bitmap.Config.RGB_565;
        return BitmapFactory.decodeFile(path, o);
    }
}
