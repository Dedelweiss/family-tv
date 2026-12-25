package com.ivantrj.glasslauncher;

import java.time.Instant;
import java.time.ZoneId;

/** Where the sun is over a place, and when it rises and sets there. Pure arithmetic: works without a network. */
final class Sun {

    private static final double RAD = Math.PI / 180, HORIZON = -.833; // upper limb and refraction
    private static final long MINUTE = 60_000L;

    /** Epoch milliseconds; 0 when the sun does not cross the horizon that day. */
    static final class Day {
        long start, rise, set;
    }

    private Sun() {}

    /** Altitude, then azimuth from the north, clockwise, in degrees. */
    static double[] at(long ms, double lat, double lon) {
        double d = ms / 86400e3 + 2440587.5 - 2451545;
        double g = (357.529 + .98560028 * d) * RAD, q = 280.459 + .98564736 * d;
        double l = (q + 1.915 * Math.sin(g) + .02 * Math.sin(2 * g)) * RAD, e = (23.439 - 3.6e-7 * d) * RAD;
        double ra = Math.atan2(Math.cos(e) * Math.sin(l), Math.cos(l)), dec = Math.asin(Math.sin(e) * Math.sin(l));
        double ha = ((18.697374558 + 24.06570982441908 * d) * 15 + lon) * RAD - ra, la = lat * RAD;
        double alt = Math.asin(Math.sin(la) * Math.sin(dec) + Math.cos(la) * Math.cos(dec) * Math.cos(ha));
        double az = Math.atan2(-Math.sin(ha), Math.tan(dec) * Math.cos(la) - Math.sin(la) * Math.cos(ha));
        return new double[] {alt / RAD, (az / RAD + 360) % 360};
    }

    static long midnight(long ms, ZoneId zone) {
        return Instant.ofEpochMilli(ms).atZone(zone).toLocalDate().atStartOfDay(zone).toInstant().toEpochMilli();
    }

    /** The local day around this moment, read minute by minute. */
    static Day day(long ms, double lat, double lon, ZoneId zone) {
        Day day = new Day();
        day.start = midnight(ms, zone);
        boolean was = at(day.start, lat, lon)[0] > HORIZON;
        for (int m = 1; m < 1440; m++) {
            boolean up = at(day.start + m * MINUTE, lat, lon)[0] > HORIZON;
            if (up && !was) day.rise = day.start + m * MINUTE;
            if (!up && was) day.set = day.start + m * MINUTE;
            was = up;
        }
        return day;
    }
}
