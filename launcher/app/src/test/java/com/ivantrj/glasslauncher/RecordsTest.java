package com.ivantrj.glasslauncher;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class RecordsTest {

    @Test
    public void keepsTheFiveBestInOrder() {
        Records r = new Records("");
        for (int s : new int[] {100, 500, 300, 200, 400, 600}) r.add("AAA", s);
        assertEquals("AAA 600,AAA 500,AAA 400,AAA 300,AAA 200", r.save());
        assertEquals(-1, r.place(200)); // equal to the last one: the first to do it keeps the place
        assertEquals(0, r.place(700));
        assertEquals(-1, new Records("").place(0));
    }

    @Test
    public void readsBackWhatItSavedAndSkipsDamage() {
        assertEquals("LEA 4200,Léa Rose 90", new Records("LEA 4200,oops,Léa Rose 90,X").save());
    }
}
