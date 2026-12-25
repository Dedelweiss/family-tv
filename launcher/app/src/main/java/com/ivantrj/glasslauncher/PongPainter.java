package com.ivantrj.glasslauncher;

import android.graphics.Canvas;
import android.graphics.Paint;

/** Draws a round of Pong: a table seen from above, blocks for paddles, and what the hits set off. */
final class PongPainter implements PongGame.Events {

    private static final float X = 210, Y = 116;
    private static final int TRAIL = 12;
    private static final int[] FACES = {0xFF86BD68, 0xFFEF4A26, 0xFF2E86D1, 0xFFFF8FA3, 0xFFFFC765, 0xFF7A5FE0}; // one for each kind of bonus

    private final Look look;
    private final Party party;
    private final BlocksEffects sparks;
    private final float[][] trails = new float[PongBonus.MAX_BALLS][2 * TRAIL]; // last places of each ball
    private float flash, bump;
    private String news = "";
    private int newsColor;
    private float newsLife;

    PongPainter(Look look, Party party) {
        this.look = look;
        this.party = party;
        sparks = new BlocksEffects(look);
        clear();
    }

    void clear() { for (float[] t : trails) java.util.Arrays.fill(t, -1); }

    // ---------------------------------------------------------------- what just happened

    @Override
    public void hit(int side, PongGame.Ball b) {
        flash = 1;
        Sounds.play("pong", .8f, 1 + .12f * side);
        sparks.burst(X + b.x, Y + b.y, Look.PLAYERS[side], 5, .6f);
    }

    @Override
    public void missed(int side, PongGame.Ball b) {
        bump = 22;
        Sounds.play("lifelost");
        clear();
        float x = Math.max(0, Math.min(PongGame.W, b.x)), y = Math.max(0, Math.min(PongGame.H, b.y));
        sparks.burst(X + x, Y + y, Look.PLAYERS[side], 26, 1.2f);
    }

    @Override
    public void bonus(PongBonus.Kind kind, int player) {
        news = kind.title;
        newsColor = Look.PLAYERS[player];
        newsLife = 1;
        Sounds.play("bonus");
        for (PongGame.Ball b : game.balls) sparks.burst(X + b.x, Y + b.y, FACES[kind.ordinal()], 14, 1);
    }

    // ---------------------------------------------------------------- drawing

    private PongGame game;

    void play(PongGame g) {
        game = g;
        clear();
        newsLife = 0;
    }

    void step(float dt) {
        flash = GameScreen.ease(flash, 0, dt, 90);
        bump = GameScreen.ease(bump, 0, dt, 80);
        newsLife = Math.max(0, newsLife - dt / 1700);
        sparks.step(dt);
        for (int i = 0; i < trails.length; i++) {
            float[] t = trails[i];
            System.arraycopy(t, 0, t, 2, t.length - 2);
            PongGame.Ball b = i < game.balls.size() && game.wait <= 0 ? game.balls.get(i) : null;
            t[0] = b == null ? -1 : b.x;
            t[1] = b == null ? -1 : b.y;
        }
    }

    /** {@code wins} of each player, or null when a single round decides. */
    void draw(Canvas c, int[] wins, int toWin) {
        c.save();
        c.translate(bump * (float) Math.sin(bump), bump * .5f);
        table(c);
        if (newsLife > 0) {
            look.titleFit(c, news, Look.W / 2f, Y + PongGame.H / 2f + 40 - (1 - newsLife) * 60, 130, 1300, Look.alpha(newsColor, Math.min(1, newsLife * 2) * .8f), Paint.Align.CENTER);
        }
        bonus(c);
        for (int i = 0; i < party.size(); i++) side(c, i);
        if (!game.over()) for (int i = 0; i < game.balls.size(); i++) ball(c, game.balls.get(i), trails[Math.min(i, trails.length - 1)]);
        c.restore();
        for (int i = 0; i < party.size(); i++) name(c, i, wins, toWin);
        sparks.draw(c, 0, 0, 0, 0);
    }

    private void table(Canvas c) {
        look.block(c, X, Y, PongGame.W, PongGame.H, 34, Look.SLAB);
        for (int i = 0; i < 14; i++) look.rect(c, X + PongGame.W / 2f - 3, Y + 16 + i * 61, 6, 34, Look.alpha(Look.CREAM, .22f));
        for (int s = 0; s < 4; s++) {
            if (!game.alive(s)) edge(c, s, 10, Look.alpha(Look.CREAM, .7f)); // a wall where nobody plays
            else if (game.shield[s]) edge(c, s, 14, FACES[PongBonus.Kind.SHIELD.ordinal()]);
        }
    }

    private void edge(Canvas c, int s, float thick, int color) {
        boolean up = PongGame.upright(s);
        float x = s == PongGame.RIGHT ? X + PongGame.W - thick : X, y = s == 3 ? Y + PongGame.H - thick : Y;
        look.rect(c, x, y, up ? thick : PongGame.W, up ? PongGame.H : thick, color);
    }

