package com.ivantrj.glasslauncher;

import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;

/**
 * Where the focus is, and the D-pad rules that move it. From top to bottom: the music and
 * the three words of the top line, the family's note and the clocks with the family between
 * them, the row of cities, the dock, then the other apps. Left and Right never fall through to another row of apps.
 * No views here, so the rules stay deterministic and testable.
 */
final class FocusState {

    static final int TOP = 0, DOCK = 1, GRID = 2, CITY = 3, CLOCK = 4, MUSIC = 5, NOTE = 6, FAMILY = 7;
    static final int COLUMNS = 6;
    /** The city of the row above each place of the dock, and the other way round, when the row has four at most. */
    private static final int[] CITY_ABOVE = {1, 2, 3, 3, 4}, DOCK_BELOW = {0, 0, 1, 2, 4};

    final List<AppInfo> dockApps = new ArrayList<>();
    List<AppInfo> gridApps = new ArrayList<>();
    int zone = DOCK, topIdx = 0, dockIdx = 0, gridIdx = 0, cityIdx = 0;
    private final int topCount;
    private int rowCities;
    private boolean farCity, music, family;
    private String restoreGridPkg;

    FocusState(int topCount) { this.topCount = topCount; }

    /** Which cities stand on the stage: 0 is the far one, the row starts at 1. */
    void setCities(boolean far, int row) {
        farCity = far;
        rowCities = row;
        cityIdx = far ? 0 : 1;
    }

    /** The music came or went. True when the focus was on it and had to leave. */
    boolean setMusic(boolean playing) {
        music = playing;
        if (playing || zone != MUSIC) return false;
        zone = TOP;
        topIdx = 0;
        return true;
    }

    /** The figures at the foot of the clock came or went. True when the focus had to leave them. */
    boolean setFamily(boolean there) {
        family = there;
        if (there || zone != FAMILY) return false;
        zone = NOTE;
        return true;
    }

    // ---------------------------------------------------------------- moves (true = focus changed)

    boolean left() {
        switch (zone) {
            case TOP:
                if (topIdx > 0) topIdx--; else zone = music ? MUSIC : NOTE;
                return true;
            case MUSIC: zone = NOTE; return true;
            case CLOCK: zone = family ? FAMILY : NOTE; return true;
            case FAMILY:
                zone = farCity ? CITY : NOTE;
                cityIdx = farCity ? 0 : cityIdx;
                return true;
            case CITY: return moveCity(cityIdx - 1);
            case DOCK: return dockIdx > 0 && --dockIdx >= 0;
            case GRID: return gridIdx % COLUMNS > 0 && --gridIdx >= 0;
            default: return false;
        }
    }

    boolean right() {
        switch (zone) {
            case TOP: return topIdx < topCount - 1 && ++topIdx > 0;
            case MUSIC: zone = TOP; topIdx = 0; return true;
            case NOTE: case FAMILY: zone = CLOCK; return true;
            case CITY:
                if (cityIdx == 0) {
                    zone = family ? FAMILY : CLOCK;
                    return true;
                }
                return moveCity(cityIdx + 1);
            case DOCK: return dockIdx < dockApps.size() - 1 && ++dockIdx > 0;
            case GRID: return gridIdx % COLUMNS < COLUMNS - 1 && gridIdx + 1 < gridApps.size() && ++gridIdx > 0;
            default: return false;
        }
    }

    private boolean moveCity(int i) {
        if (i > rowCities || i < (farCity ? 0 : 1)) return false;
        cityIdx = i;
        return true;
    }

    boolean up() {
        switch (zone) {
            case TOP: case MUSIC: return false;
            case NOTE:
                zone = music ? MUSIC : TOP;
                topIdx = 0;
                return true;
            case CLOCK:
                zone = TOP;
                topIdx = topCount > 1 ? 1 : 0;
                return true;
            case FAMILY: zone = NOTE; return true;
            case CITY: upFromCity(); return true;
            case GRID:
                if (gridIdx >= COLUMNS) {
                    gridIdx -= COLUMNS;
                } else if (dockApps.isEmpty()) {
                    upFromDock();
                } else {
                    zone = DOCK;
                    dockIdx = Math.min(gridIdx, dockApps.size() - 1);
                }
                return true;
            default: upFromDock(); return true;
        }
    }

