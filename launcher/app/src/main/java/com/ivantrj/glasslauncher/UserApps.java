package com.ivantrj.glasslauncher;

import android.content.Context;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The household's choices: which apps sit in the dock, in which order, and which are
 * hidden from the grid. One package per line in dock.txt and hidden.txt (the files
 * configure.sh writes too). A file that exists wins, even empty; without one the
 * defaults from res/values/config.xml apply.
 */
final class UserApps {

    static final int DOCK_SIZE = 5;
    private static final String DOCK = "dock.txt", HIDDEN = "hidden.txt";

    private UserApps() {}

    static List<String> dock(Context c) { return read(c, DOCK, R.array.dock_packages); }

    static List<String> hidden(Context c) { return read(c, HIDDEN, R.array.hidden_default); }

    /** Puts the dock in exactly this order (after a move session). */
    static void setDock(Context c, List<String> pkgs) { write(c, DOCK, pkgs); }

    static void removeFromDock(Context c, String pkg) {
        List<String> dock = dock(c);
        if (dock.remove(pkg)) write(c, DOCK, dock);
    }

    static boolean addToDock(Context c, String pkg) {
        List<String> dock = dock(c);
        if (dock.contains(pkg) || dock.size() >= DOCK_SIZE) return false;
        dock.add(pkg);
        write(c, DOCK, dock);
        return true;
    }

    static void hide(Context c, String pkg) {
        removeFromDock(c, pkg);
        List<String> hidden = hidden(c);
        if (!hidden.contains(pkg)) hidden.add(pkg);
        write(c, HIDDEN, hidden);
    }

    static void unhide(Context c, String pkg) {
        List<String> hidden = hidden(c);
        if (hidden.remove(pkg)) write(c, HIDDEN, hidden);
    }

    private static List<String> read(Context c, String name, int defaults) {
        File file = new File(c.getFilesDir(), name);
        if (!file.isFile()) return new ArrayList<>(Arrays.asList(c.getResources().getStringArray(defaults)));
        List<String> pkgs = new ArrayList<>();
        try (BufferedReader r = new BufferedReader(new FileReader(file))) {
            for (String line; (line = r.readLine()) != null; ) {
                line = line.trim();
                if (!line.isEmpty() && !line.startsWith("#")) pkgs.add(line);
            }
        } catch (Exception ignored) {
        }
        return pkgs;
    }

    /** Write to a temporary file, then rename: a crash never leaves half a list. */
    private static void write(Context c, String name, List<String> pkgs) {
        File tmp = new File(c.getFilesDir(), name + ".tmp");
        try (FileOutputStream out = new FileOutputStream(tmp)) {
            out.write((String.join("\n", pkgs) + "\n").getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            return;
        }
        //noinspection ResultOfMethodCallIgnored
        tmp.renameTo(new File(c.getFilesDir(), name));
    }
}
