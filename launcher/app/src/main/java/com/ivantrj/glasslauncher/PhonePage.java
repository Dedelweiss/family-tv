package com.ivantrj.glasslauncher;

import android.content.res.AssetManager;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Serves the phones' controller page: a fixed set of files from the app, nothing else. */
final class PhonePage {

    static final int PORT = 8770;

    private final AssetManager assets;
    private final ServerSocket server = new ServerSocket();
    private final ExecutorService workers = Executors.newFixedThreadPool(4);
    private final String policy;

    /** The page of the walks, alone in its frame: the only one that may load anything from Google. */
    static final String WALK = "default-src 'none'; script-src 'self' https://*.googleapis.com https://*.gstatic.com https://*.google.com https://*.ggpht.com https://*.googleusercontent.com blob:; "
            + "img-src 'self' https://*.googleapis.com https://*.gstatic.com https://*.google.com https://*.googleusercontent.com https://*.ggpht.com data: blob:; "
            + "connect-src https://*.googleapis.com https://*.google.com https://*.gstatic.com https://*.ggpht.com data: blob:; frame-src https://*.google.com; "
            + "style-src 'self' 'unsafe-inline' https://fonts.googleapis.com; font-src https://fonts.gstatic.com; worker-src blob:; base-uri 'none'; form-action 'none'; frame-ancestors 'self'";

    PhonePage(AssetManager assets, InetAddress address) throws IOException {
        this.assets = assets;
        policy = "default-src 'none'; script-src 'self'; style-src 'self'; img-src 'self'; font-src 'self'; frame-src 'self'; connect-src 'self' ws://"
                + address.getHostAddress() + ":" + Room.PORT + "; base-uri 'none'; form-action 'none'; frame-ancestors 'none'";
        server.setReuseAddress(true);
        server.bind(new InetSocketAddress(address, PORT), 16);
        Thread t = new Thread(this::serve, "phone-page");
        t.setDaemon(true);
        t.start();
    }

    void stop() {
        try {
            server.close();
        } catch (IOException ignored) {
        }
        workers.shutdownNow();
    }

    private void serve() {
        while (!server.isClosed()) {
            try {
                Socket s = server.accept();
                workers.execute(() -> answer(s));
            } catch (Exception ignored) { // closed, or a connection that fell through
            }
        }
    }

    private void answer(Socket socket) {
        try (Socket s = socket) {
            s.setSoTimeout(5_000);
            HttpRequest r = HttpRequest.read(s.getInputStream(), 0);
            String file = r != null && r.method.equals("GET") ? file(r.path) : null;
            byte[] data = file == null ? new byte[0] : read(file);
            boolean walk = "phone/walk.html".equals(file);
            String head = "HTTP/1.1 " + (file == null ? "404 Not Found" : "200 OK") + "\r\nContent-Type: " + type(file)
                    + "\r\nContent-Length: " + data.length + "\r\nContent-Security-Policy: " + (walk ? WALK : policy)
                    + "\r\nX-Content-Type-Options: nosniff\r\nReferrer-Policy: " + (walk ? "strict-origin" : "no-referrer") + "\r\nCache-Control: "
                    + (file != null && (file.startsWith("pieces") || file.startsWith("geo")) ? "max-age=86400" : "no-cache") + "\r\nConnection: close\r\n\r\n";
            OutputStream out = s.getOutputStream();
            out.write(head.getBytes(StandardCharsets.US_ASCII));
            out.write(data);
            out.flush();
        } catch (Exception ignored) { // the phone went away
        }
    }

    /** The asset behind a path; null for anything not on the list. */
    static String file(String path) {
        if (path.equals("/")) return "phone/index.html";
        if (path.equals("/rules.json")) return "rules.json";
        if (path.matches("/(phone|pads|village|chess|sea|pool|cards|geo|street|walk|rules)\\.js|/phone\\.css|/walk\\.html")) return "phone" + path;
        if (path.equals("/geo/map.json") || path.equals("/geo/ground.webp")) return path.substring(1); // photos.txt would tell the answers
        if (path.matches("/pieces/[a-z]{3,12}[0-9]?\\.webp")) return path.substring(1);
        if (path.matches("/fonts/(Anybody|InstrumentSans)\\.ttf")) return path.substring(1);
        return null;
    }

    private static String type(String file) {
        if (file == null) return "text/plain";
        if (file.endsWith(".html")) return "text/html; charset=utf-8";
        if (file.endsWith(".js")) return "text/javascript; charset=utf-8";
        if (file.endsWith(".json")) return "application/json; charset=utf-8";
        if (file.endsWith(".css")) return "text/css; charset=utf-8";
        return file.endsWith(".webp") ? "image/webp" : "font/ttf";
    }

    private byte[] read(String file) throws IOException {
        try (InputStream in = assets.open(file)) {
            ByteArrayOutputStream buf = new ByteArrayOutputStream();
            byte[] b = new byte[16_384];
            for (int n; (n = in.read(b)) > 0; ) buf.write(b, 0, n);
            return file.equals("rules.json") ? OurPlaces.now().fill(new String(buf.toByteArray(), StandardCharsets.UTF_8)).getBytes(StandardCharsets.UTF_8) : buf.toByteArray();
        }
    }
}
