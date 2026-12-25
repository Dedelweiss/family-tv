package com.ivantrj.glasslauncher;

import android.graphics.Canvas;
import android.graphics.Paint;

/** A block at the top right of "Qui joue ?": from the remote to the phones, and back. */
final class SideBlock {

    private static final float W = 520, X = Look.W - 106 - W;

    private final String name;
    private final Runnable go;
    boolean on;

    SideBlock(String name, Runnable go) {
        this.name = name;
        this.go = go;
    }

    void paint(Look look, Canvas c) {
        int face = on ? Look.CREAM : Look.SLAB;
        look.block(c, X, on ? 88 : 98, W, 96, 20, face);
        look.titleFit(c, name, X + 30, on ? 154 : 164, 46, W - 60, Look.readableOn(face), Paint.Align.LEFT);
    }

    void press() {
        Sounds.play("ok");
        go.run();
    }
}
