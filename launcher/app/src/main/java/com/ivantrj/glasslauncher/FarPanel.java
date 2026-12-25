package com.ivantrj.glasslauncher;

import android.content.Context;
import android.os.Handler;
import android.view.View;
import android.widget.LinearLayout;

/** "Écrire de loin": the QR code that gives a phone the key of the relay. Shown two minutes at most. */
final class FarPanel implements Panel.Content {

    private static final long OPEN_MS = 2 * 60_000;

    private final Context context;
    private final String link;
    private final Handler main;
    private final Runnable close;

    FarPanel(Context context, String link, Handler main, Runnable close) {
        this.context = context;
        this.link = link;
        this.main = main;
        this.close = close;
    }

    @Override
    public View view() {
        LinearLayout box = PanelViews.column(context);
        box.addView(PanelViews.text(context, "Écrire de loin", 28, PanelViews.WORDS));
        if (link == null) {
            box.addView(PanelViews.text(context, "L'adresse du relais n'a pas pu être lue. Refaites « configure.sh relay » sur le Mac.", 17, PanelViews.WORDS));
            return box;
        }
        box.addView(PanelViews.qr(context, link));
        box.addView(PanelViews.text(context, "Scannez avec le téléphone qui part en voyage", 17, PanelViews.WORDS));
        box.addView(PanelViews.text(context, "Il pourra écrire un mot ici depuis n'importe où", 15, PanelViews.QUIET));
        box.addView(PanelViews.text(context, "Ce code est une clé : ne le montrez qu'à la famille", 17, PanelViews.WORDS));
        main.postDelayed(close, OPEN_MS);
        return box;
    }

    @Override public void onClosed() { main.removeCallbacks(close); }
}
