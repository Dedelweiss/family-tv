package com.ivantrj.glasslauncher;

import java.util.Arrays;

/** Où est-ce ?: where each one has put their pawn, how far it is, and the points. */
final class GeoGame {

    static final int MOST = 5000, LIFE = 6000;
    private static final int CALM = 3; // rounds of a duel before the blows grow

    /** Where the photos come from, and how strict to be: 100 km off is little in the world, a lot in France. */
    enum Ground {
        WORLD("Le monde", 25, 1800), FRANCE("La France", 6, 220), ASIA("L'Asie", 20, 1200), TRIP("Le voyage", 25, 900);

        final String title;
        final double full, slope; // km: all the points within the first; the second is where a third is left

        Ground(String title, double full, double slope) {
            this.title = title;
            this.full = full;
            this.slope = slope;
        }

        boolean takes(GeoSpot s) { return this == WORLD || this == FRANCE && s.zone == 'F' || this == ASIA && s.zone == 'A' || this == TRIP && s.zone == 'T'; }
    }

    final Ground ground;
    final int rounds;
    final int[] scores, gained;
    final double[][] guess; // latitude, longitude; null for nobody there yet
    final boolean[] sure;   // said so; before that the pawn may still move, and counts when the time is over
    final double[] km;      // -1 without an answer
    int[] team;             // null when each plays for oneself; else the nearest pawn of a team counts
    int[] life, hurt;       // in a duel: what is left, and the blow of this round; else null
    int round;

    GeoGame(int players, Ground ground, int rounds) {
        this.ground = ground;
        this.rounds = rounds;
        scores = new int[players];
        gained = new int[players];
        guess = new double[players][];
        sure = new boolean[players];
        km = new double[players];
    }

    /** No fixed end: the best of each round takes the difference from the lives of the others. */
    GeoGame duel() {
        life = new int[scores.length];
        hurt = new int[scores.length];
        Arrays.fill(life, LIFE);
        return this;
    }

    boolean out(int player) { return life != null && life[player] == 0; }

    /** The blows grow by half each round, so that a duel always ends. */
    double force() { return 1 + .5 * Math.max(0, round + 1 - CALM); }

    /** In a duel, the scores are the rounds one has lived through. */
    private void strike() {
        int top = 0;
        for (int i = 0; i < life.length; i++) if (!out(i)) top = Math.max(top, gained[best(i)]);
        for (int i = 0; i < life.length; i++) {
            hurt[i] = out(i) ? 0 : Math.min(life[i], (int) Math.round((top - gained[best(i)]) * force()));
            life[i] -= hurt[i];
            if (!out(i)) scores[i]++;
        }
    }

    /** Nothing more to play once this round has been shown. */
    boolean finished() {
        if (life == null) return round + 1 >= rounds;
        int last = -1;
        for (int i = 0; i < life.length; i++) {
            if (out(i)) continue;
            if (last >= 0 && !Teams.same(team, last, i)) return false;
            last = i;
        }
        return true;
    }

    boolean answered() {
        for (double[] g : guess) if (g != null) return true;
        return false;
    }

    void place(int player, double lat, double lon, boolean isSure) {
        if (out(player)) return;
        if (!(Math.abs(lat) <= 85.1 && Math.abs(lon) <= 180)) return; // also refuses NaN
        guess[player] = new double[] {lat, lon};
        sure[player] = isSure;
    }

    boolean allSure() {
        for (int i = 0; i < sure.length; i++) if (!sure[i] && !out(i)) return false;
        return true;
    }

    void reveal(GeoSpot spot) {
        for (int i = 0; i < scores.length; i++) {
            km[i] = guess[i] == null ? -1 : distance(guess[i][0], guess[i][1], spot.lat, spot.lon);
            gained[i] = guess[i] == null ? 0 : points(km[i], ground);
        }
        if (life != null) strike();
        else for (int i = 0; i < scores.length; i++) scores[i] += gained[best(i)];
    }

    /** The nearest pawn of this player's team. */
    int best(int player) {
        int best = player;
        for (int i = 0; i < km.length; i++) if (Teams.same(team, i, player) && km[i] >= 0 && (km[best] < 0 || km[i] < km[best])) best = i;
        return best;
    }

    void next() {
        round++;
        clear();
    }

    /** Another photo for the same round. */
    void clear() {
        Arrays.fill(guess, null);
        Arrays.fill(sure, false);
        Arrays.fill(gained, 0);
    }

    /** The nearest of this round, or 0 when nobody answered. */
    int closest() {
        int best = 0;
        for (int i = 1; i < km.length; i++) if (km[i] >= 0 && (km[best] < 0 || km[i] < km[best])) best = i;
        return best;
    }

    static int points(double km, Ground g) { return (int) Math.round(MOST * Math.exp(-Math.max(0, km - g.full) / g.slope)); }

    static double distance(double lat1, double lon1, double lat2, double lon2) {
        double a = Math.toRadians(lat1), b = Math.toRadians(lat2), h = Math.sin((b - a) / 2), w = Math.sin(Math.toRadians(lon2 - lon1) / 2);
        return 12742 * Math.asin(Math.min(1, Math.sqrt(h * h + Math.cos(a) * Math.cos(b) * w * w)));
    }

    /** "800 m", "12 km", "1 240 km". */
    static String far(double km) {
        if (km < 0) return "rien posé";
        if (km < 1) return Math.max(1, Math.round(km * 10)) * 100 + " m";
        return BlocksPainter.points((int) Math.round(km)) + " km";
    }
}
