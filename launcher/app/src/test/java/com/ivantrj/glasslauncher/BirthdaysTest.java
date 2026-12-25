package com.ivantrj.glasslauncher;

import org.junit.Test;

import java.time.LocalDate;

import static org.junit.Assert.assertEquals;

public class BirthdaysTest {

    private static final LocalDate MAY_12 = LocalDate.of(2027, 5, 12);

    @Test
    public void theFamilyFileKeepsTheDates() {
        Family f = Family.read("next 4\n1 7 Maman\n2 6 Papa\n3 9 Léo\nborn 1 512\nborn 3 1332\nborn 9 101\n");
        assertEquals(3, f.people.size());
        assertEquals(512, f.byId(1).born);
        assertEquals(0, f.byId(3).born); // there is no 13th month
        f.byId(2).born = 229;
        Family again = Family.read(f.write());
        assertEquals(512, again.byId(1).born);
        assertEquals(229, again.byId(2).born);
        assertEquals("Léo", again.byId(3).name);
        assertEquals(3, Family.read("next 4\n1 7 Maman\n2 6 Papa\n3 9 Léo\n").people.size()); // a file from before
    }

    @Test
    public void whoseDayItIs() {
        Family f = Family.read("1 7 Maman\n2 6 Papa\n3 9 Léo\nborn 1 512\nborn 2 512\n");
        assertEquals("Maman et Papa", Birthdays.today(f, MAY_12));
        assertEquals("", Birthdays.today(f, MAY_12.plusDays(1)));
        f.byId(3).born = 512;
        assertEquals("Maman, Papa et Léo", Birthdays.today(f, MAY_12));
        assertEquals("", Birthdays.today(Family.read(""), MAY_12));
    }

    @Test
    public void whoComesNext() {
        Family f = Family.read("1 7 Maman\n2 6 Papa\n");
        assertEquals("", Birthdays.next(f, MAY_12));
        f.byId(1).born = 101;
        assertEquals("Maman, 1er janvier", Birthdays.next(f, MAY_12));
        f.byId(2).born = 513;
        assertEquals("Papa, demain", Birthdays.next(f, MAY_12));
        assertEquals("Maman, demain", Birthdays.next(f, LocalDate.of(2026, 12, 31)));
    }

    @Test
    public void theLeapDayIsKeptEveryYear() {
        assertEquals(LocalDate.of(2027, 2, 28), Birthdays.day(229, 2027));
        assertEquals(LocalDate.of(2028, 2, 29), Birthdays.day(229, 2028));
    }
}
