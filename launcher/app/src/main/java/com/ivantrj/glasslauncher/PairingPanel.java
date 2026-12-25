package com.ivantrj.glasslauncher;

import android.content.Context;
import android.os.Handler;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.net.InetAddress;
import java.util.function.Consumer;

/**
 * "Ajouter des photos", "Un mot pour la famille" and "Un thème": a QR code and an address for the phone, the four-digit code, and
 * a live count. The inbox listens only while this panel is open, five minutes at most.
 */
final class PairingPanel implements Panel.Content {

    static final int PHOTOS = 0, NOTE = 1, THEME = 2;
    private static final String[] TITLES = {"Ajouter des photos", "Un mot pour la famille", "Un thème de photos"};
    private static final long OPEN_MS = 5 * 60_000;

    private final Context context;
    private final PhotoStore store;
    private final Handler main;
    private final Runnable close;
    private final Runnable onDone;
    private final Consumer<FamilyNote> onNote;
    private final Consumer<String> onTheme;
    private final int kind;
    private final PhotoInbox inbox;
    private TextView status;

    /** {@code close} closes the panel; {@code onDone} runs after, whatever closed it. */
    PairingPanel(Context context, PhotoStore store, int kind, Handler main, Runnable close, Runnable onDone,
                 Consumer<FamilyNote> onNote, Consumer<String> onTheme) {
        this.context = context;
        this.store = store;
        this.kind = kind;
        this.onTheme = onTheme;
        this.onNote = onNote;
        this.main = main;
        this.close = close;
        this.onDone = onDone;
        inbox = new PhotoInbox(context, store, kind == THEME);
    }

    @Override
    public View view() {
        LinearLayout box = PanelViews.column(context);
        box.addView(PanelViews.text(context, TITLES[kind], 28, PanelViews.WORDS));
        InetAddress ip = HomeNetwork.address(context);
        if (ip == null || !inbox.start(ip, listener())) {
            box.addView(PanelViews.text(context, "Pas de réseau local : reconnectez le Wi-Fi puis réessayez.", 17, PanelViews.WORDS));
            return box;
        }
        String url = "http://" + ip.getHostAddress() + ":" + PhotoInbox.PORT + "/?code=" + inbox.code() + (kind == NOTE ? "#mot" : "");
        box.addView(PanelViews.qr(context, url));
        box.addView(PanelViews.text(context, "Scannez avec le téléphone, sur le même Wi-Fi", 17, PanelViews.WORDS));
        box.addView(PanelViews.text(context, "ou ouvrez http://" + ip.getHostAddress() + ":" + PhotoInbox.PORT, 15, PanelViews.QUIET));
        box.addView(PanelViews.text(context, "Code  " + inbox.code(), 34, PanelViews.WORDS));
        status = PanelViews.text(context, kind == NOTE ? "Le mot s'écrira sur la télé  ·  Retour pour annuler" : kind == THEME ? "Retour pour annuler" : countText(store.count()), 16, PanelViews.QUIET);
        box.addView(status);
        main.postDelayed(close, OPEN_MS);
        return box;
    }

    private PhotoInbox.Listener listener() {
        return new PhotoInbox.Listener() {
            @Override public void onPhoto(int total) { main.post(() -> status.setText(countText(total))); }
            @Override public void onNote(FamilyNote note) {
                main.post(() -> {
                    onNote.accept(note);
                    close.run();
                });
            }
            @Override public void onTheme(String name) {
                main.post(() -> {
                    close.run();
                    onTheme.accept(name);
                });
            }
            @Override public void onLocked() {
                main.post(() -> status.setText("Trop de codes faux : réception arrêtée. Rouvrez cet écran."));
            }
        };
    }

    @Override
    public void onClosed() {
        main.removeCallbacks(close);
        inbox.stop();
        onDone.run();
    }

    private static String countText(int n) {
        String photos = n == 0 ? "Aucune photo" : n == 1 ? "1 photo" : n + " photos";
        return photos + " sur la TV  ·  Retour pour terminer";
    }
}
