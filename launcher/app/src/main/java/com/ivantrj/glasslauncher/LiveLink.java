package com.ivantrj.glasslauncher;

import org.java_websocket.client.WebSocketClient;
import org.java_websocket.drafts.Draft_6455;
import org.java_websocket.handshake.ServerHandshake;
import org.java_websocket.protocols.Protocol;

import java.net.URI;
import java.util.Collections;

/**
 * The line the TV keeps open with its relay while the home screen shows. The relay only says "look":
 * the notes themselves are still asked for, so a line that fails costs a minute at most. Used from
 * one thread; the library brings its own.
 */
final class LiveLink {

    private static final int MAX_WORD = 65_536, PING_S = 25, CONNECT_MS = 8000;
    private static final String LOOK = "\"look\"";

    private final Runnable look;
    private Line line;

    /** {@code look} runs on a thread of the line. */
    LiveLink(Runnable look) { this.look = look; }

    /** Open, or on its way. */
    boolean isOpen() { return line != null && !line.over; }

    /** {@code first} is said as soon as the line is open. */
    void open(URI address, String door, String first) {
        if (isOpen()) return;
        line = new Line(address, door, first);
        line.connect();
    }

    /** Says why before leaving, so that the phones can tell. */
    void close(boolean asleep) {
        if (line == null) return;
        Line old = line;
        line = null;
        old.leave(asleep ? "off" : "busy");
    }

    private final class Line extends WebSocketClient {

        private final String first;
        private volatile boolean over;

        Line(URI address, String door, String first) {
            super(address, new Draft_6455(Collections.emptyList(), Collections.singletonList(new Protocol("")), MAX_WORD), null, CONNECT_MS);
            this.first = first;
            addHeader("Authorization", "Bearer " + door);
            setTcpNoDelay(true);
            setConnectionLostTimeout(PING_S);
        }

        void leave(String why) {
            over = true;
            try {
                if (isOpen()) send("{\"t\":\"bye\",\"why\":\"" + why + "\"}");
            } catch (RuntimeException ignored) { // it had just closed
            }
            close();
        }

        @Override public void onOpen(ServerHandshake h) {
            if (over) close(); // the home screen left meanwhile
            else send(first);
        }

        @Override public void onMessage(String text) {
            if (!over && text.contains(LOOK)) look.run();
        }

        @Override public void onClose(int code, String why, boolean remote) { over = true; }

        @Override public void onError(Exception e) { // never logged: it could hold the pass; onClose follows, except when it never connected
            if (!isOpen()) over = true;
        }
    }
}
