package com.ivantrj.glasslauncher;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.ConsoleMessage;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;

import org.json.JSONObject;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Locale;
import java.util.Map;

/** The streets seen by up to four walkers, side by side on the TV: a page of our own, over the screen of the game. */
final class GeoWatch {

    static final int MOST = 4;
    static final float TOP = 220, BOTTOM = 860; // where the views are, on the 1080 lines of a screen

    private final Walks walks;
    private final int players;
    private final String[] shown;
    private final boolean[] out;
    final float[] heading; // where each one looks, in degrees from the north
    private final Handler soon = new Handler(Looper.getMainLooper()); // a view that is not on screen keeps what is posted to it
    private WebView web;
    private boolean ready;

    @SuppressLint("SetJavaScriptEnabled")
    GeoWatch(Context context, String origin, Walks walks, int players) {
        this.walks = walks;
        this.players = players;
        shown = new String[players];
        out = new boolean[players];
        heading = new float[players];
        try {
            web = new WebView(context);
        } catch (RuntimeException e) { // no web view on this TV: the roads are shown instead
            return;
        }
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setAllowFileAccess(false);
        web.setFocusable(false);
        web.setBackgroundColor(Color.TRANSPARENT);
        web.setVisibility(View.INVISIBLE);
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) { return true; } // it never goes elsewhere
            /** Our two files come from the app itself; the rest is Google's. */
            @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
                String path = r.getUrl().toString().startsWith(origin) ? r.getUrl().getPath() : null;
                if (path == null) return null;
                boolean page = path.equals("/watch.html");
                try {
                    if (page || path.equals("/watch.js")) return new WebResourceResponse(page ? "text/html" : "text/javascript", "utf-8", 200, "OK", Map.of("Content-Security-Policy", PhonePage.WALK, "Referrer-Policy", "strict-origin"), context.getAssets().open("phone" + path));
                } catch (IOException ignored) { // shipped with the app
                }
                return new WebResourceResponse("text/plain", "utf-8", 404, "Not Found", null, new ByteArrayInputStream(new byte[0]));
            }
            @Override public void onPageFinished(WebView v, String url) { begin(); }
            @Override public boolean onRenderProcessGone(WebView v, RenderProcessGoneDetail d) { // too little memory: the game goes on without
                close();
                return true;
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override public boolean onConsoleMessage(ConsoleMessage m) {
                if (m.message().equals("walk:opened")) walks.count();
                else if (m.message().equals("walk:spent")) walks.spent();
                else if (m.message().equals("walk:failed")) close();
                return true; // nothing of it in the log of the TV
            }
        });
        web.loadUrl(origin + "/watch.html");
    }

    /** Over the screen of the game, which must be there first. */
    private void attach() {
        ViewGroup content = ((Activity) web.getContext()).findViewById(android.R.id.content);
        float k = content.getHeight() / (float) Look.H;
        FrameLayout.LayoutParams place = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.round((BOTTOM - TOP) * k));
        place.topMargin = Math.round(TOP * k);
        place.leftMargin = place.rightMargin = Math.round(96 * k);
        content.addView(web, place);
    }

    private void begin() {
        if (web == null || ready) return;
        ready = true;
        run("begin(" + JSONObject.quote(walks.key) + "," + players + ")");
        for (int i = 0; i < players; i++) if (shown[i] != null) run(shown[i]);
    }

    boolean works() { return web != null; }

    void show(boolean yes) {
        if (web != null && yes && web.getParent() == null) soon.post(() -> { if (web != null && web.getParent() == null) attach(); }); // not while the screen is being drawn
        int wanted = yes ? View.VISIBLE : View.INVISIBLE;
        if (web != null && web.getVisibility() != wanted) web.setVisibility(wanted);
    }

    /** What a phone says it sees; every value is checked, since it becomes a line of script. */
    void look(int player, JSONObject m) {
        String pano = m.optString("pano");
        double turned = m.optDouble("h"), pitch = m.optDouble("p"), zoom = m.optDouble("z");
        if (web == null || player >= players || !pano.matches(GeoStreet.PANO) || !(Math.abs(turned) < 1e5 && Math.abs(pitch) <= 90 && zoom >= 0 && zoom <= 5)) return;
        shown[player] = String.format(Locale.ROOT, "look(%d,\"%s\",%.1f,%.1f,%.1f)", player, pano, turned, pitch, zoom);
        heading[player] = (float) turned;
        if (ready) run(shown[player]);
    }

    void out(int player, boolean yes) {
        if (!ready || web == null || player >= players || out[player] == yes) return;
        out[player] = yes;
        run("out(" + player + "," + yes + ")");
    }

    private void run(String script) { web.evaluateJavascript(script, null); }

    void close() {
        if (web == null) return;
        WebView gone = web;
        web = null;
        if (gone.getParent() != null) ((ViewGroup) gone.getParent()).removeView(gone);
        gone.destroy();
    }
}
