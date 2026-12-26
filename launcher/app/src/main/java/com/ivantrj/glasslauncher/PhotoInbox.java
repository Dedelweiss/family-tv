package com.ivantrj.glasslauncher;

import android.content.Context;

import java.io.OutputStream;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;

/**
 * The page for sending photos, or a word written with a finger, from a phone. One photo per
 * request, raw bytes (the page resizes it first), at most 15 MB; PhotoStore re-encodes whatever arrives.
 */
final class PhotoInbox extends CodeInbox {

    interface Listener {
        void onPhoto(int total);
        void onNote(FamilyNote note);
        void onTheme(String name);
        void onLocked(); // too many wrong codes: the inbox has closed itself
    }

    private static final int MAX_BODY = 15 * 1024 * 1024;

    private final PhotoStore store;
    private final boolean theme; // the page only asks for a name
    private volatile Listener listener;

    PhotoInbox(Context context, PhotoStore store, boolean theme) {
        super(context, MAX_BODY);
        this.theme = theme;
        this.store = store;
    }

    /** Starts listening on this address; false when the port cannot be opened. */
    boolean start(InetAddress address, Listener l) {
        listener = l;
        return open(address);
    }

    @Override
    void stop() {
        listener = null;
        super.stop();
    }

    @Override
    void onLocked() {
        Listener l = listener;
        if (l != null) l.onLocked();
    }

    @Override
    void handle(HttpRequest req, OutputStream out) throws Exception {
        if (req.method.equals("GET") && req.path.equals("/")) {
            reply(out, 200, "text/html; charset=utf-8", asset(theme ? "theme.html" : "upload.html"), "");
        } else if (req.method.equals("GET") && req.path.equals("/sheet.js")) {
            reply(out, 200, "text/javascript; charset=utf-8", asset("note/sheet.js"), "");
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
}
