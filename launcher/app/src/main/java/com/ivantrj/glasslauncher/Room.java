package com.ivantrj.glasslauncher;

import android.content.Context;
import android.os.Handler;

import org.java_websocket.WebSocket;
import org.java_websocket.drafts.Draft_6455;
import org.java_websocket.handshake.ClientHandshake;
import org.java_websocket.protocols.Protocol;
import org.java_websocket.server.WebSocketServer;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * The phones around the TV. Open only while the games are on screen, on the home Wi-Fi, to
 * whoever has the four digits shown on the TV. A phone keeps its seat when it sleeps or
 * reloads. Everything but the sockets happens on the main thread.
 */
final class Room {

    interface Listener {
        void onSeats();
        void onPhone(int seat, JSONObject message);
    }

    static final class Seat {
        final String key; // drawn by the phone, tells it apart when it comes back
        String name;
        int shape;
        private WebSocket link;
        private String shown;

        private Seat(String key) { this.key = key; }

        boolean here() { return link != null && link.isOpen(); }
    }

    static final int PORT = 8771, MAX_SEATS = 12;
    private static final int MAX_MESSAGE = 16_384, MAX_WRONG = 12, MAX_LINKS = 30;

    final List<Seat> seats = new ArrayList<>();
    private final String code = String.format(Locale.ROOT, "%04d", new SecureRandom().nextInt(10_000));
    private final Context context;
    private final Scores scores;
    private final Handler main;
    private Listener listener;
    private Sockets sockets;
    private PhonePage page;
    private String origin;
    String game; // its rules are on the phones too; null in the menu
    private int limit = 6; // how many the game takes
    private boolean closed; // a game has begun: only its own phones come back
    private int wrong;

    Room(Context context, Handler main, Scores scores) {
        this.scores = scores;
        this.context = context;
        this.main = main;
    }

    void setListener(Listener l) { listener = l; }

    boolean open() { return sockets != null; }

    boolean playing() { return closed; }

    /** Too many wrong codes: only a new room, after leaving the games, opens again. */
    boolean locked() { return wrong >= MAX_WRONG; }

    String url() { return origin + "/?c=" + code; }

    String code() { return code; }

    String origin() { return origin; }

    // ---------------------------------------------------------------- opening and closing

    boolean start() {
        if (open()) return true;
        InetAddress ip = HomeNetwork.address(context);
        if (ip == null || wrong >= MAX_WRONG) return false;
        origin = "http://" + ip.getHostAddress() + ":" + PhonePage.PORT;
        try {
            page = new PhonePage(context.getAssets(), ip);
        } catch (Exception e) {
            return false;
        }
        sockets = new Sockets(new InetSocketAddress(ip, PORT), origin);
        sockets.start();
        return true;
    }

    /** The seats stay: the same phones find their place after start(). */
    void stop() {
        if (!open()) return;
        Sockets old = sockets;
        sockets = null;
        page.stop();
        for (Seat s : seats) s.link = null;
        new Thread(() -> { // waits for the connections to close
            try {
                old.stop(500);
            } catch (InterruptedException ignored) {
            }
        }, "room-stop").start();
    }

    // ---------------------------------------------------------------- seats

    /** Begins a game: phones that left lose their seat, and nobody new sits down. */
    void close() {
        seats.removeIf(s -> !s.here());
        for (Seat s : seats) s.shape = shape(s.shape, s); // the colours have moved up with the seats
        closed = true;
    }

    void reopen() { closed = false; }

    void setLimit(int players) { limit = Math.max(6, players); }

    /** Whoever plays with a phone belongs to the family from then on, with the pawn they took. */
    Family join(String[] names, int[] shapes) {
        for (int i = 0; i < names.length; i++) {
            Family.Person p = scores.family.add(names[i], shapes[i]);
            if (p != null) p.shape = shapes[i];
        }
        scores.saveFamily();
        return scores.family;
    }

    int present() {
        int n = 0;
        for (Seat s : seats) if (s.here()) n++;
        return n;
    }

    /** Sends a screen to a phone, unless it is already the one it shows. */
    void show(int seat, JSONObject view) {
        Seat s = seats.get(seat);
        try {
            view.put("seat", seat).put("name", s.name).put("shape", s.shape).put("game", game);
        } catch (JSONException e) {
            return;
        }
        String text = view.toString();
        if (!s.here() || text.equals(s.shown)) return;
        s.shown = text;
        try {
            s.link.send(text);
        } catch (RuntimeException ignored) { // it just left
        }
    }

