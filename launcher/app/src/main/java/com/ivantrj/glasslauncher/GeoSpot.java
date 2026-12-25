package com.ivantrj.glasslauncher;

import java.math.BigInteger;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** A photo and where it was taken: from assets/geo/photos.txt (made by tools/geo), or from the family's album. */
final class GeoSpot {

    final String title;          // on Commons, or the name of the file on the TV
    final double lat, lon;
    final String place, country; // place may be empty
    final boolean near;          // the place is only the nearest town
    final int level;             // from 1, the easiest
    final char zone;             // F France, A Asia, - elsewhere
    final String credit;
    final java.io.File file;     // already on the TV, or null

    private GeoSpot(String title, double lat, double lon, String place, String country, int level, char zone, String credit, java.io.File file) {
        this.title = title;
        this.lat = lat;
        this.lon = lon;
        near = place.startsWith("~");
        this.place = near ? place.substring(1) : place;
        this.country = country;
        this.level = level;
        this.zone = zone;
        this.credit = credit;
        this.file = file;
    }

    static GeoSpot own(java.io.File file, double lat, double lon, String place) {
        return new GeoSpot(file.getName(), lat, lon, place, "", 1, 'T', "", file);
    }

    /** The same place, from the street where the walk starts. */
    GeoSpot seen(double lat, double lon) { return new GeoSpot(title, lat, lon, near ? "~" + place : place, country, level, zone, "Vu avec Google Street View", null); }

    /** A line that cannot be read is left out. */
    static List<GeoSpot> read(List<String> lines) {
        List<GeoSpot> out = new ArrayList<>();
        for (String line : lines) {
            String[] f = line.split("\t", -1);
            if (f.length != 9 || f[0].isEmpty() || f[6].length() != 1) continue;
            try {
                double lat = Double.parseDouble(f[1]), lon = Double.parseDouble(f[2]);
                if (Math.abs(lat) > 85 || Math.abs(lon) > 180) continue;
                out.add(new GeoSpot(f[0], lat, lon, f[3], f[4], Integer.parseInt(f[5]), f[6].charAt(0), "Photo : " + f[7] + ", " + f[8], null));
            } catch (NumberFormatException ignored) {
            }
        }
        return out;
    }

    /** Several photos of one place count as one: they never come in the same round of places. */
    String group() { return country + "/" + (place.isEmpty() ? Math.round(lat) + "," + Math.round(lon) : place); }

    /** In France the list gives the department; seen from far away it is one country among others. */
    String land(boolean world) { return world && zone == 'F' ? "France" : country; }

    /** "Chambord, Loir-et-Cher", "Près de Cuzco, Pérou", "Norvège". */
    String name(boolean world) {
        String land = land(world);
        if (place.isEmpty()) return land;
        return (near ? of(place) : place) + (land.isEmpty() || place.startsWith(land) ? "" : ", " + land);
    }

    private static String of(String town) {
        if (town.startsWith("Le ")) return "Près du " + town.substring(3);
        if (town.startsWith("Les ")) return "Près des " + town.substring(4);
        return ("AEIOUYÉÈÊÀÂÎÏÔH".indexOf(town.charAt(0)) >= 0 ? "Près d'" : "Près de ") + town;
    }

    /** Commons keeps each file under the first letters of the MD5 of its name. */
    String url() {
        try {
            String name = title.replace(' ', '_');
            String hash = String.format(Locale.ROOT, "%032x", new BigInteger(1, MessageDigest.getInstance("MD5").digest(name.getBytes(StandardCharsets.UTF_8))));
            String file = URLEncoder.encode(name, "UTF-8").replace("+", "%20");
            return "https://upload.wikimedia.org/wikipedia/commons/thumb/" + hash.charAt(0) + "/" + hash.substring(0, 2) + "/" + file + "/1920px-" + file;
        } catch (java.security.GeneralSecurityException | java.io.UnsupportedEncodingException e) {
            throw new IllegalStateException(e);
        }
    }
}
