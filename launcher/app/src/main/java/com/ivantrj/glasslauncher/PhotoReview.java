package com.ivantrj.glasslauncher;

import android.content.Context;
import android.graphics.Bitmap;
import android.os.Handler;
import android.view.KeyEvent;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.File;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;

/**
 * Browses the photos sent from the phone, newest first, to delete them one at a time:
 * Left and Right to move, OK to delete, OK again to confirm.
 */
final class PhotoReview implements Panel.Content {

    private final Context context;
    private final List<File> photos;
    private final ExecutorService io;
    private final Handler main;
    private final Runnable onDone;
    private ImageView image;
    private TextView caption;
    private int index;
    private boolean confirming;

    PhotoReview(Context context, PhotoStore store, ExecutorService io, Handler main, Runnable onDone) {
        this.context = context;
        this.io = io;
        this.main = main;
        this.onDone = onDone;
        photos = store.list();
        Collections.reverse(photos);
    }

    @Override
    public View view() {
        float density = context.getResources().getDisplayMetrics().density;
        LinearLayout box = PanelViews.column(context);
        image = new ImageView(context);
        image.setLayoutParams(new LinearLayout.LayoutParams(Math.round(640 * density), Math.round(360 * density)));
        image.setScaleType(ImageView.ScaleType.FIT_CENTER);
        caption = PanelViews.text(context, "", 17, PanelViews.WORDS);
        box.addView(image);
        box.addView(caption);
        show();
        return box;
    }

    private void show() {
        confirming = false;
        if (photos.isEmpty()) {
            image.setImageDrawable(null);
            caption.setText("Plus aucune photo envoyée du téléphone  ·  Retour pour terminer");
            return;
        }
        caption.setText((index + 1) + " / " + photos.size() + "  ·  ◀ ▶ parcourir  ·  OK supprimer  ·  Retour terminer");
        File file = photos.get(index);
        int width = image.getLayoutParams().width;
        io.execute(() -> {
            Bitmap bmp = Wallpaper.decode(file.getAbsolutePath(), width);
            // A held arrow moves on before the picture is ready: only the current one is drawn
            main.post(() -> { if (index < photos.size() && photos.get(index) == file) image.setImageBitmap(bmp); });
        });
    }

    @Override
    public boolean onKey(int key) {
        boolean ok = key == KeyEvent.KEYCODE_DPAD_CENTER || key == KeyEvent.KEYCODE_ENTER;
        if (photos.isEmpty()) return false;
        if (confirming) {
            if (ok) delete();
            else show();
            return true;
        }
        if (ok) {
            confirming = true;
            caption.setText("Supprimer cette photo de la TV ?  ·  OK confirmer  ·  Retour annuler");
        } else if (key == KeyEvent.KEYCODE_DPAD_LEFT || key == KeyEvent.KEYCODE_DPAD_RIGHT) {
            int step = key == KeyEvent.KEYCODE_DPAD_RIGHT ? 1 : photos.size() - 1;
            index = (index + step) % photos.size();
            show();
        } else {
            return key == KeyEvent.KEYCODE_DPAD_UP || key == KeyEvent.KEYCODE_DPAD_DOWN;
        }
        return true;
    }

    private void delete() {
        //noinspection ResultOfMethodCallIgnored
        photos.remove(index).delete();
        if (index >= photos.size()) index = 0;
        show();
    }

    @Override
    public void onClosed() { onDone.run(); }
}
