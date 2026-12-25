package com.ivantrj.glasslauncher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.KeyEvent;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Solitaire, alone or racing the TV, which plays the very same deal at its own pace. */
final class SolitaireScreen extends SoloScreen {

    static final String[] RIVALS = {"Sans", "Facile", "Moyen", "Fort"};
    private static final int[] PACE = {0, 5200, 3800, 2600};
    private static final float[] SLIPS = {0, 45, 12, 0};
    private static final float X = 96, STEP = 184, TOP = 96, TABLE = 350, BOTTOM = 1030;
    private static final int STOCK = 12; // where the cursor may be: columns 0-6, waste 7, homes 8-11, stock

    private final int each, rival;
    private final CardPainter cards;
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final float[] px = new float[52], py = new float[52];
    private final List<Solitaire> past = new ArrayList<>();
    private Solitaire s;               // null while dealing
    private Solitaire bot;
    private SolitaireBot mind;
    private List<int[]> solution;      // what the strong rival follows
    private int botMoves, dealt;
    private boolean botStuck, botDone, moved;
    private long botAt, homeAt;
    private int at = STOCK, depth = 1; // the cursor, and how many cards it holds in a column
    private int from = -1;             // where the cards in hand come from
    private List<Integer> places = new ArrayList<>();
    private String word = "";

    SolitaireScreen(Context context, Look look, Host host, Party party, int each, int rival, Runnable settings) {
        super(context, look, host, party, "Solitaire", settings);
        this.each = each;
        this.rival = rival;
        cards = new CardPainter(look);
        setHour(1);
        again();
    }

    @Override
    void again() {
        s = null;
        int now = ++dealt;
        restartClock();
        io.execute(() -> {
            SolitaireBot.Deal d = SolitaireBot.winnable(new Random(), each, 2500);
            post(() -> { if (now == dealt) begin(d); });
        });
    }

    private void begin(SolitaireBot.Deal d) {
        s = new Solitaire(d.table);
        bot = rival > 0 ? new Solitaire(d.table) : null;
        mind = new SolitaireBot(new Random(), SLIPS[rival]);
        solution = rival == 3 ? d.solution : new ArrayList<>();
        botMoves = 0;
        botStuck = botDone = false;
        past.clear();
        at = STOCK;
        from = -1;
        word = "";
        Arrays.fill(px, X + 6 * STEP);
        Arrays.fill(py, TOP);
        restartClock();
        botAt = android.os.SystemClock.uptimeMillis() + 4000;
    }

    // ---------------------------------------------------------------- the race

    private void race(long now) {
        if (bot == null || botStuck || botDone || now < botAt) return;
        botAt = now + PACE[rival];
        int[] m = botMoves < solution.size() ? solution.get(botMoves) : mind.next(bot);
        botMoves++;
        if (m == null) botStuck = true;
        else SolitaireBot.play(bot, m);
        if (!bot.won()) return;
        botDone = true;
        over("La télé a fini", "Vous aviez rangé " + s.homeCount() + " cartes sur 52.", new String[] {"Finir quand même", "Rejouer", "Quitter"}, this::resume, this::again, host::openMenu);
    }

    private void finish() {
        int t = seconds(), points = 520 + 480 + Math.max(0, 1200 - t) / 2;
        String stand = host.scores().record("solitaire", each == 1 ? 1 : 2, party, points);
        String race = bot == null ? "" : botDone ? " La télé avait fini avant." : " La télé en était à " + bot.homeCount() + " cartes.";
        over(bot != null && !botDone ? "Vous battez la télé" : "Réussi", "En " + clock(t) + ", " + points + " points." + race + stand);
    }

    @Override
    Runnable undo() { return past.isEmpty() ? null : this::takeBack; }

    private void takeBack() {
        if (past.isEmpty()) return;
        s = past.remove(past.size() - 1);
        from = -1;
        depth = 1;
    }

    private void remember() {
        past.add(new Solitaire(s));
        if (past.size() > 300) past.remove(0);
    }

    // ---------------------------------------------------------------- keys

    @Override
    void press(int key, boolean repeat) {
        if (s == null) return;
        word = "";
        if (from >= 0) hand(key, repeat);
        else if (key == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) { if (!repeat) takeBack(); }
        else if (key == KeyEvent.KEYCODE_DPAD_CENTER) { if (!repeat) pick(); }
        else if (at >= Solitaire.WASTE) above(key);
        else column(key);
    }

