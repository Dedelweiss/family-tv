package com.ivantrj.glasslauncher;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.KeyEvent;

import java.util.List;

/** The rules of a game over its screen, a page at a time: words on the left, cards or pieces on the right. */
final class RulesSheet {

    private static final float X = 96, TOP = 262, W = 1700, H = 610, PAD = 54, SIDE = 1130, SIDE_W = 620, FIRST = TOP + 178, ROOM = H - 218;

    private final Look look;
    private final String game, art;
    private final List<Rules.Page> pages;
    private final Runnable close;
    private final CardPainter cards;
    private final float[] rise;
    private int at;
    private float shown = 1; // 0 when a page has just been turned

    RulesSheet(Look look, String game, String art, List<Rules.Page> pages, Runnable close) {
        this.look = look;
        this.game = game;
        this.art = art;
        this.pages = pages;
        this.close = close;
        cards = new CardPainter(look);
        rise = new float[pages.size()];
        rise[0] = 1;
    }

    boolean moving() { return shown < 1 || rise[at] < 1; }

    void onKey(int key) {
        int before = at;
        if (key == KeyEvent.KEYCODE_BACK || key == KeyEvent.KEYCODE_MENU || key == KeyEvent.KEYCODE_DPAD_CENTER && at == pages.size() - 1) {
            Sounds.play("ok");
            close.run();
            return;
        }
        if (key == KeyEvent.KEYCODE_DPAD_LEFT) at = Math.max(0, at - 1);
        else if (key == KeyEvent.KEYCODE_DPAD_RIGHT || key == KeyEvent.KEYCODE_DPAD_CENTER) at = Math.min(pages.size() - 1, at + 1);
        if (at == before) return;
        Sounds.play("tick");
        shown = 0;
    }

    // ---------------------------------------------------------------- drawing

    void paint(Canvas c, float dt) {
        shown = GameScreen.ease(shown, 1, dt, 90);
        look.rect(c, 0, 0, Look.W, Look.H, Look.alpha(Look.INK, .5f));
        look.title(c, game, X, 176, 128, Look.CREAM, Paint.Align.LEFT);
        look.shadow(c, X, TOP + H, W, 40);
        look.block(c, X, TOP, W, H, 28, Look.SLAB);
        c.save();
        c.clipRect(X, TOP, X + W, TOP + H);
        c.translate((1 - shown) * 46, 0); // the page slides in
        page(c, pages.get(at));
        c.restore();
        tabs(c, dt);
        look.say(c, (at < pages.size() - 1 ? "Gauche et droite pour changer de page. " : "") + "Retour pour fermer.", X, 1052, 32, Look.CREAM, Paint.Align.LEFT);
    }

    private void tabs(Canvas c, float dt) {
        int n = pages.size();
        float w = Math.min(330, (W - 20 * (n - 1)) / n);
        for (int i = 0; i < n; i++) {
            rise[i] = GameScreen.ease(rise[i], i == at ? 1 : 0, dt, 75);
            int face = Look.mix(Look.SLAB, Look.PLAYERS[1], rise[i]);
            float x = X + i * (w + 20), y = 926 - 12 * rise[i];
            look.block(c, x, y, w, 1000 - y, 14, face);
            look.titleFit(c, pages.get(i).title, x + 18, y + 49, 34, w - 36, Look.readableOn(face), Paint.Align.LEFT);
        }
    }

    private void page(Canvas c, Rules.Page p) {
        look.title(c, p.title, X + PAD, TOP + 102, 76, Look.PLAYERS[1], Paint.Align.LEFT);
        float room = W - 2 * PAD - look.titleWidth(p.title, 76) - 50;
        if (!p.note.isEmpty()) look.say(c, p.note, X + W - PAD, TOP + 98, Math.min(34, 34 * room / look.sayWidth(p.note, 34)), Look.CREAM, Paint.Align.RIGHT);
        if (p.lines.isEmpty()) {
            list(c, p.figures);
            return;
        }
        words(c, p.lines);
        if (p.figures.isEmpty()) emblem(c, art, "");
        else if (p.figures.size() == 1 && !p.figures.get(0).piece.isEmpty()) emblem(c, p.figures.get(0).piece, p.figures.get(0).text);
        else beside(c, p.figures);
    }

    /** As large as the page allows. */
    private void words(Canvas c, List<String> lines) {
        float size = 40, width = SIDE - X - PAD - 80;
        while (size > 28 && height(lines, size, width) > ROOM + size) size--;
        float y = FIRST;
        for (String l : lines) {
            for (String row : look.wrap(l, size, width)) {
                look.say(c, row, X + PAD, y, size, Look.CREAM, Paint.Align.LEFT);
                y += size * 1.28f;
            }
            y += size * .5f;
        }
    }

