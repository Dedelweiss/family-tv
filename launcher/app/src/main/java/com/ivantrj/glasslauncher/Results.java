package com.ivantrj.glasslauncher;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Every finished game, one line each, and what they add up to: a ranking for each game, and
 * how two people stand against each other. "ahead" means a higher value in the same game.
 */
final class Results {

    static final String[] GAMES = {"villes", "oie", "pong", "dessin", "memory", "blocs", "loups", "echecs", "solitaire", "mahjong", "demineur", "billard", "navale", "chevaux", "sudoku", "poker", "huit", "bataille", "belote", "president", "lieux"};
    static final String[] TITLES = {"Nos villes", "L'oie", "Pong", "Dessin", "Memory", "Blocs", "Loups-garous", "Échecs", "Solitaire", "Mahjong", "Démineur", "Billard", "Bataille navale", "Petits chevaux", "Sudoku", "Poker", "8 américain", "Bataille", "Belote", "Président", "Où est-ce ?"};
    private static final int KEPT = 3000;

    private static final class Match {
        final String game; // without its level
        final int level;   // from 1; 0 when the game has none
        final int[] ids, values;

        Match(String saved, int[] ids, int[] values) {
            int dot = saved.indexOf('.');
            game = dot < 0 ? saved : saved.substring(0, dot);
            level = dot < 0 ? 0 : Integer.parseInt(saved.substring(dot + 1));
            this.ids = ids;
            this.values = values;
        }

        int value(int id) {
            for (int i = 0; i < ids.length; i++) if (ids[i] == id) return i;
            return -1;
        }
    }

    static final class Row {
        final int id;
        int won, played, best;

        private Row(int id) { this.id = id; }
    }

    static final class Duel {
        final int a, b, wonA, wonB, tied;

        private Duel(int a, int b, int wonA, int wonB, int tied) {
            this.a = a;
            this.b = b;
            this.wonA = wonA;
            this.wonB = wonB;
            this.tied = tied;
        }

        int played() { return wonA + wonB + tied; }
    }

    /** Alone against the clock: the best score counts, not the games won. */
    static boolean byScore(String game) { return game != null && game.matches("blocs|solitaire|mahjong|demineur|sudoku"); }

    /** The difficulties that cannot be compared, each with its own ranking; none for most games. */
    static String[] levels(String game) {
        if (!byScore(game)) return new String[0];
        switch (game) {
            case "blocs": return new String[] {"Dès le niveau 1", "Dès le 4", "Dès le 7", "Dès le 10"};
            case "solitaire": return new String[] {"Pioche 1 carte", "Pioche 3 cartes"};
            case "mahjong": return new String[] {"72 tuiles", "144 tuiles"};
            case "sudoku": return SudokuScreen.LEVELS;
            default: return MinesScreen.LEVELS;
        }
    }

    private final List<Match> matches = new ArrayList<>();

    /** "pong 3=4 7=2" or "mahjong.2 3=900": the game and its level, then who had what. Guests are 0. */
    static Results read(String saved) {
        Results r = new Results();
        for (String line : saved.split("\n")) {
            if (!line.matches("[a-z]+(\\.[1-9])?( \\d{1,6}=-?\\d{1,9})+")) continue;
            String[] p = line.split(" ");
            int[] ids = new int[p.length - 1], values = new int[p.length - 1];
            for (int i = 0; i < ids.length; i++) {
                String[] pair = p[i + 1].split("=");
                ids[i] = Integer.parseInt(pair[0]);
                values[i] = Integer.parseInt(pair[1]);
            }
            Match m = new Match(p[0], ids, values);
            if (m.level > 0 || !byScore(m.game)) r.matches.add(m); // scores from before levels were kept compare with nothing
        }
        return r;
    }

    String write() {
        StringBuilder s = new StringBuilder();
        for (Match m : matches) {
            s.append(m.game);
            if (m.level > 0) s.append('.').append(m.level);
            for (int i = 0; i < m.ids.length; i++) s.append(' ').append(m.ids[i]).append('=').append(m.values[i]);
            s.append('\n');
        }
        return s.toString();
    }

    void add(String game, int[] ids, int[] values) {
        matches.add(new Match(game, ids.clone(), values.clone()));
        if (matches.size() > KEPT) matches.remove(0);
    }

    /** For one game, or all those played against someone when {@code game} is null. Blocs ranks by best score. */
    List<Row> ranking(String game, List<Integer> people) { return ranking(game, 0, people); }

    List<Row> ranking(String game, int level, List<Integer> people) {
        List<Row> rows = new ArrayList<>();
        for (int id : people) {
            Row row = new Row(id);
            for (Match m : matches) {
                int at = m.value(id);
                if (at < 0 || (game == null ? m.ids.length < 2 : !m.game.equals(game) || m.level != level)) continue;
                int top = Integer.MIN_VALUE;
                for (int v : m.values) top = Math.max(top, v);
                row.played++;
                if (m.ids.length > 1 && m.values[at] == top) row.won++;
                row.best = Math.max(row.best, m.values[at]);
            }
            if (row.played > 0) rows.add(row);
        }
        boolean byScore = byScore(game);
        Collections.sort(rows, (a, b) -> byScore ? b.best - a.best
                : a.won != b.won ? b.won - a.won : a.played - b.played); // as many wins in fewer games is better
        return rows;
    }

    /** Between two people, in the games they both played; every game when {@code game} is null. */
    Duel duel(int a, int b, String game) {
        int wonA = 0, wonB = 0, tied = 0;
        for (Match m : matches) {
            int i = m.value(a), j = m.value(b);
            if (i < 0 || j < 0 || game != null && !m.game.equals(game)) continue;
            if (m.values[i] > m.values[j]) wonA++;
            else if (m.values[i] < m.values[j]) wonB++;
            else tied++;
        }
        return new Duel(a, b, wonA, wonB, tied);
    }

    /** Every pair that has met, the oldest rivals first. */
    List<Duel> duels(List<Integer> people) {
        List<Duel> out = new ArrayList<>();
        for (int i = 0; i < people.size(); i++) {
            for (int j = i + 1; j < people.size(); j++) {
                Duel d = duel(people.get(i), people.get(j), null);
                if (d.played() > 0) out.add(d);
            }
        }
        Collections.sort(out, (x, y) -> y.played() - x.played());
        return out;
    }
}
