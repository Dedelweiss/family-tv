package com.ivantrj.glasslauncher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.KeyEvent;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Échecs against the TV, or two people sharing the remote. */
final class ChessScreen extends SoloScreen {

    private static final float X = 150, Y = 170, SW = 140, SH = 100;
    private static final int LIGHT = 0xFFE3D3A2, DARK = 0xFF4E8D6C;
    private static final String[] ART = {"", "pawn", "knight", "bishop", "rook", "queen", "king"};
    private static final float[] SIZE = {0, 92, 112, 121, 105, 131, 144}; // the taller the piece, the smaller its foot in the picture

    private final int level;   // -1 for two people
    private final int human;   // the colour played against the TV
    private final ExecutorService mind = Executors.newSingleThreadExecutor();
    private ChessBoard board;
    private final List<Integer> played = new ArrayList<>();
    private int cursor, held = -1, thought; // thought: which position the TV is thinking about
    private float slide = 1;                // of the last move

    ChessScreen(Context context, Look look, Host host, Party party, int level, int human, Runnable settings) {
        super(context, look, host, party, "Échecs", settings);
        this.level = level;
        this.human = human;
        setHour(2);
        begin();
    }

    private void begin() {
        board = new ChessBoard(ChessBoard.START);
        played.clear();
        held = -1;
        cursor = turned() ? 12 : 52;
        restartClock();
        next();
    }

    @Override
    void again() { begin(); }

    private boolean bots() { return level >= 0 && board.side != human; }

    /** Black sits in front: against the TV only, two people see the same board. */
    private boolean turned() { return level >= 0 && human < 0; }

    // ---------------------------------------------------------------- the game

    private void next() {
        thought++;
        String end = ending();
        if (end != null) {
            finish(end);
        } else if (bots()) {
            int now = thought;
            ChessBoard copy = new ChessBoard(board);
            Set<String> seen = seen();
            mind.execute(() -> {
                long began = System.nanoTime();
                int m = new ChessBot(level, new Random()).choose(copy, seen);
                long wait = Math.max(0, 700 - (System.nanoTime() - began) / 1_000_000); // never instantly
                postDelayed(() -> { if (now == thought) play(m); }, wait);
            });
        }
    }

    private void play(int m) {
        Sounds.play(board.at[ChessBoard.to(m)] != 0 ? "capture" : "wood");
        board.make(m);
        played.add(m);
        held = -1;
        slide = 0;
        next();
        invalidate();
    }

    /** Positions met so far, from the first move. */
    private List<String> positions() {
        ChessBoard b = new ChessBoard(ChessBoard.START);
        List<String> out = new ArrayList<>();
        out.add(b.position());
        for (int m : played) {
            b.make(m);
            out.add(b.position());
        }
        return out;
    }

    private Set<String> seen() { return new HashSet<>(positions()); }

    /** Null while the game goes on, "" when the side to move is mated, or why it is a draw. */
    private String ending() {
        if (board.moves(false).length == 0) return board.check(board.side) ? "" : "Pat : le camp qui doit jouer ne peut plus bouger.";
        if (board.bare()) return "Il ne reste pas assez de pièces pour gagner.";
        List<String> all = positions();
        int same = 0;
        for (String p : all) if (p.equals(all.get(all.size() - 1))) same++;
        if (same > 2) return "La même position est revenue trois fois.";
        ChessBoard b = new ChessBoard(ChessBoard.START);
        int quiet = 0;
        for (int m : played) {
            boolean counts = b.at[ChessBoard.to(m)] != 0 || Math.abs(b.at[ChessBoard.from(m)]) == ChessBoard.PAWN;
            quiet = counts ? 0 : quiet + 1;
            b.make(m);
        }
        return quiet >= 100 ? "Cinquante coups sans prise ni pion avancé." : null;
    }

    private void finish(String why) {
        boolean mate = why.isEmpty();
        int winner = -board.side;
        if (level >= 0) {
            Sounds.play(!mate ? "ok" : winner == human ? "win" : "lose");
            over(!mate ? "Partie nulle" : winner == human ? "Échec et mat, bravo" : "Échec et mat", mate ? winner == human ? "Vous battez le niveau " + ChessBot.LEVELS[level].toLowerCase(java.util.Locale.FRENCH) + "." : "La télé gagne cette fois." : why);
            return;
        }
        String stand = host.scores().record("echecs", party, mate && winner > 0 ? 1 : 0, mate && winner < 0 ? 1 : 0);
        over(mate ? party.names[winner > 0 ? 0 : 1] + " gagne" : "Partie nulle", (mate ? "Échec et mat." : why) + stand);
    }