    private void side(Canvas c, int i) {
        if (!game.alive(i)) return;
        boolean up = PongGame.upright(i);
        float half = game.half(i), at = game.centre(i) - half;
        float x = up ? (i == PongGame.LEFT ? X : X + PongGame.W - 26) : X + at, y = up ? Y + at : i == PongGame.TOP ? Y : Y + PongGame.H - 26;
        look.block(c, x, y, up ? 26 : 2 * half, up ? 2 * half : 26, 16, Look.PLAYERS[i]);
    }

    /** Names, lives and rounds: beside the table for the left and right players, above and below for the others. */
    private void name(Canvas c, int i, int[] wins, int toWin) {
        boolean up = PongGame.upright(i);
        float nx = i == 0 ? 104 : i == 1 ? 1828 : i == 2 ? 700 : 1000, ny = up ? 470 : i == 2 ? 60 : 1050;
        if (up) {
            look.piece(c, party.pawn(i), nx, ny, 130);
            look.titleFit(c, party.names[i], nx, ny + 50, 40, 170, Look.CREAM, Paint.Align.CENTER);
        } else {
            look.titleFit(c, party.names[i], nx - 20, ny, 40, 300, Look.CREAM, Paint.Align.RIGHT);
        }
        int most = Math.max(game.rules.lives, game.lives[i]);
        float gap = up ? Math.min(28, 176f / most) : 34, start = up ? nx - most * gap / 2 + 4 : nx + 10;
        for (int l = 0; l < most; l++) {
            int color = l < game.lives[i] ? Look.PLAYERS[i] : Look.alpha(Look.INK, .5f);
            look.block(c, start + l * gap, up ? ny + 74 : ny - 26, up ? gap - 8 : 24, up ? 20 : 24, up ? 5 : 6, color);
        }
        if (wins == null) return;
        String rounds = wins[i] + " / " + toWin;
        if (up) {
            look.title(c, rounds, nx, ny + 158, 50, Look.CREAM, Paint.Align.CENTER);
            look.say(c, "manches", nx, ny + 194, 28, Look.CREAM, Paint.Align.CENTER);
        } else {
            look.title(c, rounds, start + most * gap + 24, ny, 40, Look.CREAM, Paint.Align.LEFT);
        }
    }

    private void ball(Canvas c, PongGame.Ball b, float[] trail) {
        float seen = 1;
        if (game.bonus.ghost > 0) seen = Math.max(.05f, Math.min(1, (Math.abs(b.x / PongGame.W - .5f) - .16f) * 7)); // hides in the middle
        int color = b.last < 0 ? Look.CREAM : Look.PLAYERS[b.last];
        for (int i = trail.length - 2; i >= 2; i -= 2) {
            if (trail[i] < 0) continue;
            float part = 1 - i / (float) trail.length;
            look.dot(c, X + trail[i], Y + trail[i + 1], PongGame.BALL * part * .85f, Look.alpha(color, .4f * part * seen));
        }
        look.dot(c, X + b.x + 8, Y + b.y + 12, PongGame.BALL, Look.alpha(Look.INK, .4f * seen));
        look.dot(c, X + b.x, Y + b.y, PongGame.BALL + 5 * flash, Look.alpha(Look.CREAM, seen));
    }

    // ---------------------------------------------------------------- bonuses

    private void bonus(Canvas c) {
        PongBonus b = game.bonus;
        if (b.kind == null) return;
        float in = Math.min(1, b.age / 260), out = Math.min(1, (PongBonus.STAYS - b.age) / 400);
        float s = 84 * Math.max(0, Math.min(in, out)), x = X + b.x, y = Y + b.y + 5 * (float) Math.sin(b.age / 320);
        look.block(c, x - s / 2, y - s / 2, s, s, s * .26f, FACES[b.kind.ordinal()]);
        if (s < 80) return;
        int ink = Look.readableOn(FACES[b.kind.ordinal()]);
        switch (b.kind) {
            case BIG: look.rect(c, x - 9, y - 32, 18, 64, ink); break;
            case SMALL: look.rect(c, x - 9, y - 12, 18, 24, ink); break;
            case SHIELD: look.frame(c, x - 24, y - 28, 48, 56, 9, ink); break;
            case LIFE: look.title(c, "+1", x, y + 18, 50, ink, Paint.Align.CENTER); break;
            case TWO:
                look.dot(c, x - 16, y + 8, 13, ink);
                look.dot(c, x + 16, y - 8, 13, ink);
                break;
            default:
                look.dot(c, x + 9, y, 17, Look.alpha(ink, .35f));
                look.dot(c, x - 11, y, 17, ink);
                break;
        }
    }
}