    private void upFromDock() {
        zone = rowCities > 0 ? CITY : CLOCK;
        cityIdx = rowCities > 4 ? Math.min(dockIdx + 1, rowCities) : Math.min(CITY_ABOVE[Math.min(dockIdx, CITY_ABOVE.length - 1)], rowCities);
    }

    private void upFromCity() {
        if (cityIdx == 1 && farCity) cityIdx = 0;
        else if (cityIdx == 2 && family) zone = FAMILY; // right above it
        else zone = cityIdx <= 1 ? NOTE : CLOCK;
    }

    boolean down() {
        switch (zone) {
            case TOP: case MUSIC: zone = CLOCK; return true;
            case NOTE:
                if (!farCity) return intoCity(1);
                zone = CITY;
                cityIdx = 0;
                return true;
            case FAMILY: return intoCity(2);
            case CLOCK: return intoCity(family ? 3 : 2);
            case CITY:
                if (cityIdx == 0) return intoCity(1);
                return intoDock(rowCities > 4 ? cityIdx - 1 : DOCK_BELOW[cityIdx]);
            case DOCK:
                if (gridApps.isEmpty()) return false;
                gridIdx = Math.min(dockIdx, gridApps.size() - 1);
                zone = GRID;
                return true;
            default:
                if (gridIdx / COLUMNS >= (gridApps.size() - 1) / COLUMNS) return false;
                // One row down; a short last row catches the focus on its last block
                gridIdx = Math.min(gridIdx + COLUMNS, gridApps.size() - 1);
                return true;
        }
    }

    private boolean intoCity(int i) {
        if (rowCities == 0) return intoDock(0);
        zone = CITY;
        cityIdx = Math.min(i, rowCities);
        return true;
    }

    private boolean intoDock(int i) {
        if (!dockApps.isEmpty()) {
            zone = DOCK;
            dockIdx = Math.min(i, dockApps.size() - 1);
        } else if (!gridApps.isEmpty()) {
            zone = GRID;
            gridIdx = 0;
        } else {
            return false;
        }
        return true;
    }

    /** Back, and Home while already home: the first app of the dock, so it is never more than two keys away. */
    boolean toDock() {
        if (dockApps.isEmpty() || zone == DOCK && dockIdx == 0) return false;
        zone = DOCK;
        dockIdx = 0;
        return true;
    }

    AppInfo focusedApp() {
        if (zone == DOCK && dockIdx < dockApps.size()) return dockApps.get(dockIdx);
        if (zone == GRID && gridIdx < gridApps.size()) return gridApps.get(gridIdx);
        return null;
    }

    // ---------------------------------------------------------------- apps and persistence

    /** New app lists: keep the focused grid app when it is still there, clamp the rest. */
    void setApps(List<AppInfo> dock, List<AppInfo> grid) {
        String gridPkg = restoreGridPkg;
        if (gridPkg == null && gridIdx < gridApps.size()) gridPkg = gridApps.get(gridIdx).packageName;
        restoreGridPkg = null;

        dockApps.clear();
        dockApps.addAll(dock);
        gridApps = grid;

        dockIdx = clamp(dockIdx, 0, dockApps.size() - 1);
        int found = -1;
        for (int i = 0; gridPkg != null && i < gridApps.size(); i++) {
            if (gridApps.get(i).packageName.equals(gridPkg)) found = i;
        }
        gridIdx = clamp(found >= 0 ? found : gridIdx, 0, gridApps.size() - 1);
        if (zone == GRID && gridApps.isEmpty()) zone = DOCK;
        if (zone == DOCK && dockApps.isEmpty()) zone = TOP;
    }

    void restore(SharedPreferences prefs) {
        zone = prefs.getInt("zone", DOCK) == GRID ? GRID : DOCK;
        dockIdx = prefs.getInt("dockIdx", 0);
        topIdx = clamp(prefs.getInt("topIdx", 0), 0, topCount - 1);
        restoreGridPkg = prefs.getString("gridPkg", null);
    }

    void save(SharedPreferences prefs) {
        SharedPreferences.Editor e = prefs.edit()
                .putInt("zone", zone)
                .putInt("dockIdx", dockIdx)
                .putInt("topIdx", topIdx);
        if (gridIdx < gridApps.size()) e.putString("gridPkg", gridApps.get(gridIdx).packageName);
        e.apply();
    }

    static int clamp(int v, int min, int max) { return max < min ? min : Math.max(min, Math.min(max, v)); }
}
