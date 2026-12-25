package com.ivantrj.glasslauncher;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/** Mahjong solitaire: take two alike tiles, each free on its left or on its right, until none is left. */
final class MahjongGame {

    static final class Tile {
        final int x, y, z; // in half tiles, so that one can sit between two others
        int face;
        boolean gone;

        private Tile(int x, int y, int z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }
    }

    final List<Tile> tiles = new ArrayList<>(); // from the back to the front, the lowest first
    final int columns, rows, faces;
    private final Random random;
    private final List<Tile> taken = new ArrayList<>(); // two by two, to take back

    /** The large piles have 144 tiles, the small ones 72. Faces come back when there are few of them. */
    MahjongGame(boolean large, int shape, int faces, Random random) {
        this.faces = faces;
        this.random = random;
        columns = large ? 15 : 10;
        rows = large ? 8 : 5;
        for (int[] r : MahjongShapes.rows(large, shape)) for (int i = 2; i < r.length; i += 2) for (int k = 0; k < r[i + 1]; k++) tiles.add(new Tile(r[i] + 2 * k, r[1], r[0]));
        tiles.sort((a, b) -> a.z != b.z ? a.z - b.z : a.y != b.y ? a.y - b.y : b.x - a.x);
        List<Integer> pairs = new ArrayList<>();
        for (int i = 0; i < tiles.size() / 2; i++) pairs.add(i % faces);
        while (!deal(pairs)) ;
    }

    // ---------------------------------------------------------------- playing

    boolean free(Tile t) {
        if (t.gone) return false;
        boolean left = false, right = false;
        for (Tile o : tiles) {
            if (o.gone || Math.abs(o.y - t.y) > 1) continue;
            if (o.z == t.z + 1 && Math.abs(o.x - t.x) < 2) return false;
            if (o.z == t.z) {
                left |= o.x == t.x - 2;
                right |= o.x == t.x + 2;
            }
        }
        return !left || !right;
    }

    List<Tile> free() {
        List<Tile> out = new ArrayList<>();
        for (Tile t : tiles) if (free(t)) out.add(t);
        return out;
    }

    int left() { return tiles.size() - taken.size(); }

    boolean take(Tile a, Tile b) {
        if (a == b || a.face != b.face || !free(a) || !free(b)) return false;
        a.gone = b.gone = true;
        taken.add(a);
        taken.add(b);
        return true;
    }

    boolean takeBack() {
        if (taken.isEmpty()) return false;
        for (int i = 0; i < 2; i++) taken.remove(taken.size() - 1).gone = false;
        return true;
    }

    /** Two tiles that can go, or null when the game is stuck. */
    Tile[] hint() {
        List<Tile> f = free();
        for (int i = 0; i < f.size(); i++) for (int j = i + 1; j < f.size(); j++) if (f.get(i).face == f.get(j).face) return new Tile[] {f.get(i), f.get(j)};
        return null;
    }

    // ---------------------------------------------------------------- dealing

    /** The faces left change places, in a way that can be finished; false when the shape no longer allows it. */
    boolean shuffle() {
        List<Integer> pairs = new ArrayList<>(), count = new ArrayList<>(Collections.nCopies(faces, 0));
        for (Tile t : tiles) if (!t.gone) count.set(t.face, count.get(t.face) + 1);
        for (int f = 0; f < faces; f++) for (int k = count.get(f) / 2; k > 0; k--) pairs.add(f);
        for (int tries = 0; tries < 200; tries++) if (deal(pairs)) return true;
        return false;
    }

    /** Plays the game backwards: takes any two free tiles, and only then gives them their face. */
    private boolean deal(List<Integer> pairs) {
        Collections.shuffle(pairs, random);
        List<Tile> here = new ArrayList<>();
        for (Tile t : tiles) if (!t.gone) here.add(t);
        List<Tile> order = new ArrayList<>();
        while (order.size() < here.size()) {
            List<Tile> f = free();
            if (f.size() < 2) break;
            for (int i = 0; i < 2; i++) {
                Tile t = f.remove(random.nextInt(f.size()));
                t.gone = true;
                order.add(t);
            }
        }
        for (Tile t : order) t.gone = false;
        if (order.size() < here.size()) return false;
        for (int i = 0; i < order.size(); i++) order.get(i).face = pairs.get(i / 2);
        return true;
    }
}
