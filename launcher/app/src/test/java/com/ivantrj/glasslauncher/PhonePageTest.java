package com.ivantrj.glasslauncher;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class PhonePageTest {

    @Test
    public void onlyTheControllersFilesAreServed() {
        assertEquals("phone/index.html", PhonePage.file("/"));
        assertEquals("pieces/goose4.webp", PhonePage.file("/pieces/goose4.webp"));
        assertEquals("phone/pads.js", PhonePage.file("/pads.js"));
        assertEquals("phone/pool.js", PhonePage.file("/pool.js"));
        assertEquals("rules.json", PhonePage.file("/rules.json"));
        assertEquals("geo/map.json", PhonePage.file("/geo/map.json"));
        assertNull(PhonePage.file("/geo/photos.txt")); // it says where every photo was taken
        assertEquals("phone/village.js", PhonePage.file("/village.js"));
        assertEquals("phone/walk.html", PhonePage.file("/walk.html"));
        assertEquals("phone/street.js", PhonePage.file("/street.js"));
        assertNull(PhonePage.file("/street.txt")); // the key
        for (String p : new String[] {"/../album.txt", "/pieces/../mots.txt", "/gages.txt", "/fonts/", "//", "/pieces/goose4.webp/..", "/phone/index.html"}) assertNull(p, PhonePage.file(p));
    }
}
