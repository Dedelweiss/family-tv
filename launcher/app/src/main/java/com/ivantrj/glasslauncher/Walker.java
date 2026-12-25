package com.ivantrj.glasslauncher;

/** A pawn on its way: which squares it is between, one hop after another. */
final class Walker {

    private static final float HOP_MS = 190;

    private int[] path = {};
    private int from;
    private float at;

    void start(int from, int[] path) {
        this.from = from;
        this.path = path;
        at = 0;
    }

    /** True once, when the pawn arrives. */
    boolean step(float dt) {
        if (!walking()) return false;
        int hop = (int) at;
        at += dt / HOP_MS;
        if ((int) at > hop) Sounds.play("step", .8f, .94f + .04f * (hop % 4));
        return !walking();
    }

    boolean walking() { return at < path.length; }

    int last() { return at < 1 ? from : path[Math.min(path.length, (int) at) - 1]; }

    int next() { return walking() ? path[(int) at] : last(); }

    /** From 0 to 1 between last() and next(). */
    float part() { return walking() ? at - (int) at : 0; }
}
