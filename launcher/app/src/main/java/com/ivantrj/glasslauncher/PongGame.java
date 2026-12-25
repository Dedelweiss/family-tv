package com.ivantrj.glasslauncher;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** One round of Pong for two to four, one side each, without drawing. A side whose player is out is a wall. */
final class PongGame {

    static final int W = 1500, H = 860, BALL = 16, INSET = 26;
    static final int LEFT = 0, RIGHT = 1, TOP = 2;
    private static final float FIRST_SPEED = .62f, MAX_SPEED = 1.5f, FASTER = 1.045f, WAIT = 1100; // px per ms, ms

    static final class Rules {
        int lives = 5;
        float speed = 1;
        boolean bonuses;
    }

    static final class Ball {
        float x = W / 2f, y = H / 2f, vx, vy;
        int last = -1; // who sent it back last: the bonus is theirs
    }

    /** What the screen shows and nobody plays with. */
    interface Events {
        void hit(int side, Ball ball);
        void missed(int side, Ball ball);
        void bonus(PongBonus.Kind kind, int player);
    }

    final Rules rules;
    final int[] lives;
    final float[] paddle, wanted; // 0 to 1 along the side
    final float[] size;           // 1 is the usual paddle
    final boolean[] shield;       // a wall behind the paddle, for one ball
    final List<Ball> balls = new ArrayList<>();
    final PongBonus bonus;
    final int[] places;           // 1 for the first one out, and so on
    float wait = WAIT;
    int lost = -1;                // who just missed, until the next ball leaves
    int[] team;                   // null when each plays for oneself
    int hits;                     // counts the bounces on paddles
    private final Random random;
    private final Events events;

    PongGame(int players, Rules rules, Random random, Events events) {
        this.rules = rules;
        this.random = random;
        this.events = events;
        lives = new int[players];
        java.util.Arrays.fill(lives, rules.lives);
        paddle = new float[players];
        wanted = new float[players];
        size = new float[players];
        java.util.Arrays.fill(paddle, .5f);
        java.util.Arrays.fill(wanted, .5f);
        java.util.Arrays.fill(size, 1);
        shield = new boolean[players];
        places = new int[players];
        bonus = new PongBonus(this, random);
        serve();
    }

    static boolean upright(int side) { return side < TOP; }

    float half(int side) { return (upright(side) ? 96 : 150) * size[side]; }

    /** The middle of a paddle, in pixels along its side. */
    float centre(int side) {
        float room = upright(side) ? H : W;
        return half(side) + paddle[side] * (room - 2 * half(side));
    }

    boolean alive(int side) { return side < lives.length && lives[side] > 0; }

    int alive() {
        int n = 0;
        for (int l : lives) if (l > 0) n++;
        return n;
    }

    /** Only one player left, or only one team. */
    boolean over() {
        for (int i = 0; i < lives.length; i++) if (lives[i] > 0 && !Teams.same(team, i, winner())) return false;
        return true;
    }

    int winner() {
        for (int i = 0; i < lives.length; i++) if (lives[i] > 0) return i;
        return -1;
    }

    private void serve() {
        balls.clear();
        Ball b = new Ball();
        balls.add(b);
        int to;
        do to = random.nextInt(lives.length); while (!alive(to));
        send(b, to, FIRST_SPEED * rules.speed, (random.nextFloat() - .5f) * .8f);
        wait = WAIT;
    }

    /** {@code slant} is the angle from straight ahead, towards {@code side}. */
    private void send(Ball b, int side, float speed, float slant) {
        float ahead = speed * (float) Math.cos(slant), across = speed * (float) Math.sin(slant);
        float sign = side == LEFT || side == TOP ? -1 : 1;
        b.vx = upright(side) ? sign * ahead : across;
        b.vy = upright(side) ? across : sign * ahead;
    }

    void step(float dt) {
        for (int i = 0; i < paddle.length; i++) paddle[i] = GameScreen.ease(paddle[i], wanted[i], dt, 22);
        if (over()) return;
        if (wait > 0) {
            wait -= dt;
            if (wait <= 0) lost = -1;
            return;
        }
        if (rules.bonuses) bonus.step(dt);
        int steps = 1 + (int) (dt * MAX_SPEED * rules.speed / 8);
        for (int i = 0; i < steps && wait <= 0 && !over(); i++) {
            for (Ball b : new ArrayList<>(balls)) if (balls.contains(b)) move(b, dt / steps);
        }
    }

    private void move(Ball b, float dt) {
        b.x += b.vx * dt;
        b.y += b.vy * dt;
        if (rules.bonuses) bonus.touch(b);
        if (b.vx < 0) edge(b, LEFT, b.x, b.y);
        else edge(b, RIGHT, W - b.x, b.y);
        if (!balls.contains(b) || wait > 0) return;
        if (b.vy < 0) edge(b, TOP, b.y, b.x);
        else edge(b, TOP + 1, H - b.y, b.x);
    }

    /** {@code far} from the side, {@code along} it. */
    private void edge(Ball b, int side, float far, float along) {
        if (!alive(side)) {
            if (far <= BALL) bounce(b, side);
            return;
        }
        float off = (along - centre(side)) / (half(side) + BALL);
        if (far <= INSET + BALL && far > 0 && Math.abs(off) <= 1) {
            float speed = Math.min(MAX_SPEED * rules.speed, (float) Math.hypot(b.vx, b.vy) * FASTER);
            send(b, side ^ 1, speed, off * .95f); // the opposite side
            b.last = side;
            hits++;
            events.hit(side, b);
        } else if (shield[side] && far <= BALL) {
            shield[side] = false;
            bounce(b, side);
            events.hit(side, b);
        } else if (far < -BALL * 2) {
            miss(b, side);
        }
    }

    private void miss(Ball b, int side) {
        lives[side]--;
        lost = side;
        balls.remove(b);
        if (lives[side] == 0) places[side] = lives.length - alive();
        if (over()) {
            for (int i = 0; i < lives.length; i++) if (Teams.same(team, i, winner())) places[i] = lives.length;
        } else if (balls.isEmpty()) {
            serve();
        }
        events.missed(side, b);
    }

    private static void bounce(Ball b, int side) {
        if (upright(side)) b.vx = -b.vx;
        else b.vy = -b.vy;
    }

    /** A second ball leaves from the same place, on the mirrored path. */
    void split(Ball b) {
        Ball twin = new Ball();
        twin.x = b.x;
        twin.y = b.y;
        twin.last = b.last;
        boolean sideways = Math.abs(b.vx) > Math.abs(b.vy);
        float speed = (float) Math.hypot(b.vx, b.vy), across = sideways ? b.vy : b.vx;
        if (Math.abs(across) < .25f * speed) across = .3f * speed; // straight ahead, the two would stay together
        float ahead = Math.signum(sideways ? b.vx : b.vy) * (float) Math.sqrt(speed * speed - across * across);
        b.vx = sideways ? ahead : across;
        b.vy = sideways ? across : ahead;
        twin.vx = sideways ? ahead : -across;
        twin.vy = sideways ? -across : ahead;
        balls.add(twin);
    }

    void tell(PongBonus.Kind kind, int player) { events.bonus(kind, player); }
}
