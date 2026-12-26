package com.ivantrj.glasslauncher;

import org.junit.Test;

import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class UpdatesTest {

    @Test
    public void versionsAreComparedAsNumbers() {
        assertTrue(Updates.newer("1.10", "1.9"));
        assertTrue(Updates.newer("2.0", "1.9.9"));
        assertTrue(Updates.newer("1.1.1", "1.1"));
        assertFalse(Updates.newer("1.2.0", "1.2"));
        assertFalse(Updates.newer("1.1", "1.2")); // a TV ahead of the release
        assertFalse(Updates.newer("", "1.2"));
    }

    @Test
    public void theLatestReleaseIsReadFromItsAddress() throws Exception {
        try (MockWebServer server = new MockWebServer()) {
            for (String to : new String[] {"https://github.com/a/b/releases/tag/v1.12", "https://github.com/a/b/releases", "https://github.com/a/b/releases/tag/vX'"}) {
                server.enqueue(new MockResponse().setResponseCode(302).setHeader("Location", to));
            }
            server.enqueue(new MockResponse().setResponseCode(500));
            String page = server.url("/latest").toString();
            assertEquals("1.12", Updates.latest(page));
            for (int i = 0; i < 3; i++) assertEquals("", Updates.latest(page));
        }
    }
}
