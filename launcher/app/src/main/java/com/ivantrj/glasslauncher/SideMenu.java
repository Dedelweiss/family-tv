package com.ivantrj.glasslauncher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.KeyEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

import static com.ivantrj.glasslauncher.Motion.TRAVEL;

/**
 * The one menu of the home screen: a wall that slides in from the right, with headings,
 * rows and pictures to choose from. Up and Down to move, OK to choose, Back closes it.
 */
public final class SideMenu extends View {

    interface Listener { void onChoose(int index); }

    static final class Item {
        final String label;
        final boolean enabled; // false = a row that only informs
        private String heading, note = "";
        private Bitmap picture;
        private boolean current;

        Item(String label, boolean enabled) {
            this.label = label;
            this.enabled = enabled;
        }

        /** Written above this row. */
        Item under(String title) {
            heading = title;
            return this;
        }

        /** The present value, on the right of the row. */
        Item note(String value) {
            note = value;
            return this;
        }

        /** A picture instead of a row; neighbours with a picture share a line. */
        Item picture(Bitmap bmp, boolean isCurrent) {
            picture = bmp;
            current = isCurrent;
            return this;
        }
    }

    private static final int INK = 0xFF0A211B, CREAM = 0xFFFFE9C4, DIM = 0xFFA9C0B0, OFF = 0xFF7F9A8D;
    private static final float LEFT = 1052, X = 1112, WIDTH = 712, ROW = 64, CARD = 176, HEADING = 58;

    private Look look;
    private final Motion motion = new Motion(stage -> invalidate());
    private final Motion.Value in = motion.value(0, false), mark = motion.value(0, false), scroll = motion.value(0, false);
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Path edge = new Path();
    private final RectF box = new RectF();
    private String title = "";
    private List<Item> items = new ArrayList<>();
    private float[] tops = new float[0];
    private Listener listener;
    private int selected;
    private boolean open;
    private Runnable closed;

