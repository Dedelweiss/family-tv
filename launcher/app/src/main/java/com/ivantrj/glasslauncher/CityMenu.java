package com.ivantrj.glasslauncher;

import android.content.Context;
import android.content.Intent;

import java.util.ArrayList;
import java.util.List;

/** Ambiance, Les villes: OK takes a city away or adds one; the home screen follows when the menu closes. */
final class CityMenu {

    private final Context context;
    private final SideMenu menu;
    private final Runnable changed;

    /** {@code changed}: called once the menu is closed, when the cities are no longer the same. */
    CityMenu(Context context, SideMenu menu, Runnable changed) {
        this.context = context;
        this.menu = menu;
        this.changed = changed;
    }

    void show(int at) {
        List<String> rows = Cities.rows(context), ideas = Cities.ideas(context, rows);
        List<SideMenu.Item> items = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();
        String far = rows.stream().filter(Cities::abroad).findFirst().orElse(null);
        boolean full = rows.size() >= Cities.MOST;
        for (String r : rows) {
            String note = r.equals(rows.get(0)) ? "chez nous" : r.equals(far) ? "grande horloge" : "";
            SideMenu.Item item = new SideMenu.Item(Cities.name(r), rows.size() > 1).note(note);
            items.add(items.isEmpty() ? item.under("OK retire une ville") : item);
            actions.add(() -> change(rows, r, false));
        }
        if (rows.stream().filter(Cities::abroad).count() > 1) {
            items.add(new SideMenu.Item("Changer la grande horloge", true).note(Cities.name(far)).under("Au fond du décor"));
            actions.add(() -> {
                Cities.save(context, Cities.nextFar(rows));
                show(rows.size());
            });
        }
        items.add(new SideMenu.Item(full ? "Six villes au plus : retirez-en une" : "Chercher une ville", !full).under("OK ajoute une ville"));
        actions.add(() -> context.startActivity(new Intent(context, CityActivity.class)));
        for (String r : ideas) {
            items.add(new SideMenu.Item(Cities.name(r), !full));
            actions.add(() -> change(rows, r, true));
        }
        menu.show("Les villes", items, at, i -> actions.get(i).run());
        menu.whenClosed(changed);
    }

    private void change(List<String> rows, String row, boolean add) {
        List<String> now = new ArrayList<>(rows);
        String home = Cities.usual(context).get(0);
        if (add) now.add(row.equals(home) ? 0 : now.size(), row); // the first one lights the scene
        else now.remove(row);
        Cities.save(context, now);
        show(add ? now.indexOf(row) : Math.min(rows.indexOf(row), now.size() - 1));
    }
}
