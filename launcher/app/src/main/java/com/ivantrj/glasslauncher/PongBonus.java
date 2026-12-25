package com.ivantrj.glasslauncher;

import java.util.Random;

/** The bonuses of Pong: one at a time on the table, for whoever sent the ball that touches it. */
final class PongBonus {

    enum Kind {
        BIG("Raquette géante"), SMALL("Les autres rétrécissent"), SHIELD("Bouclier"), LIFE("Une vie de plus"), TWO("Balle en plus"), GHOST("Balle fantôme");

        final String title;

        Kind(String title) { this.title = title; }
    }

    static final int RADIUS = 52, MAX_BALLS = 3;
    static final float STAYS = 12_000, LASTS = 9_000, GHOST_LASTS = 5_000;

    Kind kind;          // on the table now, or null
    float x, y, age;    // ms since it came
    float ghost;        // ms left of the ball hiding in the middle
    private float next; // ms before another one comes
    private final float[] grown, shrunk; // ms left for each player
    private final PongGame game;
    private final Random random;

    PongBonus(PongGame game, Random random) {
        this.game = game;
        this.random = random;
        grown = new float[game.lives.length];
        shrunk = new float[game.lives.length];
        next = 3000;
    }

    void step(float dt) {
        ghost = Math.max(0, ghost - dt);
        for (int i = 0; i < grown.length; i++) {
            grown[i] = Math.max(0, grown[i] - dt);
            shrunk[i] = Math.max(0, shrunk[i] - dt);
            float goal = (grown[i] > 0 ? 1.65f : 1) * (shrunk[i] > 0 ? .6f : 1);
            game.size[i] = GameScreen.ease(game.size[i], goal, dt, 130);
        }
        if (kind != null) {
            age += dt;
            if (age > STAYS) clear();
        } else if ((next -= dt) <= 0) {
            put(Kind.values()[random.nextInt(Kind.values().length)]);
        }
    }

    private void put(Kind k) {
        kind = k;
        age = 0;
        x = PongGame.W * (.28f + .44f * random.nextFloat());
        y = PongGame.H * (.2f + .6f * random.nextFloat());
    }

    private void clear() {
        kind = null;
        next = 3500 + random.nextInt(3500);
    }

    void touch(PongGame.Ball b) {
        if (kind == null || b.last < 0 || Math.hypot(b.x - x, b.y - y) > RADIUS + PongGame.BALL) return;
        Kind k = kind;
        clear();
        give(k, b);
    }

    void give(Kind k, PongGame.Ball b) {
        int p = b.last;
        switch (k) {
            case BIG: grown[p] = LASTS; break;
            case SMALL: for (int i = 0; i < shrunk.length; i++) if (i != p) shrunk[i] = LASTS; break;
            case SHIELD: game.shield[p] = true; break;
            case LIFE: if (game.alive(p)) game.lives[p] = Math.min(game.rules.lives + 1, game.lives[p] + 1); break;
            case TWO: if (game.balls.size() < MAX_BALLS) game.split(b); break;
            default: ghost = GHOST_LASTS; break;
        }
        game.tell(k, p);
    }
}
