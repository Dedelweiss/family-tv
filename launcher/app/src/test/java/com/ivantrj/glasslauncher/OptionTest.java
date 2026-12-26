package com.ivantrj.glasslauncher;

import org.json.JSONObject;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;

import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class OptionTest {

    private static final String CLIENT = "0123456789abcdef0123456789abcdef";

    @Rule public final TemporaryFolder folder = new TemporaryFolder();

    @Test
    public void onlyWhatIsExpectedIsKept() {
        assertEquals("https://photos.icloud.com/shared/album/abc#Nous", Option.ALBUM.read(" https://photos.icloud.com/shared/album/abc#Nous\n"));
        assertNull(Option.ALBUM.read("https://example.com/shared/album/abc"));
        assertEquals("https://glass-relay.zoe.workers.dev", Option.RELAY.read("https://glass-relay.zoe.workers.dev/"));
        assertNull(Option.RELAY.read("http://glass-relay.zoe.workers.dev"));
        assertNull(Option.RELAY.read("https://zoe@evil.dev"));
        assertNull(Option.RELAY.read("https://a.dev/page"));
        assertEquals(CLIENT, Option.SPOTIFY.read(CLIENT));
        assertNull(Option.SPOTIFY.read(CLIENT + "0"));
        assertNull(Option.STREET.read("AIza-too-short"));
        assertNull(Option.of("../street.txt"));
        assertNull(Option.of(null));
    }

    @Test
    public void anOptionIsOnWhileItsFileIsThere() throws Exception {
        File dir = folder.getRoot();
        assertEquals(0, Option.count(dir));
        Option.STREET.write(dir, "key");
        assertTrue(Option.STREET.on(dir));
        assertEquals(1, Option.count(dir));
        assertEquals(1, dir.list().length); // nothing half written stays
        Option.STREET.off(dir);
        assertFalse(Option.STREET.on(dir));
    }

    @Test
    public void theRelayKnowsTheFamilyByAHash() throws Exception {
        String key = RelayLetter.newKey();
        assertEquals(43, key.length());
        assertNotEquals(key, RelayLetter.newKey());
        // the same as tools/relay.py for thirty-two zero bytes
        assertEquals("5692da2e2bef6417e0ec704128290dcbc6e00b6a6baca654cc03f33443fa728c", new RelayLetter("AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA").doorHash());
    }

    @Test
    public void spotifyOnlyTakesTheAnswerToItsOwnQuestion() throws Exception {
        SpotifyPairing pairing = new SpotifyPairing(CLIENT);
        String page = pairing.page(), state = page.replaceAll(".*&state=([^&]+).*", "$1");
        assertTrue(page.startsWith("https://accounts.spotify.com/authorize?"));
        assertEquals("a b", pairing.code(SpotifyPairing.BACK + "?code=a%20b&state=" + state));
        assertNull(pairing.code(SpotifyPairing.BACK + "?code=ab&state=other"));
        assertNull(pairing.code(SpotifyPairing.BACK + "?error=access_denied&state=" + state));
        assertNull(pairing.code("https://evil.dev/callback?code=ab&state=" + state));
        assertNull(pairing.code("http://not an address"));
    }

    @Test
    public void spotifyTradesTheCodeForItsKeys() throws Exception {
        try (MockWebServer server = new MockWebServer()) {
            server.enqueue(new MockResponse().setBody("{\"access_token\":\"short\",\"refresh_token\":\"long\"}"));
            server.enqueue(new MockResponse().setResponseCode(400).setBody("{\"error\":\"invalid_grant\"}"));
            SpotifyPairing pairing = new SpotifyPairing(CLIENT, server.url("/token").toString());
            JSONObject kept = new JSONObject(pairing.keys("the code"));
            assertEquals("long", kept.getString("refresh"));
            assertEquals(CLIENT, kept.getString("client"));
            assertEquals(2, kept.length());
            assertTrue(server.takeRequest().getBody().readUtf8().contains("code=the+code&"));
            try {
                pairing.keys("used");
                fail();
            } catch (java.io.IOException e) {
                assertEquals("refused", e.getMessage());
            }
        }
    }
}
