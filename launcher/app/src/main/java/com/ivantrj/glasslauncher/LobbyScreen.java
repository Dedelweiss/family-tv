package com.ivantrj.glasslauncher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.KeyEvent;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.function.Consumer;

/** Waiting for the phones: the QR code on the left, and each player's pawn as it arrives. */
final class LobbyScreen extends GameScreen {

    private final String title;
    private final int min, max;
    private final Consumer<Party> start;
    private final Room room;
    private final boolean online;
    private Bitmap qr;
    private Runnable back;
    private SideBlock side; // null when there is only one way to join
    private final float[] landed = new float[Room.MAX_SEATS]; // 1 once the pawn has dropped in

    LobbyScreen(Context context, Look look, Host host, String title, int min, int max, Consumer<Party> start) {
        super(context, look, host);
        this.title = title;
        this.min = min;
        this.max = max;
        this.start = start;
        room = host.room();
        room.reopen();
        room.setLimit(max);
        online = room.start();
        if (online) qr = PanelViews.qrBitmap(room.url(), 420);
        play(room);
        setHour(1);
    }

    /** Where Back leads, instead of the menu. */
    LobbyScreen backTo(Runnable screen) {
        back = screen;
        return this;
    }

    LobbyScreen beside(String name, Runnable go) {
        side = new SideBlock(name, go);
        return this;
    }

    private boolean ready() { return room.present() >= min && room.present() <= max; }

    @Override
    boolean moving() {
        for (int i = 0; i < room.seats.size(); i++) if (landed[i] < 1) return true;
        return false;
    }

    @Override
    void paint(Canvas c, long now, float dt) {
        look.solidTitle(c, title, 120, 250, 170, Look.INK, Look.PLAYERS[0]);
        if (side != null) side.paint(look, c);
        if (!online) {
            look.block(c, 120, 380, 1500, 220, 26, Look.SLAB);
            look.title(c, room.locked() ? "Trop de codes faux" : "Pas de réseau local", 170, 480, 64, Look.CREAM, Paint.Align.LEFT);
            look.say(c, room.locked() ? "Quittez les jeux, puis revenez : la télé donnera un nouveau code." : "Vérifiez le Wi-Fi de la télé, puis revenez ici.", 170, 545, 36, Look.CREAM, Paint.Align.LEFT);
            return;
        }
        look.shadow(c, 120, 980, 520, 60);
        look.block(c, 120, 340, 520, 640, 28, Look.SLAB);
        if (qr != null) look.picture(c, qr, 170, 390, 420, 1);
        look.say(c, "Scannez avec l'appareil photo,", 170, 866, 32, Look.CREAM, Paint.Align.LEFT);
        look.say(c, "sur le même Wi-Fi que la télé.", 170, 906, 32, Look.CREAM, Paint.Align.LEFT);
        look.title(c, "Code " + room.code(), 170, 958, 38, Look.PLAYERS[1], Paint.Align.LEFT);
        for (int i = 0; i < max; i++) seat(c, i, dt);
        String line = room.present() < min ? "Il faut au moins " + min + (min > 1 ? " joueurs" : " joueur") : room.present() > max ? "Pas plus de " + max + " joueurs" : "OK pour commencer";
        look.block(c, 700, 880, 1090, 100, 20, ready() ? Look.PLAYERS[0] : Look.SLAB);
        look.title(c, line, 740, 947, 50, Look.CREAM, Paint.Align.LEFT);
    }

    private void seat(Canvas c, int i, float dt) {
        int columns = max > 6 ? 4 : max > 4 ? 3 : 2;
        boolean small = max > 6; // three rows
        float step = 1110f / columns, w = step - 20, x = 700 + i % columns * step, floor = small ? 474 + i / columns * 174 : i < columns ? 590 : 850;
        float pawn = small ? 112 : 150;
        boolean taken = i < room.seats.size() && room.seats.get(i).here();
        look.block(c, x, floor - 70, w, 70, 16, taken ? Look.player(i) : Look.SLAB);
        if (!taken) {
            landed[i] = i < room.seats.size() ? 1 : 0;
            look.say(c, "Place libre", x + 24, floor - 24, 32, Look.alpha(Look.CREAM, .6f), Paint.Align.LEFT);
            return;
        }
        landed[i] = Math.min(1, landed[i] + dt / 420);
        float fall = 1 - landed[i], bounce = landed[i] > .6f ? (float) Math.sin((landed[i] - .6f) / .4f * Math.PI) * 14 : 0;
        Room.Seat s = room.seats.get(i);
        look.piece(c, Party.SHAPES[s.shape] + i % 6, x + w - pawn * .53f, floor - 72 - Math.max(0, fall - .4f) * 700 - bounce, pawn);
        look.titleFit(c, s.name, x + 24, floor - 20, 42, w - pawn - 10, Look.readableOn(Look.player(i)), Paint.Align.LEFT);
    }

    @Override
    void onKey(int key, boolean repeat) {
        if (key != KeyEvent.KEYCODE_DPAD_CENTER) {
            if (side != null) side.on = key == KeyEvent.KEYCODE_DPAD_UP;
        } else if (!repeat) {
            if (side != null && side.on) side.press();
            else begin();
        }
    }

    private void begin() { if (online && ready()) start.accept(Party.phones(room)); }

    @Override
    JSONObject phoneView(int player) throws JSONException {
        int first = 0;
        while (first < room.seats.size() && !room.seats.get(first).here()) first++;
        if (player != first || !ready()) return waiting("Vous êtes à table", player == first ? "En attente des autres joueurs." : "La partie va commencer.");
        return new JSONObject().put("v", "choice").put("id", -room.present()).put("title", title)
                .put("line", room.present() + " joueurs sont là.").put("labels", new org.json.JSONArray().put("Commencer"));
    }

    @Override
    void onPhone(int player, JSONObject m) { if (m.optString("t").equals("pick") && m.optInt("id") == -room.present()) begin(); }

    @Override
    void onBack() {
        if (back != null) back.run();
        else host.openMenu();
    }
}
