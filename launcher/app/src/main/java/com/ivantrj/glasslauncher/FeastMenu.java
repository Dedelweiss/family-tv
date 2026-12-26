package com.ivantrj.glasslauncher;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Ambiance, Les fêtes: puts any decoration up for the day, or goes back to the calendar. */
final class FeastMenu {

    private static final int WIDE = 232, HIGH = 118;

    private final Context context;
    private final SharedPreferences prefs;
    private final SideMenu menu;
    private final Runnable changed;

    FeastMenu(Context context, SharedPreferences prefs, SideMenu menu, Runnable changed) {
        this.context = context;
        this.prefs = prefs;
        this.menu = menu;
        this.changed = changed;
    }

    void show() {
        LocalDate today = LocalDate.now();
        Feast tried = Feast.tried(prefs, today);
        List<SideMenu.Item> items = new ArrayList<>();
        Feast[] all = Feast.values();
        for (Feast f : all) items.add(new SideMenu.Item(f.name, true).picture(picture(f, f == tried), f == tried));
        items.get(0).under("Jusqu'à ce soir");
        items.get(3).under("");
        items.add(new SideMenu.Item("Suivre le calendrier", true).note(tried == null ? "oui" : "").under("Ensuite"));
        menu.show("Les décors", items, tried == null ? 0 : tried.ordinal(), i -> {
            Feast.attempt(prefs, i < all.length ? all[i] : null, today);
            menu.close();
            changed.run();
        });
    }

    private Bitmap picture(Feast f, boolean here) {
        Bitmap bmp = Bitmap.createBitmap(WIDE, HIGH, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        c.drawColor(here ? 0xFF86BD68 : 0xFF2C5A4C);
        try (InputStream in = context.getAssets().open("family/" + f.piece + ".webp")) {
            BitmapFactory.Options small = new BitmapFactory.Options();
            small.inSampleSize = 4;
            c.drawBitmap(BitmapFactory.decodeStream(in, null, small), null, new RectF(WIDE / 2f - 56, 4, WIDE / 2f + 56, 116), new Paint(Paint.FILTER_BITMAP_FLAG));
        } catch (IOException e) {
            throw new IllegalStateException(e); // shipped with the app
        }
        return bmp;
    }
}
