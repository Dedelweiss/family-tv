package com.ivantrj.glasslauncher;

import android.graphics.Bitmap;

/** Where the places of a game come from, one after the other: photos on the TV, or streets to walk on the phones. */
abstract class GeoSource {

    interface Listener {
        /** One more is ready, or {@code trouble}: none can be had now. */
        void onGeoPlace(boolean trouble);
    }

    static final class Ready {
        final GeoSpot spot;
        final Bitmap picture; // null for a walk

        Ready(GeoSpot spot, Bitmap picture) {
            this.spot = spot;
            this.picture = picture;
        }
    }

    /** The next place, or null while it is on its way. */
    abstract Ready take();

    /** This place never comes back. */
    abstract void refuse(GeoSpot s);

    abstract void restart();

    abstract void fetch();

    abstract void close();
}
