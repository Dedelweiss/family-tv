package com.ivantrj.glasslauncher;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.nio.charset.StandardCharsets;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

/** Notes come from a phone on the network: only well-formed strokes get in, and they stay on the sheet. */
public class FamilyNoteTest {

    @Rule public TemporaryFolder dir = new TemporaryFolder();

    private static FamilyNote read(String s) { return FamilyNote.read(s.getBytes(StandardCharsets.UTF_8)); }

    @Test
    public void aNoteIsKeptAndReadBack() {
        FamilyNote n = read("{\"by\":\" Mamie \",\"lines\":[{\"c\":1,\"p\":[10,20,30,40]},{\"c\":0,\"p\":[5,5]}]}");
        n.at = 1234;
        n.save(dir.getRoot());
        FamilyNote back = FamilyNote.load(dir.getRoot());
        assertEquals("Mamie", back.author);
        assertEquals(1234, back.at);
        assertEquals(3, back.points);
        assertArrayEquals(new float[] {10, 20, 30, 40}, back.strokes.get(0).points, 0);
        FamilyNote.delete(dir.getRoot());
        assertNull(FamilyNote.load(dir.getRoot()));
    }

    @Test
    public void whatIsOffTheSheetIsBroughtBack() {
        FamilyNote n = read("{\"by\":\"Quelqu'un au nom interminable\",\"lines\":[{\"c\":99,\"p\":[-50,9000]}]}");
        assertNotNull(n);
        assertEquals(14, n.author.length());
        assertEquals(FamilyNote.PENS.length - 1, n.strokes.get(0).pen);
        assertArrayEquals(new float[] {0, 400}, n.strokes.get(0).points, 0);
    }

    @Test
    public void anythingElseIsRefused() {
        assertNull(read("hello"));
        assertNull(read("{\"lines\":[]}"));
        assertNull(read("{\"lines\":[{\"c\":0,\"p\":[1]}]}"));
        assertNull(read("{\"lines\":[{\"c\":0,\"p\":[1,2,3]}]}"));
        assertNull(read("{\"lines\":[{\"c\":0,\"p\":[\"a\",\"b\"]}]}"));
        assertNull(FamilyNote.load(dir.getRoot()));
    }

    @Test
    public void aPictureLivesWithTheNoteAlone() throws Exception {
        String jpeg = java.util.Base64.getEncoder().encodeToString(new byte[] {(byte) 0xFF, (byte) 0xD8, 1, 2, 3});
        FamilyNote n = FamilyNote.read(("{\"lines\":[],\"img\":\"" + jpeg + "\"}").getBytes("UTF-8"));
        java.io.File dir = java.nio.file.Files.createTempDirectory("note").toFile();
        org.junit.Assert.assertTrue(n.save(dir));
        org.junit.Assert.assertArrayEquals(n.picture, FamilyNote.load(dir).picture);
        org.junit.Assert.assertArrayEquals(new String[] {"note.json"}, dir.list()); // and nowhere among the photos
        FamilyNote.delete(dir);
        org.junit.Assert.assertEquals(0, dir.list().length);
        org.junit.Assert.assertNull(FamilyNote.read("{\"lines\":[],\"img\":\"AAAAAAAA\"}".getBytes("UTF-8")));
        org.junit.Assert.assertNull(FamilyNote.read("{\"lines\":[]}".getBytes("UTF-8")));
    }
}
