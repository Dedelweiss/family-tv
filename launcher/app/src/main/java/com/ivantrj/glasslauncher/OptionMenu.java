package com.ivantrj.glasslauncher;

import android.content.Context;
import android.os.Handler;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Ambiance, Options: what needs a link or a key of one's own, on or off, and the way to its tutorial. */
final class OptionMenu {

    private final Context context;
    private final SideMenu menu;
    private final Handler main;
    private final Ambiance.Host host;

    OptionMenu(Context context, SideMenu menu, Handler main, Ambiance.Host host) {
        this.context = context;
        this.menu = menu;
        this.main = main;
        this.host = host;
    }

    void show(int at) {
        List<SideMenu.Item> items = new ArrayList<>();
        Option[] all = Option.values();
        for (Option o : all) items.add(new SideMenu.Item(o.name, true).note(o.on(context.getFilesDir()) ? "activé" : o.needs));
        items.get(0).under("Rien n'est obligatoire : OK ouvre le tuto");
        menu.show("Les options", items, at, i -> {
            if (all[i].on(context.getFilesDir())) change(all[i]);
            else guide(all[i]);
        });
    }

    private void guide(Option o) { host.showPanel(new OptionPanel(context, o, main, host::closePanel, host::onOptions)); }

    private void change(Option o) {
        List<SideMenu.Item> items = Arrays.asList(new SideMenu.Item("Garder", true), new SideMenu.Item("Refaire le réglage", true),
                new SideMenu.Item("Désactiver", true).note("efface la clé de la télé"));
        menu.show(o.name, items, 0, i -> {
            if (i == 0) {
                show(o.ordinal());
            } else if (i == 1) {
                guide(o);
            } else {
                o.off(context.getFilesDir());
                host.onOptions();
            }
        });
    }
}