    private void onMessage(WebSocket link, String text) {
        if (!open()) return;
        JSONObject m;
        try {
            m = new JSONObject(text);
        } catch (JSONException e) {
            return;
        }
        String type = m.optString("t");
        if (type.equals("hello") || type.equals("family")) {
            if (!code.equals(m.optString("code"))) wrongCode(link);
            else if (type.equals("hello")) hello(link, m);
            else sendFamily(link);
            return;
        }
        for (int i = 0; i < seats.size(); i++) {
            if (seats.get(i).link == link && listener != null) {
                listener.onPhone(i, m);
                return;
            }
        }
    }

    private void wrongCode(WebSocket link) {
        refuse(link, "code");
        if (++wrong >= MAX_WRONG) stop(); // four digits must not be tried one after the other
    }

    /** The names to choose from, for a phone that has the code but no seat yet. */
    private void sendFamily(WebSocket link) {
        JSONArray people = new JSONArray();
        try {
            for (Family.Person p : scores.family.people) people.put(new JSONObject().put("name", p.name).put("shape", p.shape));
            if (link.isOpen()) link.send(new JSONObject().put("v", "family").put("people", people).toString());
        } catch (JSONException | RuntimeException ignored) { // it just left
        }
    }

    private void hello(WebSocket link, JSONObject m) {
        String key = m.optString("key");
        if (!key.matches("[a-z0-9]{12,40}")) return;
        Seat seat = null;
        for (Seat s : seats) if (s.key.equals(key)) seat = s;
        if (seat == null && closed) {
            refuse(link, "busy");
            return;
        }
        if (seat == null) seats.removeIf(s -> !s.here());
        if (seat == null && seats.size() >= limit) {
            refuse(link, "full");
            return;
        }
        if (seat == null) seats.add(seat = new Seat(key));
        if (!closed) {
            seat.name = name(m.optString("name"), seat);
            seat.shape = shape(m.optInt("shape"), seat);
        }
        if (seat.link != null && seat.link != link) seat.link.close();
        seat.link = link;
        seat.shown = null;
        if (listener != null) listener.onSeats();
    }

    private static void refuse(WebSocket link, String why) {
        if (link.isOpen()) link.send("{\"v\":\"refused\",\"why\":\"" + why + "\"}");
    }

    private String name(String asked, Seat self) {
        String clean = Family.clean(asked);
        if (clean.isEmpty()) clean = "Joueur";
        String name = clean;
        for (int n = 2; ; n++) {
            boolean taken = false;
            for (Seat s : seats) if (s != self && name.equalsIgnoreCase(s.name)) taken = true;
            if (!taken) return name;
            name = clean + " " + n;
        }
    }

    /** The pawn asked for, or the next free one. Past six players a colour comes back, never with the same pawn. */
    private int shape(int asked, Seat self) {
        int at = seats.indexOf(self);
        for (int i = 0; i < Party.SHAPES.length; i++) {
            int shape = Math.floorMod(asked + i, Party.SHAPES.length);
            boolean taken = false;
            for (int k = 0; k < seats.size(); k++) if (k != at && seats.get(k).shape == shape && (k < 6 && at < 6 || k % 6 == at % 6)) taken = true;
            if (!taken) return shape;
        }
        return 0;
    }

    private void onGone(WebSocket link) {
        for (Seat s : seats) if (s.link == link) s.link = null;
        if (listener != null) listener.onSeats();
    }

    // ---------------------------------------------------------------- sockets (their own threads)

    private final class Sockets extends WebSocketServer {

        private final String expected;

        Sockets(InetSocketAddress address, String expected) {
            super(address, 2, Collections.singletonList(new Draft_6455(Collections.emptyList(), Collections.singletonList(new Protocol("")), MAX_MESSAGE)));
            this.expected = expected;
            setReuseAddr(true);
            setTcpNoDelay(true); // a paddle cannot wait for a fuller packet
            setConnectionLostTimeout(12);
        }

        /** Only our own page may connect: another website open on the phone is turned away. */
        @Override
        public void onOpen(WebSocket link, ClientHandshake h) {
            if (!expected.equals(h.getFieldValue("Origin")) || getConnections().size() > MAX_LINKS) link.close();
        }

        @Override
        public void onMessage(WebSocket link, String text) { main.post(() -> Room.this.onMessage(link, text)); }

        @Override
        public void onClose(WebSocket link, int code, String reason, boolean remote) { main.post(() -> onGone(link)); }

        @Override public void onError(WebSocket link, Exception e) {}

        @Override public void onStart() {}
    }
}
