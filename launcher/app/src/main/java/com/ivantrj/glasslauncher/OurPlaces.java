package com.ivantrj.glasslauncher;

import android.content.Context;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/**
 * The places of a household, from places.txt (./configure.sh places): the cities of the home screen, and the five towns
 * of Nos villes and of the goose game. Without the file, well-known ones. A line that cannot be read is left out.
 */
final class OurPlaces {

    /** A town of the games: where it is, for its weather, and three of its places. */
    static final class Town {
        final String name, where;
        final String[] spots;

        private Town(String name, String where, String... spots) {
            this.name = name;
            this.where = where;
            this.spots = spots;
        }

        /** "à Paris", "au Havre", "aux Sables". */
        String at() { return name.startsWith("Le ") ? "au " + name.substring(3) : name.startsWith("Les ") ? "aux " + name.substring(4) : "à " + name; }
    }

    static final String FILE = "places.txt";
    static final int TOWNS = 5;
    private static final Town[] USUAL = {
            new Town("Lille", "50.633|3.059", "Grand-Place", "Vieux-Lille", "Citadelle"),
            new Town("Bordeaux", "44.840|-0.580", "Chartrons", "Saint-Michel", "Quinconces"),
            new Town("Marseille", "43.297|5.381", "Le Panier", "Vieux-Port", "La Corniche"),
            new Town("Paris", "48.853|2.349", "Canal Saint-Martin", "Montmartre", "Champs-Élysées"),
            new Town("Tokyo", "35.690|139.692", "Asakusa", "Shibuya", "Ginza")};

    private static OurPlaces current = new OurPlaces();

    final List<String> cities = new ArrayList<>(); // rows of the home screen; empty for the usual ones
    private Town[] towns = USUAL;
    String bridge = "Le pont"; // the short cut of the goose game, in the second town

    private OurPlaces() {}

    static OurPlaces now() { return current; }

    /** Reads the file again: it may have just been sent. */
    static OurPlaces load(Context c) {
        List<String> lines = new ArrayList<>();
        File file = new File(c.getFilesDir(), FILE);
        try {
            if (file.isFile()) lines = Files.readAllLines(file.toPath(), StandardCharsets.UTF_8);
        } catch (IOException ignored) { // not UTF-8, or half sent: the usual places
        }
        current = read(lines);
        EstateBoard.name(current);
        return current;
    }

    static OurPlaces read(List<String> lines) {
        OurPlaces p = new OurPlaces();
        List<Town> towns = new ArrayList<>();
        for (String raw : lines) {
            String line = raw.replaceAll("[\uFEFF\"\\\\]", "").trim(); // nothing that would break the rules, a JSON file
            int bar = line.indexOf('|');
            if (bar < 0 || line.startsWith("#")) continue;
            String kind = line.substring(0, bar).trim(), rest = line.substring(bar + 1).trim();
            String[] f = rest.split("\\s*\\|\\s*");
            if (kind.equals("ville") && Cities.valid(String.join("|", f)) && p.cities.size() < Cities.MOST) p.cities.add(String.join("|", f));
            if (kind.equals("pont") && !f[0].isEmpty()) p.bridge = f[0];
            if (kind.equals("jeu") && f.length == 6 && Cities.valid(f[0] + "|" + f[1] + "|" + f[2])) towns.add(new Town(f[0], f[1] + "|" + f[2], f[3], f[4], f[5]));
        }
        if (towns.size() == TOWNS) p.towns = towns.toArray(new Town[0]); // all five, or none
        return p;
    }

    /** From the cheapest to the dearest. */
    Town town(int i) { return towns[i]; }

    /** Where the goose game ends. */
    Town end() { return towns[TOWNS - 1]; }

    /** The towns on the way, for their weather. */
    String[] weather() {
        String[] rows = new String[TOWNS - 1];
        for (int i = 0; i < rows.length; i++) rows[i] = towns[i].name + "|" + towns[i].where;
        return rows;
    }

    /** Puts the end and the bridge of the goose game in the words of the rules, a JSON text. */
    String fill(String text) { return text.replace("{à fin}", end().at()).replace("{pont}", bridge); }
}
