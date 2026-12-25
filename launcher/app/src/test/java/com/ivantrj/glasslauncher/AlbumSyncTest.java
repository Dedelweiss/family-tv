package com.ivantrj.glasslauncher;

import org.junit.Test;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.BooleanSupplier;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/** The local copy follows the album, and an outage never empties the slideshow. */
public class AlbumSyncTest {

    private static final class MemoryShelf implements AlbumSync.Shelf {
        final Set<String> kept = new TreeSet<>();
        @Override public Set<String> names() { return new TreeSet<>(kept); }
        @Override public boolean add(String name, byte[] data) { return kept.add(name); }
        @Override public void remove(String name) { kept.remove(name); }
    }

    private static final class FakeAlbum implements AlbumSync.Source {
        final Map<String, String> photos = new LinkedHashMap<>();
        boolean down, imagesDown;
        int downloads;

        FakeAlbum(String... names) { for (String n : names) photos.put(n, n); }

        @Override public Map<String, String> list(BooleanSupplier cancelled) throws IOException {
            if (down) throw new IOException();
            return photos;
        }

        @Override public byte[] image(String url) throws IOException {
            downloads++;
            if (imagesDown || url.equals("broken")) throw new IOException();
            return new byte[0];
        }
    }

    private final MemoryShelf shelf = new MemoryShelf();

    private boolean sync(FakeAlbum album, int max) throws Exception { return new AlbumSync(album, shelf, max).run(() -> false); }

    private void assertKept(String... names) { assertEquals(new TreeSet<>(java.util.Arrays.asList(names)), shelf.kept); }

    @Test
    public void downloadsOnlyWhatIsNewAndDropsWhatLeft() throws Exception {
        shelf.kept.addAll(java.util.Arrays.asList("gone", "a"));
        FakeAlbum album = new FakeAlbum("a", "b");
        assertTrue(sync(album, 300));
        assertKept("a", "b");
        assertEquals(1, album.downloads);
    }

    @Test
    public void anEmptiedAlbumEmptiesTheTv() throws Exception {
        shelf.kept.add("a");
        sync(new FakeAlbum(), 300);
        assertKept();
    }

    @Test
    public void anOutageKeepsThePhotos() throws Exception {
        shelf.kept.add("a");
        FakeAlbum album = new FakeAlbum("a", "b");
        album.imagesDown = true;
        try {
            sync(album, 300);
            fail();
        } catch (IOException expected) {
        }
        album.down = true;
        try {
            sync(album, 300);
            fail();
        } catch (IOException expected) {
        }
        assertKept("a");
    }

    @Test
    public void oneBrokenPhotoDoesNotStopTheOthers() throws Exception {
        assertTrue(sync(new FakeAlbum("broken", "a"), 300));
        assertKept("a");
    }

    @Test
    public void stopsAtTheLimitAndWhenCancelled() throws Exception {
        sync(new FakeAlbum("a", "b", "c"), 2);
        assertKept("a", "b");
        assertFalse(new AlbumSync(new FakeAlbum("a", "b", "c"), shelf, 300).run(() -> true));
        assertKept("a", "b");
    }
}
