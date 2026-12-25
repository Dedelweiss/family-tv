package com.ivantrj.glasslauncher;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

public class ResultsTest {

    @Test
    public void ranksEachGameAndComparesPairs() {
        Results r = new Results();
        r.add("pong", new int[] {1, 2}, new int[] {2, 1});
        r.add("pong", new int[] {2, 1, 3}, new int[] {3, 2, 1});
        r.add("oie", new int[] {1, 0}, new int[] {30, 12}); // against a guest
        r.add("dessin", new int[] {1, 2}, new int[] {5, 5});
        r.add("blocs.1", new int[] {3}, new int[] {900});
        r.add("blocs.1", new int[] {1}, new int[] {400});
        r.add("blocs.1", new int[] {1}, new int[] {700});
        r = Results.read(r.write() + "rubbish\npong 1=\n");
        List<Integer> all = Arrays.asList(1, 2, 3);
        List<Results.Row> pong = r.ranking("pong", all), blocs = r.ranking("blocs", 1, all), general = r.ranking(null, all);
        assertEquals(1, pong.get(0).won);
        assertEquals(3, pong.get(2).id);
        assertEquals(3, blocs.get(0).id);
        assertEquals(700, blocs.get(1).best);
        assertEquals(1, general.get(0).id);
        assertEquals(3, general.get(0).won); // pong, the goose, and the tie; not Blocs alone
        Results.Duel d = r.duel(1, 2, null);
        assertEquals("1 1 1", d.wonA + " " + d.wonB + " " + d.tied);
        assertEquals(3, r.duels(all).size());
        assertEquals(2, r.duels(all).get(0).b);
    }

    @Test
    public void eachDifficultyHasItsOwnRanking() {
        Results r = Results.read("demineur 1=900\ndemineur.1 1=250\ndemineur.3 2=1700\ndemineur.x 1=5\n");
        r.add("demineur.1", new int[] {2}, new int[] {300});
        r = Results.read(r.write());
        List<Integer> all = Arrays.asList(1, 2);
        assertEquals(2, r.ranking("demineur", 1, all).get(0).id);
        assertEquals(1, r.ranking("demineur", 3, all).size());
        assertEquals(0, r.ranking("demineur", 0, all).size()); // played before levels were kept: forgotten
    }

    @Test
    public void aNameIsFoundAgainWhateverItsCase() {
        Family f = new Family();
        Family.Person lea = f.add(" Léa ", 3);
        assertSame(lea, f.add("léa", 0));
        assertEquals("Marie-Laure", f.add("Marie-Laure<", 1).name);
        f.people.remove(1);
        f = Family.read(f.write());
        assertEquals(3, f.find("LÉA").shape);
        assertNotEquals(2, f.add("Papi", 0).id); // a number is never given twice
        assertNull(f.add("  ", 0));
        for (int i = 0; i < 20; i++) f.add("P" + i, 0);
        assertEquals(Family.MAX, f.people.size());
    }
}
