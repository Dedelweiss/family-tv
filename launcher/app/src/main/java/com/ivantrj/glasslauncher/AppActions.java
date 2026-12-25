package com.ivantrj.glasslauncher;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.provider.Settings;
import android.view.KeyEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * Editing the home screen from the remote: the menu of a block (Menu button or a
 * long press on OK), moving a block of the dock, and the hidden apps drawer.
 * Every change is written through UserApps, so no ADB is needed.
 */
final class AppActions {

    interface Host {
        void reloadApps();
        void launch(Intent intent);
        void refocus();
        void setMoving(boolean moving);
    }

    private final Context context;
    private final SideMenu menu;
    private final FocusState state;
    private final Host host;
    List<AppInfo> hidden = new ArrayList<>(); // by the household
    private boolean moving;

    AppActions(Context context, SideMenu menu, FocusState state, Host host) {
        this.context = context;
        this.menu = menu;
        this.state = state;
        this.host = host;
    }

    // ---------------------------------------------------------------- menu of a block

    void showFor(AppInfo app) {
        if (app == null) return;
        boolean inDock = state.zone == FocusState.DOCK;
        List<SideMenu.Item> items = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();
        if (inDock) {
            add(items, actions, "Déplacer", true, this::startMove);
            add(items, actions, "Retirer de l'accueil", true, () -> edit(() -> UserApps.removeFromDock(context, app.packageName)));
        } else {
            boolean room = state.dockApps.size() < UserApps.DOCK_SIZE;
            add(items, actions, room ? "Mettre sur l'accueil" : "Accueil plein (5 applis)", room,
                    () -> edit(() -> UserApps.addToDock(context, app.packageName)));
        }
        add(items, actions, "Masquer", true, () -> edit(() -> UserApps.hide(context, app.packageName)));
        if (!AppLoader.own(app.packageName)) {
            add(items, actions, "Infos de l'appli", true, () -> {
                HomeButtonService.expectSettings();
                host.launch(appInfo(app.packageName));
            });
        }
        if (!hidden.isEmpty()) {
            add(items, actions, "Applis masquées", true, this::showHidden);
            items.get(items.size() - 1).note("" + hidden.size());
        }
        menu.show(app.name, items, 0, i -> actions.get(i).run());
    }

    private static void add(List<SideMenu.Item> items, List<Runnable> actions, String label, boolean enabled, Runnable r) {
        items.add(new SideMenu.Item(label, enabled));
        actions.add(r);
    }

    private void edit(Runnable change) {
        change.run();
        host.reloadApps();
    }

    /** The TV's own settings. On Fire OS straight to their screen: the usual way goes through Amazon's home screen first. */
    static void openSettings(Context context, boolean wifi) {
        HomeButtonService.expectSettings();
        Intent amazon = new Intent("amazon.intent.action.MAINSETTINGS").addCategory("android.intent.category.MAINSETTINGS").setPackage("com.amazon.tv.launcher");
        Intent usual = new Intent(wifi ? Settings.ACTION_WIFI_SETTINGS : Settings.ACTION_SETTINGS);
        for (Intent i : wifi ? new Intent[] {usual} : new Intent[] {amazon, usual}) {
            try {
                context.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                return;
            } catch (android.content.ActivityNotFoundException | SecurityException ignored) { // the next one
            }
        }
        android.widget.Toast.makeText(context, "Impossible d'ouvrir les réglages", android.widget.Toast.LENGTH_SHORT).show();
    }

    static Intent appInfo(String pkg) {
        return new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", pkg, null));
    }

    // ---------------------------------------------------------------- hidden apps drawer

    void showHidden() {
        List<SideMenu.Item> items = new ArrayList<>();
        for (AppInfo app : hidden) items.add(new SideMenu.Item(app.name, true));
        menu.show("Applis masquées", items, 0, i -> showHiddenApp(hidden.get(i)));
    }

    private void showHiddenApp(AppInfo app) {
        List<SideMenu.Item> items = new ArrayList<>();
        items.add(new SideMenu.Item("Ouvrir", true));
        items.add(new SideMenu.Item("Remettre avec les autres", true));
        menu.show(app.name, items, 0, i -> {
            if (i == 0) host.launch(app.launchIntent);
            else edit(() -> UserApps.unhide(context, app.packageName));
        });
    }

    // ---------------------------------------------------------------- moving a dock tile

    boolean isMoving() { return moving; }

    private void startMove() {
        moving = true;
        host.setMoving(true);
    }

    /** Left/Right swap the tile with its neighbour; any other key ends the move and saves. */
    void onMoveKey(int key) {
        int delta = key == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : key == KeyEvent.KEYCODE_DPAD_RIGHT ? 1 : 0;
        if (delta == 0) {
            endMove();
            return;
        }
        int i = state.dockIdx, j = i + delta;
        if (j < 0 || j >= state.dockApps.size()) return;
        state.dockApps.add(j, state.dockApps.remove(i));
        state.dockIdx = j;
        host.refocus();
    }

    private void endMove() {
        moving = false;
        host.setMoving(false);
        List<String> pkgs = new ArrayList<>();
        for (AppInfo app : state.dockApps) pkgs.add(app.packageName);
        UserApps.setDock(context, pkgs);
        host.refocus();
    }
}
