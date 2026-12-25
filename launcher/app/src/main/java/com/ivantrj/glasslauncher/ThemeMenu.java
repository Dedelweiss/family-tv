package com.ivantrj.glasslauncher;

import android.content.Context;
import android.os.Handler;

import java.util.ArrayList;
import java.util.List;

/** "Un thème": the last ones, some ideas, or a name written on the phone or with the remote. */
final class ThemeMenu {

    interface Host {
        void announce(String text);
        void showPanel(Panel.Content content);
        void closePanel();
        void showTheme(); // the photos of the theme become the background
    }

    private static final String[][] IDEAS = {{"Q8502", "Montagne", "Mountain"}, {"Q40609", "Aurore polaire", "Aurora"}, {"Q146", "Chat", "Cat"}, {"Q39330", "Yorkshire terrier", "Yorkshire Terrier"}, {"Q17", "Japon", "Japan"}, {"Q40080", "Plage", "Beach"}};
    private static final int SHOWN = 6, LONGEST = 30;

    private final Context context;
    private final SideMenu menu;
    private final ThemePhotos photos;
    private final Handler main;
    private final Host host;

    private final Runnable again = this::sayAgain;
    private String waiting = "";

    ThemeMenu(Context context, SideMenu menu, ThemePhotos photos, Handler main, Host host) {
        this.context = context;
        this.menu = menu;
        this.photos = photos;
        this.main = main;
        this.host = host;
    }

    void show() {
        List<SideMenu.Item> rows = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();
        int n = photos.store().count();
        if (n > 0 && !photos.recent().isEmpty()) {
            rows.add(new SideMenu.Item(photos.name(), true).note(n == 1 ? "1 photo" : n + " photos").under("En ce moment"));
            actions.add(host::showTheme);
            rows.add(new SideMenu.Item("D'autres photos de ce thème", true));
            actions.add(() -> choose(photos.recent().get(0)));
        }
        rows.add(new SideMenu.Item("Écrire sur le téléphone", true).under("Un nom : un lieu, un animal, une chose"));
        actions.add(() -> host.showPanel(new PairingPanel(context, photos.store(), PairingPanel.THEME, main, host::closePanel, () -> {}, note -> {}, this::ask)));
        rows.add(new SideMenu.Item("Écrire à la télécommande", true));
        actions.add(() -> host.showPanel(new NamePanel(context, "Quel thème ?", LONGEST, name -> {
            host.closePanel();
            ask(name);
        }, host::closePanel)));
        List<ThemeSearch.Subject> others = others(n > 0);
        for (ThemeSearch.Subject s : others) {
            SideMenu.Item item = new SideMenu.Item(s.name, true);
            rows.add(s == others.get(0) ? item.under("Ou bien") : item);
            actions.add(() -> choose(s));
        }
        menu.show("Un thème", rows, 0, i -> actions.get(i).run());
    }

    /** Those of before, then ideas. */
    private List<ThemeSearch.Subject> others(boolean showing) {
        List<ThemeSearch.Subject> out = new ArrayList<>(), before = photos.recent();
        for (int i = showing ? 1 : 0; i < before.size(); i++) out.add(before.get(i));
        for (String[] idea : IDEAS) {
            boolean known = before.stream().anyMatch(s -> s.name.equals(idea[1]));
            if (!known && out.size() < SHOWN) out.add(new ThemeSearch.Subject(idea[0], idea[1], idea[2], ""));
        }
        return out;
    }

    /** Said again until the answer: Wikimedia sometimes makes us wait for our turn. */
    private void waitFor(String text) {
        waiting = text;
        main.removeCallbacks(again);
        again.run();
    }

    private void sayAgain() {
        if (waiting.isEmpty() || !photos.fetching()) return;
        host.announce(waiting);
        main.postDelayed(again, 3000);
    }

    private void ask(String name) {
        photos.subjects(name, found -> {
            waiting = "";
            if (found == null) host.announce("Pas de réponse d'internet : réessayez dans un moment");
            else if (found.size() == 1) choose(found.get(0));
            else which(name, found);
        });
        waitFor("Je cherche « " + name + " »…");
    }

    private void which(String name, List<ThemeSearch.Subject> found) {
        host.announce("");
        List<SideMenu.Item> rows = new ArrayList<>();
        for (ThemeSearch.Subject s : found) rows.add(new SideMenu.Item(s.name, true).note(s.line));
        rows.get(0).under("« " + name + " » peut vouloir dire");
        menu.show("Lequel ?", rows, 0, i -> choose(found.get(i)));
    }

    private void choose(ThemeSearch.Subject s) {
        photos.choose(s, n -> {
            waiting = "";
            if (n < 0) host.announce("Pas de réponse d'internet : réessayez dans un moment");
            else if (n == 0) host.announce("Pas de photo libre pour « " + s.name + " »");
            else {
                host.announce(s.name + " : " + (n == 1 ? "1 photo arrive" : n + " photos arrivent"));
                host.showTheme();
            }
        });
        waitFor(s.name + " : je cherche les photos…");
    }
}
