package com.ivantrj.glasslauncher;

import android.content.Context;
import android.graphics.Canvas;
import android.view.KeyEvent;
import android.view.View;

import java.util.function.Consumer;

/** The keyboard of the remote, over the home screen. */
final class NamePanel implements Panel.Content {

    private static final float LEFT = 370, TOP = 120, WIDE = 1180, HIGH = 850; // where NameEntry draws itself

    private final Context context;
    private final Look look;
    private final NameEntry entry;
    private View view;

    NamePanel(Context context, String title, int longest, Consumer<String> done, Runnable cancel) {
        this.context = context;
        look = new Look(context);
        entry = new NameEntry(title, longest, "", done, cancel);
    }

    @Override
    public View view() {
        float k = context.getResources().getDisplayMetrics().widthPixels / (float) Look.W;
        return view = new View(context) {
            @Override protected void onMeasure(int w, int h) { setMeasuredDimension(Math.round(WIDE * k), Math.round(HIGH * k)); }

            @Override
            protected void onDraw(Canvas c) {
                c.scale(k, k);
                c.translate(-LEFT, -TOP);
                entry.draw(look, c);
            }
        };
    }

    @Override
    public boolean onKey(int key) {
        boolean ok = key == KeyEvent.KEYCODE_ENTER || key == KeyEvent.KEYCODE_NUMPAD_ENTER;
        if (key == KeyEvent.KEYCODE_BACK) return false;
        entry.onKey(ok ? KeyEvent.KEYCODE_DPAD_CENTER : key);
        view.invalidate();
        return true;
    }
}
