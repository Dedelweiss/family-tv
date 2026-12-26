package com.ivantrj.glasslauncher;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.json.JSONObject;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import okhttp3.Response;
import okhttp3.WebSocket;
import okhttp3.WebSocketListener;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** The line to the relay: what it says when it opens and leaves, and what it listens to. */
public class LiveLinkTest {

    private final MockWebServer relay = new MockWebServer();
    private final BlockingQueue<String> heard = new LinkedBlockingQueue<>(), looks = new LinkedBlockingQueue<>();
    private final BlockingQueue<WebSocket> lines = new LinkedBlockingQueue<>();
    private final LiveLink live = new LiveLink(() -> looks.add("look"));
    private URI address;

    @Before
    public void start() throws Exception {
        relay.start();
        address = URI.create("ws://127.0.0.1:" + relay.getPort() + "/api/live?side=tv");
    }

    @After
    public void stop() throws Exception {
        live.close(false);
        relay.shutdown();
    }

    private void welcome() {
        relay.enqueue(new MockResponse().withWebSocketUpgrade(new WebSocketListener() {
            @Override public void onOpen(WebSocket s, Response r) { lines.add(s); }
            @Override public void onMessage(WebSocket s, String text) { heard.add(text); }
            @Override public void onClosing(WebSocket s, int code, String why) { s.close(1000, null); }
        }));
    }

    private static <T> T next(BlockingQueue<T> from) throws InterruptedException { return from.poll(5, TimeUnit.SECONDS); }

    @Test
    public void showsItsPassSpeaksFirstAndListens() throws Exception {
        welcome();
        live.open(address, "pass", "hello");
        assertEquals("hello", next(heard));
        assertEquals("Bearer pass", relay.takeRequest().getHeader("Authorization"));
        WebSocket line = next(lines);
        line.send("{\"t\":\"other\"}");
        line.send("{\"t\":\"look\"}");
        assertEquals("look", next(looks));
        assertNull(looks.poll(200, TimeUnit.MILLISECONDS));
    }

    @Test
    public void saysWhyItLeaves() throws Exception {
        welcome();
        live.open(address, "pass", "hello");
        next(heard);
        live.close(true);
        assertEquals("{\"t\":\"bye\",\"why\":\"off\"}", next(heard));
        assertFalse(live.isOpen());
    }

    @Test
    public void aRefusalLeavesItReadyToTryAgain() throws Exception {
        relay.enqueue(new MockResponse().setResponseCode(401));
        live.open(address, "old", "hello");
        for (int i = 0; i < 100 && live.isOpen(); i++) Thread.sleep(50);
        assertFalse(live.isOpen());
        welcome();
        live.open(address, "pass", "hello");
        assertEquals("hello", next(heard));
        assertTrue(live.isOpen());
    }

    @Test
    public void aRelayThatCannotBeReachedIsNotAnOpenLine() throws Exception {
        live.open(URI.create("ws://127.0.0.1:1/api/live"), "pass", "hello");
        for (int i = 0; i < 100 && live.isOpen(); i++) Thread.sleep(50);
        assertFalse(live.isOpen());
    }

    @Test
    public void tellsWhoLivesHereAndNothingElse() throws Exception {
        RelayLetter letter = new RelayLetter(RelayLetterTest.KEY);
        Family family = Family.read("1 6 Zoé\n2 20 Rex\nborn 1 512\n");
        JSONObject said = new JSONObject(RelayLink.house(letter, family));
        byte[] plain = letter.open("house:" + said.getString("id"), Base64.getUrlDecoder().decode(said.getString("body")));
        JSONObject house = new JSONObject(new String(plain, StandardCharsets.UTF_8));
        assertEquals("house", said.getString("t"));
        assertEquals("[{\"figure\":\"father\",\"name\":\"Zoé\"},{\"figure\":\"labrador\",\"name\":\"Rex\"}]", sorted(house));
        assertEquals(1, house.length());
        assertTrue(said.toString().length() < 4096);
    }

    @Test
    public void sealsTheHouseLikeThePhoneExpects() throws Exception { // the same one is in relay/test/relay.test.js
        String sealed = new RelayLetter(RelayLetterTest.KEY).sealHouse(RelayLetterTest.ID, "{\"people\":[]}".getBytes(StandardCharsets.UTF_8), new byte[12]);
        assertEquals("AAAAAAAAAAAAAAAA9PfeDn0uAasD9QP4OQ_RoIw_T7hTqvzPJ48z0nI", sealed);
    }

    private static String sorted(JSONObject house) throws Exception {
        StringBuilder s = new StringBuilder("[");
        for (int i = 0; i < house.getJSONArray("people").length(); i++) {
            JSONObject p = house.getJSONArray("people").getJSONObject(i);
            s.append(i > 0 ? "," : "").append("{\"figure\":\"").append(p.getString("figure")).append("\",\"name\":\"").append(p.getString("name")).append("\"}");
        }
        return s.append("]").toString();
    }
}
