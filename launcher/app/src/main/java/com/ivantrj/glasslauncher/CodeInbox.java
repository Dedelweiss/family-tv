package com.ivantrj.glasslauncher;

import android.content.Context;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Locale;

/**
 * A tiny web page on the home network for a phone or a computer. It listens only while its panel is
 * open, on the stick's own Wi-Fi address, and whatever is sent must carry the four-digit code shown on the TV.
 */
abstract class CodeInbox {

    static final int PORT = 8765;
    private static final int MAX_WRONG_CODES = 5; // 4 digits: never enough tries to guess

    private final Context context;
    private final int maxBody;
    private final String code = String.format(Locale.ROOT, "%04d", new SecureRandom().nextInt(10000));
    private ServerSocket server;
    private int wrongCodes;

    CodeInbox(Context context, int maxBody) {
        this.context = context;
        this.maxBody = maxBody;
    }

    /** One request at a time, on the inbox's own thread. */
    abstract void handle(HttpRequest req, OutputStream out) throws Exception;

    /** Too many wrong codes: the inbox has closed itself. */
    abstract void onLocked();

    final String code() { return code; }

    /** Starts listening on this address; false when the port cannot be opened. */
    final boolean open(InetAddress address) {
        try {
            server = new ServerSocket(PORT, 4, address);
        } catch (Exception e) {
            return false;
        }
        Thread t = new Thread(this::serve, "inbox");
        t.setDaemon(true);
        t.start();
        return true;
    }

    void stop() {
        try {
            if (server != null) server.close();
        } catch (Exception ignored) {
        }
    }

    private void serve() {
        while (server != null && !server.isClosed()) {
            try (Socket s = server.accept()) {
                s.setSoTimeout(20_000);
                HttpRequest req = HttpRequest.read(s.getInputStream(), maxBody);
                if (req == null) reply(s.getOutputStream(), 400, "text/plain", "bad request");
                else handle(req, s.getOutputStream());
            } catch (Exception ignored) {
                // A dropped connection only loses that one request
            }
        }
    }

    final boolean refused(HttpRequest req, OutputStream out) throws IOException {
        if (code.equals(req.query("code"))) return false;
        reply(out, 403, "application/json", "{\"error\":\"code\"}");
        if (++wrongCodes >= MAX_WRONG_CODES) {
            onLocked();
            stop();
        }
        return true;
    }

    final byte[] asset(String name) throws IOException {
        try (InputStream in = context.getAssets().open(name)) {
            ByteArrayOutputStream buf = new ByteArrayOutputStream();
            byte[] b = new byte[8192];
            for (int n; (n = in.read(b)) > 0; ) buf.write(b, 0, n);
            return buf.toByteArray();
        }
    }

    static void reply(OutputStream out, int status, String type, String body) throws IOException { reply(out, status, type, body.getBytes(StandardCharsets.UTF_8), ""); }

    /** {@code more}: other headers, each ended by a line break. */
    static void reply(OutputStream out, int status, String type, byte[] data, String more) throws IOException {
        String head = "HTTP/1.1 " + status + " OK\r\nContent-Type: " + type + "\r\nContent-Length: " + data.length
                + "\r\nCache-Control: no-store\r\n" + more + "Connection: close\r\n\r\n";
        out.write(head.getBytes(StandardCharsets.US_ASCII));
        out.write(data);
        out.flush();
    }
}