    /** Cards in hand: the cursor only visits the places that take them. */
    private void hand(int key, boolean repeat) {
        int i = places.indexOf(at), n = places.size();
        if (key == KeyEvent.KEYCODE_DPAD_CENTER && !repeat) put(at);
        else if (key == KeyEvent.KEYCODE_DPAD_RIGHT || key == KeyEvent.KEYCODE_DPAD_DOWN) at = places.get((i + 1) % n);
        else if (key == KeyEvent.KEYCODE_DPAD_LEFT || key == KeyEvent.KEYCODE_DPAD_UP) at = places.get((i + n - 1) % n);
    }

    private void above(int key) {
        int[] row = {8, 9, 10, 11, Solitaire.WASTE, STOCK};
        int i = 0;
        while (row[i] != at) i++;
        if (key == KeyEvent.KEYCODE_DPAD_LEFT) at = row[Math.max(0, i - 1)];
        else if (key == KeyEvent.KEYCODE_DPAD_RIGHT) at = row[Math.min(5, i + 1)];
        else if (key == KeyEvent.KEYCODE_DPAD_DOWN) at = i < 4 ? i : i + 1;
        depth = 1;
    }

    private void column(int key) {
        int most = s.columns.get(at).size() - s.hidden[at];
        if (key == KeyEvent.KEYCODE_DPAD_UP && depth < most) depth++;
        else if (key == KeyEvent.KEYCODE_DPAD_UP) at = at < 4 ? 8 + at : at == 6 ? STOCK : Solitaire.WASTE;
        else if (key == KeyEvent.KEYCODE_DPAD_DOWN) depth = Math.max(1, depth - 1);
        if (key == KeyEvent.KEYCODE_DPAD_LEFT) at = Math.max(0, at - 1);
        if (key == KeyEvent.KEYCODE_DPAD_RIGHT) at = Math.min(6, at + 1);
        if (key != KeyEvent.KEYCODE_DPAD_DOWN && (key != KeyEvent.KEYCODE_DPAD_UP || at > 6)) depth = 1;
    }

    private void pick() {
        if (at == STOCK) {
            remember();
            if (s.draw()) Sounds.play("card");
            else past.remove(past.size() - 1);
            return;
        }
        places = s.places(at, depth);
        if (places.isEmpty()) {
            word = s.taken(at, depth).isEmpty() ? "" : "Aucune place pour cette carte.";
            return;
        }
        from = at;
        if (places.size() == 1) put(places.get(0));
        else at = places.get(0);
    }

    private void put(int to) {
        remember();
        s.move(from, depth, to);
        Sounds.play(to >= Solitaire.HOME ? "match" : "card", .8f, 1);
        at = from < Solitaire.WASTE && !s.columns.get(from).isEmpty() || from == Solitaire.WASTE ? from : to; // back to where one was playing
        from = -1;
        depth = 1;
    }

    @Override
    boolean letGo() {
        if (from < 0) return false;
        at = from;
        from = -1;
        return true;
    }

    @Override
    String[] help() { return from >= 0 ? new String[] {"Flèches : où la poser", "OK pose, Retour repose"} : new String[] {"Haut et bas : combien", "⏯ annule le coup"}; }

    // ---------------------------------------------------------------- drawing

    @Override
    boolean animated() { return s == null || moved || bot != null && !botStuck || s.open(); }

    @Override
    void board(Canvas c, long now, float dt) {
        if (s == null) {
            look.title(c, "On distribue", X, 560, 110, Look.INK, Paint.Align.LEFT);
            return;
        }
        if (choices == null) {
            race(now);
            home(now);
        }
        moved = false;
        for (int i = 0; i < 4; i++) {
            cards.empty(c, X + i * STEP, TOP, i);
            for (int k = Math.max(0, s.home[i] - 2); k < s.home[i]; k++) card(c, i * 13 + k, X + i * STEP, TOP, true, dt);
        }
        cards.empty(c, X + 6 * STEP, TOP, -1);
        for (int card : s.stock) jump(card, X + 6 * STEP, TOP);
        if (!s.stock.isEmpty()) cards.back(c, X + 6 * STEP, TOP);
        int n = s.waste.size(), fan = Math.min(3, each), first = Math.max(0, n - fan);
        for (int i = Math.max(0, first - 1); i < n; i++) card(c, s.waste.get(i), X + 5 * STEP - (n - 1 - Math.max(i, first)) * 44, TOP, true, dt);
        for (int i = 0; i < 7; i++) column(c, i, dt);
        cursor(c);
    }

