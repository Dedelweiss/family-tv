package com.ivantrj.glasslauncher;

import android.content.Context;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Locale;

/**
 * A tiny web page on the home network for sending photos, or a word written with a
 * finger, from a phone. It listens only
 * while the pairing panel is open, on the stick's own Wi-Fi address, and every upload
 * must carry the four-digit code shown on the TV. One photo per request, raw bytes
 * (the page resizes it first), at most 15 MB; PhotoStore re-encodes whatever arrives.
 */
final class PhotoInbox {

    interface Listener {
        void onPhoto(int total);
        void onNote(FamilyNote note);
        void onTheme(String name);
        void onLocked(); // too many wrong codes: the inbox has closed itself
    }

    static final int PORT = 8765;
    private static final int MAX_BODY = 15 * 1024 * 1024;
    private static final int MAX_WRONG_CODES = 5; // 4 digits: never enough tries to guess

    private final Context context;
    private final PhotoStore store;
    private final boolean theme; // the page only asks for a name
    private final String code;
    private ServerSocket server;
    private volatile Listener listener;
    private int wrongCodes;

    PhotoInbox(Context context, PhotoStore store, boolean theme) {
        this.context = context;
        this.theme = theme;
        this.store = store;
        code = String.format(Locale.ROOT, "%04d", new SecureRandom().nextInt(10000));
    }

    String code() { return code; }

    /** Starts listening on this address; false when the port cannot be opened. */
    boolean start(InetAddress address, Listener l) {
        listener = l;
        try {
            server = new ServerSocket(PORT, 4, address);
        } catch (Exception e) {
            return false;
        }
        Thread t = new Thread(this::serve, "photo-inbox");
        t.setDaemon(true);
        t.start();
        return true;
    }

    void stop() {
        listener = null;
        try {
            if (server != null) server.close();
        } catch (Exception ignored) {
        }
    }

    private void serve() {
        while (server != null && !server.isClosed()) {
            try (Socket s = server.accept()) {
                s.setSoTimeout(20_000);
                handle(s.getInputStream(), s.getOutputStream());
            } catch (Exception ignored) {
                // A dropped phone connection only loses that one photo
            }
        }
    }

    private void handle(InputStream in, OutputStream out) throws Exception {
        HttpRequest req = HttpRequest.read(in, MAX_BODY);
        if (req == null) {
            reply(out, 400, "text/plain", "bad request");
        } else if (req.method.equals("GET") && req.path.equals("/")) {
            reply(out, 200, "text/html; charset=utf-8", asset(theme ? "theme.html" : "upload.html"));
        } else if (req.method.equals("GET") && req.path.equals("/sheet.js")) {
            reply(out, 200, "text/javascript; charset=utf-8", asset("note/sheet.js"));
        } else if (theme) {
            if (req.method.equals("POST") && req.path.equals("/theme")) theme(req, out);
            else reply(out, 404, "text/plain", "not found");
        } else if (req.method.equals("POST") && req.path.equals("/upload")) {
            upload(req, out);
        } else if (req.method.equals("POST") && req.path.equals("/note")) {
            note(req, out);
        } else {
            reply(out, 404, "text/plain", "not found");
        }
    }

    private void upload(HttpRequest req, OutputStream out) throws Exception {
        if (refused(req, out)) return;
        if (store.count() >= PhotoStore.MAX_PHOTOS) {
            reply(out, 507, "application/json", "{\"error\":\"full\"}");
        } else if (req.body == null) {
            reply(out, 413, "application/json", "{\"error\":\"size\"}");
        } else if (!store.add(req.body)) {
            reply(out, 415, "application/json", "{\"error\":\"image\"}");
        } else {
            int total = store.count();
            reply(out, 200, "application/json", "{\"ok\":true,\"count\":" + total + "}");
            Listener l = listener;
            if (l != null) l.onPhoto(total);
        }
    }

    private void note(HttpRequest req, OutputStream out) throws Exception {
        if (refused(req, out)) return;
        FamilyNote note = req.body == null || req.body.length > FamilyNote.MAX_BYTES ? null : FamilyNote.read(req.body);
        if (note == null) {
            reply(out, 415, "application/json", "{\"error\":\"note\"}");
            return;
        }
        reply(out, 200, "application/json", "{\"ok\":true}");
        note.at = System.currentTimeMillis();
        Listener l = listener;
        if (l != null) l.onNote(note);
    }

    private void theme(HttpRequest req, OutputStream out) throws Exception {
        if (refused(req, out)) return;
        String name = req.body == null || req.body.length > 400 ? "" : new String(req.body, StandardCharsets.UTF_8).replaceAll("[\\p{Cntrl}|]", " ").trim();
        if (name.isEmpty() || name.length() > 60) {
            reply(out, 400, "application/json", "{\"error\":\"name\"}");
            return;
        }
        reply(out, 200, "application/json", "{\"ok\":true}");
        Listener l = listener;
        if (l != null) l.onTheme(name);
    }

    private boolean refused(HttpRequest req, OutputStream out) throws Exception {
        if (code.equals(req.query("code"))) return false;
        reply(out, 403, "application/json", "{\"error\":\"code\"}");
        if (++wrongCodes >= MAX_WRONG_CODES) lock();
        return true;
    }

    private void lock() {
        Listener l = listener;
        stop();
        if (l != null) l.onLocked();
    }

    private String asset(String name) throws Exception {
        try (InputStream in = context.getAssets().open(name)) {
            ByteArrayOutputStream buf = new ByteArrayOutputStream();
            byte[] b = new byte[8192];
            for (int n; (n = in.read(b)) > 0; ) buf.write(b, 0, n);
            return buf.toString("UTF-8");
        }
    }

    private static void reply(OutputStream out, int status, String type, String body) throws Exception {
        byte[] data = body.getBytes(StandardCharsets.UTF_8);
        String head = "HTTP/1.1 " + status + " OK\r\nContent-Type: " + type + "\r\nContent-Length: " + data.length
                + "\r\nCache-Control: no-store\r\nConnection: close\r\n\r\n";
        out.write(head.getBytes(StandardCharsets.US_ASCII));
        out.write(data);
        out.flush();
    }
}
