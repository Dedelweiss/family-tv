package com.ivantrj.glasslauncher;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Bataille navale: two seas of ten by ten, five ships each, and who fires next. No Android here. */
final class SeaGame {

    static final int SIZE = 10, CELLS = 100, SHIPS = 5;
    static final int[] LENGTHS = {5, 4, 3, 3, 2};
    static final String[] NAMES = {"le porte-avions", "le croiseur", "le contre-torpilleur", "le sous-marin", "le torpilleur"};
    static final Power[] CRATES = {Power.BOMB, Power.RADAR, Power.CLOVER, Power.TWISTER};
    static final int REFUSED = -1, MISS = 0, HIT = 1, SUNK = 2;

    /** One side of the war: where its ships are and where it was fired at. */
    static final class Fleet {
        final int[] at = new int[SHIPS];             // the first square of each ship, -1 while it is lifted
        final boolean[] down = new boolean[SHIPS];
        final boolean[] shot = new boolean[CELLS];
        final boolean[] spotted = new boolean[CELLS];             // by the radar
        final Map<Integer, Power> crates = new HashMap<>();       // in the water, until a shell opens them

        Fleet(Random random) { mix(random); }

        void mix(Random random) {
            Arrays.fill(at, -1);
            for (int k = 0; k < SHIPS; k++) while (!place(k, random.nextInt(CELLS), random.nextBoolean())) ;
        }

        static int cell(int k, int at, boolean down, int i) { return at + i * (down ? SIZE : 1); }

        static boolean inside(int k, int at, boolean down) {
            return at >= 0 && at < CELLS && (down ? at / SIZE : at % SIZE) + LENGTHS[k] <= SIZE;
        }

        boolean fits(int k, int at, boolean down) {
            if (!inside(k, at, down)) return false;
            for (int i = 0; i < LENGTHS[k]; i++) {
                int other = ship(cell(k, at, down, i));
                if (other >= 0 && other != k) return false;
            }
            return true;
        }

        boolean place(int k, int where, boolean turned) {
            if (!fits(k, where, turned)) return false;
            at[k] = where;
            down[k] = turned;
            return true;
        }

        /** The ship on that square, or -1. */
        int ship(int cell) {
            for (int k = 0; k < SHIPS; k++) {
                if (at[k] < 0) continue;
                int dx = cell % SIZE - at[k] % SIZE, dy = cell / SIZE - at[k] / SIZE;
                if (down[k] ? dx == 0 && dy >= 0 && dy < LENGTHS[k] : dy == 0 && dx >= 0 && dx < LENGTHS[k]) return k;
            }
            return -1;
        }

        boolean sunk(int k) {
            if (at[k] < 0) return false; // lifted, to be placed elsewhere
            for (int i = 0; i < LENGTHS[k]; i++) if (!shot[cell(k, at[k], down[k], i)]) return false;
            return true;
        }

        int afloat() {
            int n = 0;
            for (int k = 0; k < SHIPS; k++) if (!sunk(k)) n++;
            return n;
        }

        /** One crate of each kind, where there is no ship: only once the fleet is in place. */
        void drop(Random random) {
            for (Power p : CRATES) {
                int cell;
                do cell = random.nextInt(CELLS); while (ship(cell) >= 0 || crates.containsKey(cell));
                crates.put(cell, p);
            }
        }

        /** A square not fired at yet, with or without a ship; -1 when there is none. */
        int free(boolean ship, Random random) {
            List<Integer> all = new ArrayList<>();
            for (int i = 0; i < CELLS; i++) if (!shot[i] && !spotted[i] && (!ship || ship(i) >= 0)) all.add(i);
            return all.isEmpty() ? -1 : all.get(random.nextInt(all.size()));
        }

        /** All that the other side may know: '.' nothing yet, '!' a ship seen by the radar, 'o' water, 'x' hit, '#' sunk. */
        char seen(int cell) {
            if (!shot[cell]) return spotted[cell] ? '!' : '.';
            int k = ship(cell);
            return k < 0 ? 'o' : sunk(k) ? '#' : 'x';
        }
    }

    final Fleet[] fleets = new Fleet[2];
    final int[] shots = new int[2], hits = new int[2];
    final boolean again; // a hit gives another shot
    int turn, winner = -1;
    Power found; // in the crate the last shell opened, or null

    SeaGame(boolean again, int first, Random random) {
        this.again = again;
        turn = first;
        for (int i = 0; i < 2; i++) fleets[i] = new Fleet(random);
    }

    /** The side whose turn it is fires at the other sea. */
    int fire(int cell) {
        Fleet f = fleets[1 - turn];
        if (winner >= 0 || cell < 0 || cell >= CELLS || f.shot[cell]) return REFUSED;
        f.shot[cell] = true;
        shots[turn]++;
        int k = f.ship(cell);
        found = f.crates.remove(cell);
        if (k >= 0) hits[turn]++;
        if (f.afloat() == 0) winner = turn;
        else if (k < 0 || !again) turn = 1 - turn;
        return k < 0 ? MISS : f.sunk(k) ? SUNK : HIT;
    }

    /** What was in the crate, for the side that fired at that square. Returns the squares touched. */
    List<Integer> open(int shooter, int cell, Power power, Random random) {
        Fleet mine = fleets[shooter], theirs = fleets[1 - shooter];
        List<Integer> out = new ArrayList<>();
        if (power == Power.CLOVER) turn = shooter;
        else if (power == Power.RADAR) {
            int seen = theirs.free(true, random);
            if (seen >= 0) theirs.spotted[seen] = true;
            if (seen >= 0) out.add(seen);
        } else if (power == Power.TWISTER) {
            int back = mine.free(false, random);
            if (back >= 0) out.add(back);
            if (back >= 0) mine.shot[back] = true;
        } else for (int d : new int[] {-SIZE, -1, 1, SIZE}) {
            int near = cell + d;
            if (near < 0 || near >= CELLS || Math.abs(d) == 1 && near / SIZE != cell / SIZE || theirs.shot[near]) continue;
            theirs.shot[near] = true;
            out.add(near);
        }
        if (theirs.afloat() == 0) winner = shooter;
        else if (mine.afloat() == 0) winner = 1 - shooter;
        return out;
    }

    /** "B4". */
    static String name(int cell) { return (char) ('A' + cell % SIZE) + "" + (cell / SIZE + 1); }
}