    @Override
    Runnable undo() { return played.isEmpty() || bots() ? null : this::takeBack; }

    /** Against the TV, its answer goes back too. */
    private void takeBack() {
        for (int n = level >= 0 ? 2 : 1; n > 0 && !played.isEmpty(); n--) board.undo(played.remove(played.size() - 1));
        held = -1;
        slide = 1;
        next();
    }

    // ---------------------------------------------------------------- keys

    @Override
    void press(int key, boolean repeat) {
        int way = turned() ? -1 : 1, r = cursor >> 3, col = cursor & 7;
        if (key == KeyEvent.KEYCODE_DPAD_LEFT) col -= way;
        else if (key == KeyEvent.KEYCODE_DPAD_RIGHT) col += way;
        else if (key == KeyEvent.KEYCODE_DPAD_UP) r -= way;
        else if (key == KeyEvent.KEYCODE_DPAD_DOWN) r += way;
        else if (key == KeyEvent.KEYCODE_DPAD_CENTER && !repeat && !bots()) choose();
        if (((r | col) & ~7) == 0) cursor = r * 8 + col;
    }

    private void choose() {
        if (board.at[cursor] * board.side > 0) {
            held = held == cursor ? -1 : cursor;
            return;
        }
        int found = 0;
        for (int m : board.moves(false)) if (held >= 0 && ChessBoard.from(m) == held && ChessBoard.to(m) == cursor) found = m;
        if (found == 0) return;
        if (ChessBoard.promotion(found) == 0) {
            play(found);
            return;
        }
        int base = found & 0xFFF;
        choices = new Choices("Le pion arrive au bout", "Que devient-il ?", new String[] {"Dame", "Tour", "Fou", "Cavalier"}, () -> promote(base, ChessBoard.QUEEN),
                () -> promote(base, ChessBoard.ROOK), () -> promote(base, ChessBoard.BISHOP), () -> promote(base, ChessBoard.KNIGHT));
    }

    private void promote(int move, int piece) {
        choices = null;
        play(move | piece << 12);
    }

    @Override
    boolean letGo() {
        boolean had = held >= 0;
        held = -1;
        return had;
    }

    @Override
    String[] help() { return new String[] {"OK prend, OK pose", "Retour : pause, annuler"}; }

    // ---------------------------------------------------------------- phones

    /** The colour of that phone: against the TV, the one chosen; between two people, the first has the white. */
    private int color(int player) { return level >= 0 ? human : player == 0 ? 1 : -1; }

    private int[] legal(int player) { return color(player) == board.side && !bots() ? board.moves(false) : new int[0]; }

    @Override
    JSONObject playing(int player) throws JSONException {
        StringBuilder cells = new StringBuilder();
        int king = -1;
        for (int sq = 0; sq < 64; sq++) {
            int p = board.at[sq];
            cells.append(p < 0 ? ".pnbrqk".charAt(-p) : ".PNBRQK".charAt(p));
            if (p == ChessBoard.KING * board.side && board.check(board.side)) king = sq;
        }
        JSONArray moves = new JSONArray(), last = new JSONArray();
        for (int m : legal(player)) moves.put(new JSONArray().put(ChessBoard.from(m)).put(ChessBoard.to(m)).put(ChessBoard.promotion(m)));
        if (!played.isEmpty()) last.put(ChessBoard.from(played.get(played.size() - 1))).put(ChessBoard.to(played.get(played.size() - 1)));
        boolean mine = color(player) == board.side;
        return new JSONObject().put("v", "chess").put("id", thought).put("title", mine ? king >= 0 ? "Échec : à vous" : "À vous" : level >= 0 ? "La télé réfléchit" : "À " + party.names[1 - player])
                .put("line", color(player) > 0 ? "Vous avez les blancs." : "Vous avez les rouges.").put("cells", cells.toString()).put("flip", color(player) < 0).put("moves", moves).put("last", last).put("check", king);
    }

    @Override
    void tapped(int player, JSONObject m) {
        int[] moves = legal(player);
        int i = m.optInt("i", -1);
        if (m.optString("t").equals("pick") && m.optInt("id") == thought && i >= 0 && i < moves.length) play(moves[i]);
    }

    // ---------------------------------------------------------------- drawing

    @Override
    boolean animated() { return slide < 1; }

    private float x(int sq) { return X + (turned() ? 7 - (sq & 7) : sq & 7) * SW; }

    private float y(int sq) { return Y + (turned() ? 7 - (sq >> 3) : sq >> 3) * SH; }

