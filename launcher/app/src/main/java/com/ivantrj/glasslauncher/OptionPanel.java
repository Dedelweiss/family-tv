package com.ivantrj.glasslauncher;

import android.content.Context;
import android.os.Handler;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.net.InetAddress;

/** The QR code and the address of an option's tutorial. Open long enough to create an account, half an hour at most. */
final class OptionPanel implements Panel.Content {

    private static final long OPEN_MS = 30 * 60_000, READ_MS = 3000;

    private final Context context;
    private final Option option;
    private final Handler main;
    private final Runnable close, onLinked;
    private final OptionInbox inbox;
    private TextView status;
    private boolean linked;

    /** {@code onLinked} runs once the panel is closed, when the option has been switched on. */
    OptionPanel(Context context, Option option, Handler main, Runnable close, Runnable onLinked) {
        this.context = context;
        this.option = option;
        this.main = main;
        this.close = close;
        this.onLinked = onLinked;
        inbox = new OptionInbox(context);
    }

    @Override
    public View view() {
        LinearLayout box = PanelViews.column(context);
        box.addView(PanelViews.text(context, option.name, 28, PanelViews.WORDS));
        InetAddress ip = HomeNetwork.address(context);
        if (ip == null || !inbox.start(ip, listener())) {
            box.addView(PanelViews.text(context, "Pas de réseau local : reconnectez le Wi-Fi puis réessayez.", 17, PanelViews.WORDS));
            return box;
        }
        String url = "http://" + ip.getHostAddress() + ":" + CodeInbox.PORT;
        box.addView(PanelViews.qr(context, url + "/?code=" + inbox.code() + "#" + option.slug()));
        box.addView(PanelViews.text(context, "Scannez : le téléphone vous guide, sur le même Wi-Fi", 17, PanelViews.WORDS));
        box.addView(PanelViews.text(context, "ou, sur un ordinateur, ouvrez " + url, 15, PanelViews.QUIET));
        box.addView(PanelViews.text(context, "Code  " + inbox.code(), 34, PanelViews.WORDS));
        status = PanelViews.text(context, "Laissez cet écran ouvert  ·  Retour pour annuler", 16, PanelViews.QUIET);
        box.addView(status);
        box.setKeepScreenOn(true); // nobody touches the remote meanwhile
        main.postDelayed(close, OPEN_MS);
        return box;
    }

    private OptionInbox.Listener listener() {
        return new OptionInbox.Listener() {
            @Override public void onLinked(Option o) {
                main.post(() -> {
                    linked = true;
                    status.setText(o.name + " : c'est relié");
                    status.setTextColor(PanelViews.WORDS);
                    main.removeCallbacks(close);
                    main.postDelayed(close, READ_MS);
                });
            }
            @Override public void onLocked() { main.post(() -> status.setText("Trop de codes faux : réception arrêtée. Rouvrez cet écran.")); }
        };
    }

    @Override
    public void onClosed() {
        main.removeCallbacks(close);
        inbox.stop();
        if (linked) onLinked.run();
    }
}