    /** Everything is face up: the cards go home one by one. */
    private void home(long now) {
        if (s.won()) {
            if (!moved) finish();
            return;
        }
        if (!s.open() || from >= 0 || now < homeAt) return;
        homeAt = now + 110;
        for (int i = 0; i < 7; i++) {
            for (int to = Solitaire.HOME; to < Solitaire.HOME + 4; to++) {
                if (!s.can(i, 1, to)) continue;
                s.move(i, 1, to);
                return;
            }
        }
    }

    private float gap(int col, boolean open) {
        int h = s.hidden[col], n = s.columns.get(col).size() - h;
        float room = BOTTOM - TABLE - CardPainter.H, want = h * 22 + Math.max(0, n - 1) * 54, k = want > room ? room / want : 1;
        return (open ? 54 : 22) * k;
    }

    private float cardY(int col, int i) {
        int h = s.hidden[col];
        return TABLE + Math.min(i, h) * gap(col, false) + Math.max(0, i - h) * gap(col, true);
    }

    private void column(Canvas c, int col, float dt) {
        List<Integer> pile = s.columns.get(col);
        float x = X + col * STEP;
        if (pile.isEmpty()) cards.empty(c, x, TABLE, -1);
        for (int i = 0; i < pile.size(); i++) {
            boolean inHand = from == col && i >= pile.size() - depth;
            card(c, pile.get(i), x + (inHand ? 10 : 0), cardY(col, i) - (inHand ? 16 : 0), i >= s.hidden[col], dt);
        }
    }

    private void jump(int card, float x, float y) {
        px[card] = x;
        py[card] = y;
    }

    /** Cards glide to where they belong. */
    private void card(Canvas c, int card, float x, float y, boolean open, float dt) {
        px[card] = ease(px[card], x, dt, 70);
        py[card] = ease(py[card], y, dt, 70);
        if (Math.abs(px[card] - x) + Math.abs(py[card] - y) < .8f) jump(card, x, y);
        else moved = true;
        if (open) cards.face(c, card, px[card], py[card]);
        else cards.back(c, px[card], py[card]);
    }

    private void cursor(Canvas c) {
        float x, y = TOP, h = CardPainter.H;
        if (at < 7) {
            List<Integer> pile = s.columns.get(at);
            int first = from >= 0 ? pile.size() - 1 : pile.size() - depth;
            x = X + at * STEP;
            y = pile.isEmpty() ? TABLE : cardY(at, Math.max(0, first));
            if (!pile.isEmpty()) h = cardY(at, pile.size() - 1) + CardPainter.H - y;
        } else {
            x = X + (at == STOCK ? 6 : at == Solitaire.WASTE ? 5 : at - 8) * STEP;
        }
        look.frame(c, x, y, CardPainter.W, h, 8, from >= 0 ? Look.PLAYERS[1] : Look.PLAYERS[0]);
    }

    @Override
    void panel(Canvas c, float y) {
        if (s == null) return;
        progress(c, y, party.names[0], s.homeCount(), Look.PLAYERS[0]);
        if (bot != null) progress(c, y + 150, botStuck ? "La télé, bloquée" : "La télé", bot.homeCount(), Look.PLAYERS[4]);
        lines(c, word, y + 330, 30, Look.PLAYERS[1]);
    }

    private void progress(Canvas c, float y, String who, int n, int color) {
        look.titleFit(c, who, PANEL + 30, y + 30, 44, 250, Look.CREAM, Paint.Align.LEFT);
        look.title(c, String.valueOf(n), PANEL + PANEL_W - 30, y + 30, 54, Look.CREAM, Paint.Align.RIGHT);
        look.rect(c, PANEL + 30, y + 54, PANEL_W - 60, 24, Look.INK);
        look.rect(c, PANEL + 30, y + 54, (PANEL_W - 60) * n / 52f, 24, color);
    }

    @Override
    void release() {
        super.release();
        dealt++;
        io.shutdownNow();
    }
}
