package com.ivantrj.glasslauncher;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.KeyEvent;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.Arrays;
import java.util.List;
import java.util.function.IntConsumer;

/** A question: a title, a text and its answers. Over the dimmed game, or inside a board. */
final class Choices {

    private static final int SHOWN = 5; // a longer list scrolls

    private final String title, line;
    private final String[] labels;
    private final Runnable[] actions;
    private int index;

    private static int count;
    final int id = ++count;    // a late tap on a phone must not answer the next question
    int player = -1;           // whose question it is; -1 for anyone with the remote
    IntConsumer sideways;      // Left and Right, when they change something

    Choices(String title, String line, String[] labels, Runnable... actions) {
        this.title = title;
        this.line = line;
        this.labels = labels;
        this.actions = actions;
    }

    void onKey(int key) {
        int before = index;
        if (key == KeyEvent.KEYCODE_DPAD_UP) index = Math.max(0, index - 1);
        else if (key == KeyEvent.KEYCODE_DPAD_DOWN) index = Math.min(labels.length - 1, index + 1);
        else if (key == KeyEvent.KEYCODE_DPAD_LEFT && sideways != null) sideways.accept(-1);
        else if (key == KeyEvent.KEYCODE_DPAD_RIGHT && sideways != null) sideways.accept(1);
        else if (key == KeyEvent.KEYCODE_DPAD_CENTER) pick(index);
        if (index != before) Sounds.play("tick");
    }

    /** With the remote, or from a phone. */
    void pick(int i) {
        if (i < 0 || i >= actions.length) return;
        Sounds.play("ok");
        actions[i].run();
    }

    Choices by(int player) {
        this.player = player;
        return this;
    }

    JSONObject forPhone() throws JSONException {
        return new JSONObject().put("v", "choice").put("id", id).put("title", title).put("line", line)
                .put("labels", new JSONArray(Arrays.asList(labels))).put("sides", sideways != null);
    }

    void draw(Look look, Canvas c) {
        look.rect(c, 0, 0, Look.W, Look.H, Look.alpha(Look.INK, .62f));
        drawBox(look, c, (Look.W - 860) / 2f, Look.H / 2f, 860, 76, 34, 104);
    }

    /** Smaller, over a board that stays visible; {@code middle} is the height of its centre. */
    void drawInside(Look look, Canvas c, float x, float middle, float w) {
        drawBox(look, c, x, middle, w, 54, 32, 74);
    }

    private void drawBox(Look look, Canvas c, float x, float middle, float w, float big, float small, float row) {
        float pad = big * .74f, lineHeight = small * 1.32f;
        List<String> text = look.wrap(line, small, w - 2 * pad);
        int rows = Math.min(SHOWN, labels.length), from = Math.max(0, Math.min(index - 2, labels.length - rows));
        float head = pad * .7f + big + text.size() * lineHeight + big * .45f;
        float h = head + rows * row + pad * .6f, y = middle - h / 2;
        look.block(c, x, y, w, h, 26, Look.SLAB);
        look.titleFit(c, title, x + pad, y + pad * .7f + big * .8f, big, w - 2 * pad, Look.CREAM, Paint.Align.LEFT);
        for (int i = 0; i < text.size(); i++) {
            look.say(c, text.get(i), x + pad, y + pad * .7f + big + (i + 1) * lineHeight, small, Look.CREAM, Paint.Align.LEFT);
        }
        for (int i = 0; i < rows; i++) {
            float top = y + head + i * row;
            boolean on = from + i == index;
            if (on) look.rect(c, x + pad * .55f, top, w - pad * 1.1f, row * .9f, Look.CREAM);
            look.titleFit(c, labels[from + i], x + pad, top + row * .61f, row * .43f, w - 2 * pad, on ? Look.INK : Look.CREAM, Paint.Align.LEFT);
        }
        if (from + rows < labels.length) look.rect(c, x + w / 2 - 40, y + h - 14, 80, 5, Look.CREAM); // more below
        if (from > 0) look.rect(c, x + w / 2 - 40, y + head - 14, 80, 5, Look.CREAM);
    }
}