    @Override
    void board(Canvas c, long now, float dt) {
        slide = Math.min(1, slide + dt / 320);
        look.shadow(c, X - 26, Y + 8 * SH + 26, 8 * SW + 52, 50);
        look.block(c, X - 26, Y - 26, 8 * SW + 52, 8 * SH + 52, 26, 0xFF6E3A24);
        int last = played.isEmpty() ? -1 : played.get(played.size() - 1);
        for (int sq = 0; sq < 64; sq++) {
            int color = ((sq >> 3) + sq & 1) == 0 ? LIGHT : DARK;
            if (last >= 0 && (sq == ChessBoard.from(last) || sq == ChessBoard.to(last))) color = Look.mix(color, Look.PLAYERS[1], .55f);
            if (Math.abs(board.at[sq]) == ChessBoard.KING && board.at[sq] * board.side > 0 && board.check(board.side)) color = Look.PLAYERS[0];
            look.rect(c, x(sq), y(sq), SW, SH, color);
        }
        for (int i = 0; i < 8; i++) {
            look.say(c, String.valueOf((char) ('a' + i)), x(i) + SW / 2, Y + 8 * SH + 21, 22, LIGHT, Paint.Align.CENTER);
            look.say(c, String.valueOf(8 - i), X - 13, y(i * 8) + SH / 2 + 8, 22, LIGHT, Paint.Align.CENTER);
        }
        if (held >= 0) look.rect(c, x(held), y(held), SW, SH, Look.PLAYERS[1]);
        look.frame(c, x(cursor) + 6, y(cursor) + 6, SW - 12, SH - 12, 7, Look.PLAYERS[0]);
        for (int i = 0; i < 64; i++) piece(c, turned() ? 63 - i : i, last); // the far ones first
        if (held >= 0) targets(c);
    }

    private void piece(Canvas c, int sq, int last) {
        int p = board.at[sq];
        if (p == 0) return;
        float x = x(sq), y = y(sq), size = SIZE[Math.abs(p)];
        if (slide < 1 && last >= 0 && sq == ChessBoard.to(last)) {
            float t = 1 - (1 - slide) * (1 - slide), from = ChessBoard.from(last);
            x = x((int) from) + (x - x((int) from)) * t;
            y = y((int) from) + (y - y((int) from)) * t - 26 * (float) Math.sin(Math.PI * t);
        }
        float floor = y + SH - 10 - (sq == held ? 16 : 0);
        look.footing(c, x + SW / 2, y + SH - 14, 80);
        look.piece(c, ART[Math.abs(p)] + (p > 0 ? 0 : 1), x + SW / 2, floor, size);
    }

    private void targets(Canvas c) {
        for (int m : board.moves(false)) {
            if (ChessBoard.from(m) != held) continue;
            int to = ChessBoard.to(m);
            if (board.at[to] == 0) look.dot(c, x(to) + SW / 2, y(to) + SH / 2, 13, Look.PLAYERS[0]);
            else look.frame(c, x(to) + 6, y(to) + 6, SW - 12, SH - 12, 5, Look.PLAYERS[1]);
        }
    }

    @Override
    void panel(Canvas c, float y) {
        String who = level >= 0 ? bots() ? "La télé réfléchit" : "À vous" : "À " + party.names[board.side > 0 ? 0 : 1];
        look.titleFit(c, who, PANEL + 30, y + 30, 54, PANEL_W - 60, Look.CREAM, Paint.Align.LEFT);
        float at = lines(c, board.check(board.side) ? "Échec au roi" : board.side > 0 ? "Les blancs jouent" : "Les rouges jouent", y + 76, 32, board.check(board.side) ? Look.PLAYERS[1] : Look.CREAM);
        if (level >= 0) lines(c, "Niveau " + ChessBot.LEVELS[level].toLowerCase(java.util.Locale.FRENCH), at, 32, Look.CREAM);
        lost(c, 1, 560);
        lost(c, -1, 740);
    }

    /** The pieces of that colour that have left the board. */
    private void lost(Canvas c, int color, float y) {
        int[] full = {0, 8, 2, 2, 2, 1, 1};
        for (int p : board.at) if (p * color > 0) full[p * color]--;
        int n = 0;
        for (int kind = ChessBoard.QUEEN; kind > 0; kind--) {
            for (int k = 0; k < full[kind]; k++, n++) look.piece(c, ART[kind] + (color > 0 ? 0 : 1), PANEL + 52 + n % 8 * 43, y + n / 8 * 84 + 60, SIZE[kind] * .52f);
        }
    }

    @Override
    void release() {
        super.release();
        thought++;
        mind.shutdownNow();
    }
}
