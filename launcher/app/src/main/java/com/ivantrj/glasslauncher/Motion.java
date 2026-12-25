package com.ivantrj.glasslauncher;

import android.animation.TimeInterpolator;
import android.view.Choreographer;
import android.view.animation.PathInterpolator;

import java.util.ArrayList;
import java.util.List;

/**
 * Values that glide to where they are asked to go. One frame callback for the whole home
 * screen, and none at all while nothing moves.
 */
final class Motion {

    interface Frame { void onFrame(boolean stageMoved); }

    static final TimeInterpolator LINEAR = p -> p, RISE = new PathInterpolator(.2f, 1.25f, .35f, 1), SETTLE = new PathInterpolator(.3f, 0, .2f, 1),
            TRAVEL = new PathInterpolator(.65f, 0, .35f, 1), OUT = new PathInterpolator(.25f, 1, .5f, 1);

    final class Value {
        float v;
        private final boolean stage;
        private float from, to;
        private long start, length;
        private TimeInterpolator curve;
        private Runnable done;
        private boolean moving;

        private Value(float v, boolean stage) {
            this.v = to = v;
            this.stage = stage;
        }

        void go(float target, long ms, TimeInterpolator how) { go(target, ms, how, null); }

        void go(float target, long ms, TimeInterpolator how, Runnable then) {
            if (then == null && (moving ? to == target : v == target)) return;
            from = v;
            to = target;
            length = Math.max(1, ms);
            curve = how;
            done = then;
            start = 0;
            if (!moving) {
                moving = true;
                live.add(this);
            }
            wake();
        }

        void set(float target) {
            v = to = target;
            done = null;
            if (moving) live.remove(this);
            moving = false;
            stageDirty |= stage;
            wake();
        }

        /** Where it is heading, or where it already is. */
        float target() { return to; }

        boolean moving() { return moving; }
    }

    private final Frame frame;
    private final List<Value> live = new ArrayList<>();
    private boolean scheduled, stageDirty;

    Motion(Frame frame) { this.frame = frame; }

    /** {@code stage}: the big scene has to be drawn again when it moves, not only what stands in front. */
    Value value(float v, boolean stage) { return new Value(v, stage); }

    void wake() {
        if (scheduled) return;
        scheduled = true;
        Choreographer.getInstance().postFrameCallback(this::step);
    }

    private void step(long nanos) {
        scheduled = false;
        long now = nanos / 1_000_000;
        boolean stage = stageDirty;
        stageDirty = false;
        List<Runnable> finished = new ArrayList<>();
        for (Value x : new ArrayList<>(live)) {
            if (x.start == 0) x.start = now;
            float p = Math.min(1, (now - x.start) / (float) x.length);
            x.v = p == 1 ? x.to : x.from + (x.to - x.from) * x.curve.getInterpolation(p);
            stage |= x.stage;
            if (p < 1) continue;
            x.moving = false;
            live.remove(x);
            if (x.done != null) finished.add(x.done);
            x.done = null;
        }
        frame.onFrame(stage);
        for (Runnable r : finished) r.run();
        if (!live.isEmpty()) wake();
    }
}