    public SideMenu(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    void attach(Look l) { look = l; }

    boolean isOpen() { return open; }

    void show(String heading, List<Item> rows, int index, Listener l) {
        title = heading;
        items = rows;
        listener = l;
        selected = -1;
        for (int i = 0; i < rows.size() && selected < index; i++) if (rows.get(i).enabled && (selected < 0 || i <= index)) selected = i;
        layOut();
        open = true;
        if (selected >= 0) mark.set(tops[selected]);
        scroll.set(wantedScroll());
        in.go(1, 440, TRAVEL);
        motion.wake();
    }

    /** Once, when nothing else has been opened in its place. */
    void whenClosed(Runnable then) { closed = then; }

    void close() {
        open = false;
        in.go(0, 260, TRAVEL);
        Runnable then = closed;
        closed = null;
        if (then != null) post(() -> { if (!open) then.run(); }); // a choice may have opened the next menu
    }

    // ---------------------------------------------------------------- geometry

    private void layOut() {
        tops = new float[items.size()];
        float y = 156;
        for (int i = 0; i < items.size(); i++) {
            Item it = items.get(i);
            if (it.heading != null && !it.heading.isEmpty()) y += HEADING;
            tops[i] = y;
            boolean sharesLine = it.picture != null && i + 1 < items.size() && items.get(i + 1).picture != null && items.get(i + 1).heading == null;
            if (!sharesLine) y += it.picture != null ? CARD + 14 : ROW;
        }
    }

    private float wantedScroll() {
        if (selected < 0 || tops.length == 0) return 0;
        float end = tops[tops.length - 1] + (items.get(items.size() - 1).picture != null ? CARD : ROW), most = Math.max(0, end - 1026);
        return Math.max(0, Math.min(most, tops[selected] - 620));
    }

    private int column(int i) {
        int n = 0;
        while (i > 0 && items.get(i - 1).picture != null && tops[i - 1] == tops[i]) {
            i--;
            n++;
        }
        return n;
    }

    // ---------------------------------------------------------------- drawing

    @Override
    protected void onDraw(Canvas c) {
        if (look == null || in.v < .005f) return;
        c.scale(getWidth() / 1920f, getHeight() / 1080f);
        look.rect(c, 0, 0, 1920, 1080, Look.alpha(INK, .45f * in.v));
        c.translate((1 - in.v) * 930, 0);
        edge.rewind();
        edge.moveTo(LEFT, 0);
        edge.lineTo(LEFT - 46, 43);
        edge.lineTo(LEFT - 46, 1041);
        edge.lineTo(LEFT, 1080);
        edge.close();
        paint.setColor(0xFFEF4A26);
        c.drawPath(edge, paint);
        look.rect(c, LEFT, 0, 1920 - LEFT, 1080, INK);
        c.save();
        c.clipRect(LEFT, 0, 1920, 1080);
        c.translate(0, -scroll.v);
        look.titleFit(c, title, X, 118, 62, WIDTH, CREAM, Paint.Align.LEFT);
        if (selected >= 0 && items.get(selected).picture == null) look.rect(c, X - 22, mark.v, WIDTH + 44, ROW, CREAM);
        for (int i = 0; i < items.size(); i++) item(c, items.get(i), i);
        c.restore();
    }

    private void item(Canvas c, Item it, int i) {
        if (it.heading != null) look.say(c, it.heading, X, tops[i] - 16, 28, DIM, Paint.Align.LEFT);
        boolean on = i == selected;
        if (it.picture != null) {
            card(c, it, X + column(i) * 246, tops[i], on);
            return;
        }
        int words = !it.enabled ? OFF : on ? INK : CREAM;
        String note = look.cut(it.note, 30, Math.max(WIDTH * .3f, WIDTH - look.sayWidth(it.label, 34) - 24));
        float noteWide = note.isEmpty() ? 0 : look.sayWidth(note, 30) + 24;
        look.say(c, look.cut(it.label, 34, WIDTH - noteWide), X, tops[i] + 44, 34, words, Paint.Align.LEFT);
        look.say(c, note, X + WIDTH, tops[i] + 44, 30, on ? 0xFF3A5A4C : DIM, Paint.Align.RIGHT);
    }

    private void card(Canvas c, Item it, float x, float y, boolean on) {
        if (on) look.rect(c, x - 10, y - 10, 240, CARD + 12, CREAM);
        box.set(x, y, x + 220, y + 112);
        paint.setColor(0xFF000000);
        c.drawBitmap(it.picture, null, box, paint);
        if (it.current) look.rect(c, x, y + 102, 220, 10, 0xFFEF4A26);
        look.say(c, look.cut(it.label, 28, 222), x, y + 156, 28, on ? INK : CREAM, Paint.Align.LEFT);
    }

    // ---------------------------------------------------------------- keys

    void onKey(int key) {
        switch (key) {
            case KeyEvent.KEYCODE_DPAD_UP: step(-1); break;
            case KeyEvent.KEYCODE_DPAD_DOWN: step(1); break;
            case KeyEvent.KEYCODE_DPAD_LEFT: side(-1); break;
            case KeyEvent.KEYCODE_DPAD_RIGHT: side(1); break;
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_NUMPAD_ENTER:
            case KeyEvent.KEYCODE_BUTTON_A:
                if (selected < 0) break;
                close(); // a choice that leads to another menu opens it again at once
                listener.onChoose(selected);
                break;
            default: close(); // Back, Menu
        }
    }

    private void step(int d) {
        int i = selected;
        if (i < 0) return;
        float line = tops[i];
        while (i >= 0 && i < items.size() && (tops[i] == line || !items.get(i).enabled)) i += d;
        // Going up into a line of pictures lands on its first one
        while (d < 0 && i > 0 && tops[i - 1] == tops[i] && items.get(i - 1).enabled) i--;
        if (i >= 0 && i < items.size()) select(i);
    }

    private void side(int d) {
        int i = selected + d;
        if (selected >= 0 && i >= 0 && i < items.size() && tops[i] == tops[selected] && items.get(i).enabled) select(i);
    }

    private void select(int i) {
        boolean jump = items.get(selected).picture != null;
        selected = i;
        if (jump) mark.set(tops[i]); else mark.go(tops[i], 160, Motion.SETTLE);
        scroll.go(wantedScroll(), 260, TRAVEL);
        motion.wake();
    }
}
