package com.ivantrj.glasslauncher;

import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Base64;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;

public class RelayLetterTest {

    static final String KEY = "AAECAwQFBgcICQoLDA0ODxAREhMUFRYXGBkaGxwdHh8", ID = "AAAAAAAAAAAAAAAAAAAAAA";
    /** Sealed by relay/public/letter.js: the same letter is in relay/test/relay.test.js. */
    private static final byte[] SEALED = Base64.getDecoder().decode("AAAAAAAAAAAAAAAA9PfMEjBkT5RODPGHOS5CTkyPlI127CatNBWrXCc=");

    @Test
    public void opensWhatThePhoneSealed() throws Exception {
        RelayLetter letter = new RelayLetter(KEY);
        assertEquals("-F3zz7xrMlP7PxBLvJxu8uuXBBoO9PmECDsFU3KbHQw", letter.door);
        assertEquals("{\"by\":\"Zoé\"}", new String(letter.open(ID, SEALED), StandardCharsets.UTF_8));
    }

    @Test
    public void refusesWhatWasChanged() throws Exception {
        RelayLetter letter = new RelayLetter(KEY);
        assertNull(letter.open("BAAAAAAAAAAAAAAAAAAAAA", SEALED));
        assertNull(new RelayLetter("B" + KEY.substring(1)).open(ID, SEALED));
        byte[] changed = SEALED.clone();
        changed[20] ^= 1;
        assertNull(letter.open(ID, changed));
        assertNull(letter.open(ID, new byte[5]));
        assertThrows(GeneralSecurityException.class, () -> new RelayLetter("AAEC"));
    }

    @Test
    public void aWrongClockIsNotBelieved() {
        long now = 1_800_000_000_000L, hour = 3_600_000;
        assertEquals(now - hour, RelayLink.when(now - hour, now));
        assertEquals(now, RelayLink.when(now + hour, now));
        assertEquals(now, RelayLink.when(0, now));
    }

    @Test
    public void sealsGreetingsLikeThePhoneExpects() throws Exception { // the same one is in relay/test/relay.test.js
        String sealed = new RelayLetter(KEY).sealWave(ID, "{\"by\":\"Zoé\"}".getBytes(StandardCharsets.UTF_8), new byte[12]);
        assertEquals("AAAAAAAAAAAAAAAA9PfMEjBkT5RODPGHOW7NF9bMYq-A7J1TkxvSf1w", sealed);
        assertNull(new RelayLetter(KEY).open(ID, Base64.getUrlDecoder().decode(sealed))); // never taken for a note
    }
}
