package com.ivantrj.glasslauncher;

import org.junit.Before;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static com.ivantrj.glasslauncher.FocusState.CITY;
import static com.ivantrj.glasslauncher.FocusState.CLOCK;
import static com.ivantrj.glasslauncher.FocusState.DOCK;
import static com.ivantrj.glasslauncher.FocusState.GRID;
import static com.ivantrj.glasslauncher.FocusState.MUSIC;
import static com.ivantrj.glasslauncher.FocusState.NOTE;
import static com.ivantrj.glasslauncher.FocusState.TOP;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** The D-pad rules: one row per press, row ends never fall through. Five dock apps, eight others. */
public class FocusStateTest {

    private FocusState s;

    private static List<AppInfo> apps(String prefix, int n) {
        List<AppInfo> list = new ArrayList<>();
        for (int i = 0; i < n; i++) list.add(new AppInfo(prefix + i, prefix + i, prefix + i, 0, null));
        return list;
    }

    @Before
    public void setUp() {
        s = new FocusState(3);
        s.setCities(true, 4);
        s.setApps(apps("dock", 5), apps("grid", 8));
    }

    @Test
    public void dockEndsDoNotFallThrough() {
        assertFalse(s.left());
        for (int i = 0; i < 4; i++) assertTrue(s.right());
        assertFalse(s.right());
        assertEquals(4, s.dockIdx);
    }

    @Test
    public void downFromDockKeepsTheColumn() {
        s.dockIdx = 3;
        assertTrue(s.down());
        assertEquals(GRID, s.zone);
        assertEquals(3, s.gridIdx);
    }

    @Test
    public void shortLastRowCatchesFocusOnItsLastTile() {
        s.dockIdx = 3;
        s.down();
        assertTrue(s.down());
        assertEquals(7, s.gridIdx);
        assertFalse(s.down());
    }

    @Test
    public void upFromFirstGridRowReturnsToTheSameDockColumn() {
        s.dockIdx = 2;
        s.down();
        assertTrue(s.up());
        assertEquals(DOCK, s.zone);
        assertEquals(2, s.dockIdx);
    }

    @Test
    public void backReturnsToDock() {
        s.down();
        assertTrue(s.toDock());
        assertEquals(DOCK, s.zone);
        assertFalse(s.toDock());
    }

    @Test
    public void newListsKeepTheFocusedGridApp() {
        s.down();
        s.right();
        s.right(); // grid2
        List<AppInfo> grid = apps("grid", 8);
        grid.remove(0); // grid2 moves to index 1
        s.setApps(apps("dock", 5), grid);
        assertEquals("grid2", s.focusedApp().packageName);
    }

    @Test
    public void emptyGridSendsFocusBackToDock() {
        s.down();
        s.setApps(apps("dock", 5), new ArrayList<>());
        assertEquals(DOCK, s.zone);
    }

    @Test
    public void everyPlaceIsReachedAndLeft() {
        s.setMusic(true);
        java.util.Set<String> seen = new java.util.HashSet<>();
        java.util.Random dice = new java.util.Random(3);
        for (int i = 0; i < 4000; i++) {
            int d = dice.nextInt(4);
            if (d == 0) s.up(); else if (d == 1) s.down(); else if (d == 2) s.left(); else s.right();
            seen.add(s.zone + ":" + (s.zone == TOP ? s.topIdx : s.zone == CITY ? s.cityIdx : s.zone == DOCK ? s.dockIdx : s.zone == GRID ? s.gridIdx : 0));
        }
        assertEquals(3 + 5 + 8 + 5 + 3, seen.size()); // words, dock, others, cities, then clock, music and note
    }

    @Test
    public void straightUpFromTheDockReachesTheTopLine() {
        s.dockIdx = 2;
        s.up();
        assertEquals(CITY, s.zone);
        s.up();
        assertEquals(CLOCK, s.zone);
        s.up();
        assertEquals(TOP, s.zone);
        assertFalse(s.up());
    }

    @Test
    public void theLeftSideGoesThroughTheFarCityAndTheNote() {
        s.up(); // the first city of the row
        s.up();
        assertEquals(CITY, s.zone);
        assertEquals(0, s.cityIdx);
        s.up();
        assertEquals(NOTE, s.zone);
        s.up();
        assertEquals(TOP, s.zone);
        s.setMusic(true);
        assertTrue(s.left());
        assertEquals(MUSIC, s.zone);
        assertTrue(s.setMusic(false));
        assertEquals(TOP, s.zone);
    }

    @Test
    public void withoutCitiesTheDockStillLeadsToTheClock() {
        s.setCities(false, 0);
        s.up();
        assertEquals(CLOCK, s.zone);
        s.down();
        assertEquals(DOCK, s.zone);
    }

    @Test
    public void backAlwaysReachesTheFirstApp() {
        s.dockIdx = 4;
        assertTrue(s.toDock());
        assertEquals(0, s.dockIdx);
        assertFalse(s.toDock());
        s.down();
        s.right();
        assertTrue(s.toDock());
        assertEquals("dock0", s.focusedApp().packageName);
    }

    @Test
    public void theFamilyStandsBetweenTheTwoClocks() {
        s.setFamily(true);
        s.zone = CITY;
        s.cityIdx = 2;
        assertTrue(s.up());
        assertEquals(FocusState.FAMILY, s.zone);
        assertTrue(s.left());
        assertEquals(CITY, s.zone);
        assertEquals(0, s.cityIdx);
        assertTrue(s.right());
        assertEquals(FocusState.FAMILY, s.zone);
        assertTrue(s.down());
        assertEquals(2, s.cityIdx);
        s.up();
        assertTrue(s.right());
        assertEquals(CLOCK, s.zone);
        s.zone = FocusState.FAMILY;
        assertTrue(s.setFamily(false)); // taken away while chosen
        assertEquals(NOTE, s.zone);
    }
}
