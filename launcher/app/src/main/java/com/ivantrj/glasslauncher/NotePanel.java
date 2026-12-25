package com.ivantrj.glasslauncher;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.KeyEvent;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** "Derniers mots": the signs of the last notes in a row, the newest first. OK puts one back on the home screen. */
final class NotePanel implements Panel.Content {

    private static final int WIDE = 940, HIGH = 380; // of the 1920 of the screen
    private static final float LARGE = 1.5f, STEP = 660;

    private final Context context;
    private final File dir;
    private final Look look;
    private final Consumer<FamilyNote> putBack;
    private final Runnable close;
    private final List<NoteSheet> sheets = new ArrayList<>();
    private Row row;
    private TextView title, help;
    private int index;
    private boolean confirming;

    NotePanel(Context context, Consumer<FamilyNote> putBack, Runnable close) {
        this.context = context;
        dir = context.getFilesDir();
        look = new Look(context);
        this.putBack = putBack;
        this.close = close;
        for (FamilyNote n : NoteBook.all(dir)) sheets.add(new NoteSheet(n));
    }

    @Override
    public View view() {
        LinearLayout box = PanelViews.column(context);
        title = PanelViews.text(context, "", 24, PanelViews.WORDS);
        help = PanelViews.text(context, "", 16, PanelViews.QUIET);
        row = new Row(context);
        box.addView(title);
        box.addView(row, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)); // not the width of the words
        box.addView(help);
        say();
        return box;
    }

    private void say() {
        if (sheets.isEmpty()) {
            title.setText("Derniers mots");
            help.setText("Il n'y en a plus. Retour pour fermer.");
            return;
        }
        title.setText(sheets.get(index).signature() + "   " + (index + 1) + " / " + sheets.size());
        help.setText(confirming ? "Supprimer ce mot pour de bon ?   OK : oui   Retour : non" : "◀ ▶ parcourir   OK : le remettre sur le panneau   Bas : le supprimer");
    }

    @Override
    public boolean onKey(int key) {
        boolean ok = key == KeyEvent.KEYCODE_DPAD_CENTER || key == KeyEvent.KEYCODE_ENTER;
        if (sheets.isEmpty()) return false;
        if (confirming) {
            confirming = false;
            if (ok) {
                NoteBook.remove(dir, sheets.remove(index).note);
                index = Math.min(index, Math.max(0, sheets.size() - 1));
                row.jump();
            }
            say();
            return true;
        }
        if (ok) {
            close.run();
            putBack.accept(sheets.get(index).note);
        } else if (key == KeyEvent.KEYCODE_DPAD_LEFT || key == KeyEvent.KEYCODE_DPAD_RIGHT) {
            int to = Math.max(0, Math.min(sheets.size() - 1, index + (key == KeyEvent.KEYCODE_DPAD_RIGHT ? 1 : -1)));
            if (to != index) {
                index = to;
                row.glide();
                say();
            }
        } else if (key == KeyEvent.KEYCODE_DPAD_DOWN) {
            confirming = true;
            say();
        } else {
            return key == KeyEvent.KEYCODE_DPAD_UP;
        }
        return true;
    }

    /** The chosen sheet in the middle, its neighbours on both sides, further and darker. */
    private final class Row extends View {
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float at;
        private ValueAnimator move;

        Row(Context context) { super(context); }

        void glide() {
            if (move != null) move.cancel();
            move = ValueAnimator.ofFloat(at, index).setDuration(320);
            move.setInterpolator(Motion.OUT);
            move.addUpdateListener(a -> {
                at = (float) a.getAnimatedValue();
                invalidate();
            });
            move.start();
        }

        void jump() {
            if (move != null) move.cancel();
            at = index;
            invalidate();
        }

        @Override
        protected void onMeasure(int w, int h) {
            float k = getResources().getDisplayMetrics().widthPixels / 1920f;
            setMeasuredDimension(Math.round(WIDE * k), Math.round(HIGH * k));
        }

        @Override
        protected void onDraw(Canvas c) {
            c.scale(getWidth() / (float) WIDE, getHeight() / (float) HIGH);
            c.clipRect(0, 0, WIDE, HIGH);
            for (int i = 0; i < sheets.size(); i++) {
                float far = i - at, away = Math.min(1, Math.abs(far));
                if (Math.abs(far) < 1.6f) sheet(c, sheets.get(i), WIDE / 2f + far * STEP * (1 - .12f * away), LARGE * (1 - .3f * away), away, i);
            }
        }

        private void sheet(Canvas c, NoteSheet s, float middle, float size, float away, int i) {
            float w = NotePaper.W, h = NotePaper.H;
            c.save();
            c.translate(middle, HIGH / 2f - 24);
            c.scale(size, size);
            c.rotate(((i & 1) == 0 ? -1.4f : 1.1f) * (.4f + away));
            fill.setColor(0xFF061512);
            c.drawRect(-w / 2 + 70, h / 2 - 4, -w / 2 + 82, h, fill);
            c.drawRect(w / 2 - 82, h / 2 - 4, w / 2 - 70, h, fill);
            fill.setColor(0xFF9C8A68);
            c.drawRect(-w / 2 + 7, -h / 2 + 7, w / 2 + 7, h / 2 + 7, fill);
            fill.setColor(0xFFFFF3D9);
            c.drawRect(-w / 2, -h / 2, w / 2, h / 2, fill);
            c.clipRect(-w / 2, -h / 2, w / 2, h / 2);
            s.draw(c, -w / 2, -h / 2, 1);
            fill.setColor(Look.alpha(0xFF0A211B, .62f * away));
            c.drawRect(-w / 2, -h / 2, w / 2, h / 2, fill);
            c.restore();
        }
    }
}
