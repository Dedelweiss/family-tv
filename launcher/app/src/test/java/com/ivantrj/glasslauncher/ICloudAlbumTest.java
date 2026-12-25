package com.ivantrj.glasslauncher;

import org.junit.Test;

import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class ICloudAlbumTest {

    @Test
    public void readsTheLinksPhotosGives() {
        assertEquals("0abCDefGhiJKlmN_o-1", ICloudAlbum.idFrom("https://photos.icloud.com/shared/album/0abCDefGhiJKlmN_o-1\n"));
        assertNull(ICloudAlbum.idFrom("https://photos.icloud.com.evil.io/shared/album/0abCDefGhiJKlmNo"));
        assertNull(ICloudAlbum.idFrom("https://photos.icloud.com/shared/album/../../x"));
    }

    @Test
    public void onlyCallsApple() {
        assertTrue(ICloudAlbum.isApple("https://p141-ckdatabasews.icloud.com:443"));
        assertTrue(ICloudAlbum.isApple("https://cvws-h2.icloud-content.com/B/x"));
        assertFalse(ICloudAlbum.isApple("http://cvws.icloud-content.com/B/x"));
        assertFalse(ICloudAlbum.isApple("https://icloud.com.evil.io/x"));
    }

    @Test
    public void aPrivateAlbumIsClosedAndAStrangeServerIsRefused() throws Exception {
        try (MockWebServer server = new MockWebServer()) {
            server.enqueue(new MockResponse().setBody("{\"results\":[{\"requireAppleLogin\":true}]}"));
            server.enqueue(new MockResponse().setBody("{\"results\":[{\"zoneID\":{},\"anonymousPublicAccess\":"
                    + "{\"token\":\"t\",\"databasePartition\":\"https://evil.io\"}}]}"));
            server.start();
            ICloudAlbum album = new ICloudAlbum("0abCDefGhiJKlmNo", server.url("").toString().replaceAll("/$", ""));
            try {
                album.list(() -> false);
                fail();
            } catch (ICloudAlbum.ClosedException expected) {
            }
            try {
                album.list(() -> false);
                fail();
            } catch (java.io.IOException e) {
                assertEquals("unexpected server", e.getMessage());
            }
        }
    }
}
