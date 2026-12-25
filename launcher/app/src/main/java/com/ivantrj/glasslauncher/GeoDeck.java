package com.ivantrj.glasslauncher;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * Which photo comes next. The TV remembers the places it has shown: one comes back only when all the others
 * of its kind have been seen, and then with another photo if there is one. A photo turned down never comes back.
 */
final class GeoDeck {

    private final File file;
    private final Set<String> places = new HashSet<>(), seen = new HashSet<>(), refused = new HashSet<>();

    GeoDeck(File file) {
        this.file = file;
        try {
            if (file.isFile()) for (String line : Files.readAllLines(file.toPath(), StandardCharsets.UTF_8)) {
                if (line.length() < 3) continue;
                (line.charAt(0) == 'L' ? places : line.charAt(0) == 'X' ? refused : seen).add(line.substring(2));
            }
        } catch (IOException ignored) { // starts afresh
        }
    }

    /** A country as often as it has places, but a large one does not take everything. {@code taken}: the photos already chosen for this game. Null when there is nothing left. */
    GeoSpot pick(Collection<GeoSpot> all, Collection<GeoSpot> taken, boolean world, Random random) {
        Set<String> names = new HashSet<>(), here = new HashSet<>(), countries = new HashSet<>();
        for (GeoSpot s : taken) {
            names.add(s.title);
            here.add(s.group());
            countries.add(s.land(world));
        }
        List<GeoSpot> open = new ArrayList<>(), fresh = new ArrayList<>(), elsewhere = new ArrayList<>();
        for (GeoSpot s : all) if (!refused.contains(s.title) && !names.contains(s.title)) open.add(s);
        for (GeoSpot s : open) if (!places.contains(s.group()) && !here.contains(s.group())) fresh.add(s);
        if (fresh.isEmpty()) { // the whole round has been made
            for (GeoSpot s : open) places.remove(s.group());
            for (GeoSpot s : open) if (!here.contains(s.group())) fresh.add(s);
        }
        if (fresh.isEmpty()) fresh = open;
        for (GeoSpot s : fresh) if (!countries.contains(s.land(world))) elsewhere.add(s);
        if (fresh.isEmpty()) return null;
        return photo(elsewhere.isEmpty() ? fresh : elsewhere, world, random);
    }

    private GeoSpot photo(List<GeoSpot> from, boolean world, Random random) {
        Map<String, Map<String, List<GeoSpot>>> map = new java.util.TreeMap<>();
        for (GeoSpot s : from) map.computeIfAbsent(s.land(world), k -> new java.util.TreeMap<>()).computeIfAbsent(s.group(), k -> new ArrayList<>()).add(s);
        double sum = 0;
        for (Map<String, List<GeoSpot>> c : map.values()) sum += Math.sqrt(c.size());
        double at = random.nextDouble() * sum;
        Map<String, List<GeoSpot>> country = null;
        for (Map<String, List<GeoSpot>> c : map.values()) {
            country = c;
            if ((at -= Math.sqrt(c.size())) < 0) break;
        }
        List<List<GeoSpot>> groups = new ArrayList<>(country.values());
        List<GeoSpot> photos = groups.get(random.nextInt(groups.size())), unseen = new ArrayList<>();
        for (GeoSpot s : photos) if (!seen.contains(s.title)) unseen.add(s);
        return unseen.isEmpty() ? photos.get(random.nextInt(photos.size())) : unseen.get(random.nextInt(unseen.size()));
    }

    void shown(GeoSpot s) {
        places.add(s.group());
        seen.add(s.title);
        save();
    }

    void refuse(GeoSpot s) {
        refused.add(s.title);
        places.remove(s.group()); // the place itself did nothing wrong
        save();
    }

    private void save() {
        StringBuilder out = new StringBuilder();
        for (Map.Entry<Character, Set<String>> e : new HashMap<>(Map.of('L', places, 'S', seen, 'X', refused)).entrySet()) for (String s : e.getValue()) out.append(e.getKey()).append(' ').append(s).append('\n');
        File fresh = new File(file.getPath() + ".new");
        try {
            Files.write(fresh.toPath(), out.toString().getBytes(StandardCharsets.UTF_8));
            Files.move(fresh.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ignored) { // the next photo tries again
        }
    }
}