    private float height(List<String> lines, float size, float width) {
        float h = 0;
        for (String l : lines) h += look.wrap(l, size, width).size() * size * 1.28f + size * .5f;
        return h;
    }

    private void emblem(Canvas c, String piece, String text) {
        float x = SIDE + SIDE_W / 2, floor = TOP + H - (text.isEmpty() ? 80 : 130);
        look.footing(c, x, floor, 360);
        look.piece(c, piece, x, floor, 360);
        look.say(c, text, x, TOP + H - 58, 34, Look.CREAM, Paint.Align.CENTER);
    }

    /** Right of the words, one under the other. */
    private void beside(Canvas c, List<Rules.Figure> figures) {
        float step = Math.min(196, (H - 90) / figures.size()), y = TOP + 52 + (H - 90 - step * figures.size()) / 2;
        for (Rules.Figure f : figures) {
            if (f.cards.length > 1) row(c, f, y, step);
            else label(c, f, SIDE, y, SIDE_W, step, f.piece.isEmpty() ? 120 : 190);
            y += step;
        }
    }

    /** Cards side by side, what they show written above, and their worth below. */
    private void row(Canvas c, Rules.Figure f, float y, float step) {
        look.say(c, look.cut(f.text, 28, SIDE_W), SIDE, y + 26, 28, Look.CREAM, Paint.Align.LEFT);
        float worth = f.under.length > 0 ? 34 : 0, size = Math.min((step - 62 - worth) / CardPainter.H, .62f), w = CardPainter.W * size, gap = Math.min(w + 12, (SIDE_W - w) / Math.max(1, f.cards.length - 1));
        for (int i = 0; i < f.cards.length; i++) {
            float x = SIDE + i * gap;
            cards.card(c, f.cards[i], x, y + 42, size, 1);
            if (i < f.under.length) look.title(c, f.under[i], x + w / 2, y + 42 + CardPainter.H * size + 32, 30, Look.PLAYERS[1], Paint.Align.CENTER);
        }
    }

    /** A whole page of keys, or of characters or hands on two columns. */
    private void list(Canvas c, List<Rules.Figure> figures) {
        boolean keys = !figures.get(0).key.isEmpty();
        int columns = keys ? 1 : 2, rows = (figures.size() + columns - 1) / columns;
        float w = (W - 2 * PAD) / columns, step = Math.min(120, (H - 150) / rows);
        for (int i = 0; i < figures.size(); i++) label(c, figures.get(i), X + PAD + i / rows * w, TOP + 128 + i % rows * step, w - 30, step, keys ? 250 : figures.get(i).cards.length > 1 ? 400 : 120);
    }

    /** A key, a piece or a card, and its words on its right. */
    private void label(Canvas c, Rules.Figure f, float x, float y, float w, float h, float left) {
        if (!f.key.isEmpty()) {
            float tall = Math.min(64, h - 22);
            look.block(c, x, y + (h - tall) / 2, left - 10, tall, 10, Look.CREAM);
            look.titleFit(c, f.key, x + (left - 10) / 2, y + h / 2 + 14, 40, left - 34, Look.INK, Paint.Align.CENTER);
        } else if (f.cards.length > 0) {
            float size = Math.min(.6f, (h - 16) / CardPainter.H), gap = Math.min(CardPainter.W * size + 8, (left - CardPainter.W * size) / Math.max(1, f.cards.length - 1));
            for (int i = 0; i < f.cards.length; i++) cards.card(c, f.cards[i], x + i * gap, y + 10, size, 1);
        } else {
            float size = f.piece.startsWith("ship") ? 190 : Math.min(h, left - 8); // a ship is long and low
            look.piece(c, f.piece, x + (left - 8) / 2, y + (h + size) / 2, size);
        }
        float size = f.key.isEmpty() ? 34 : 38, room = w - left - 24, name = f.name.isEmpty() ? 0 : 34;
        while (size > 24 && look.wrap(f.text, size, room).size() * size * 1.2f + name > h - 6) size--;
        List<String> rows = look.wrap(f.text, size, room);
        float top = y + (h - rows.size() * size * 1.2f - name) / 2;
        if (name > 0) look.title(c, f.name, x + left + 24, top + 27, 34, Look.PLAYERS[1], Paint.Align.LEFT);
        for (int i = 0; i < rows.size() && !f.text.isEmpty(); i++) look.say(c, rows.get(i), x + left + 24, top + name + size * (.92f + i * 1.2f), size, Look.CREAM, Paint.Align.LEFT);
    }
}
