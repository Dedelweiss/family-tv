package com.ivantrj.glasslauncher;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class SpotifyLinkTest {

    @Test
    public void readsASong() throws Exception {
        SpotifyLink.Track t = SpotifyLink.read("{\"is_playing\":true,\"progress_ms\":60000,\"item\":{\"id\":\"a\",\"name\":\"Song\",\"duration_ms\":200000,"
                + "\"artists\":[{\"name\":\"One\"},{\"name\":\"Two\"}],\"album\":{\"images\":[{\"url\":\"big\",\"width\":640},{\"url\":\"middle\",\"width\":300},{\"url\":\"small\",\"width\":64}]}}}");
        assertEquals("Song", t.title);
        assertEquals("One, Two", t.artist);
        assertEquals("middle", t.picture);
        assertEquals(140000, t.left);
        assertTrue(t.playing);
    }

    @Test
    public void silenceIsNoSong() throws Exception {
        assertNull(SpotifyLink.read(""));
        assertNull(SpotifyLink.read("{\"is_playing\":true,\"item\":null,\"currently_playing_type\":\"ad\"}"));
    }
}
