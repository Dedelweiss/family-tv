package com.ivantrj.glasslauncher;

import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.time.ZoneOffset;

import static org.junit.Assert.assertEquals;

public class WavePhonesTest {

    private static WavePhones phones(String... each) { return WavePhones.read("[" + String.join(",", each) + "]"); }

    private static String phone(String id, String name, long sent, long seen) {
        return "{\"id\":\"" + id + "\",\"name\":\"" + name + "\",\"sent\":" + sent + ",\"seen\":" + (seen == 0 ? "null" : seen) + "}";
    }

    @Test
    public void opensTheNamesSealedByThePhones() throws Exception { // the same one is in relay/test/relay.test.js
        String answer = "[{\"id\":\"AAAAAAAAAAAAAAAAAAAAAA\",\"name\":\"AAAAAAAAAAAAAAAA9PfACn87T_QDlTdm7ZDrdB9dgU13IwBYmoTCf8ODKA\",\"sent\":null,\"seen\":null},"
                + "{\"id\":\"BAAAAAAAAAAAAAAAAAAAAA\",\"name\":null,\"sent\":null,\"seen\":null}]";
        WavePhones p = WavePhones.open(answer.getBytes(StandardCharsets.UTF_8), new RelayLetter(RelayLetterTest.KEY));
        assertEquals("Zoé", p.people.get(0).name);
        assertEquals(1, p.nameless);
        assertEquals("Zoé", WavePhones.read(p.write()).people.get(0).name);
    }

    @Test
    public void saysWhoSawIt() {
        WavePhones before = phones(phone("a", "Ana", 5, 0), phone("b", "Bob", 5, 0), phone("c", "", 5, 0));
        assertEquals("", before.news(before));
        assertEquals("Ana a vu votre coucou", phones(phone("a", "Ana", 5, 9), phone("b", "Bob", 5, 0)).news(before));
        assertEquals("Ana et Bob ont vu votre coucou", phones(phone("a", "Ana", 5, 9), phone("b", "Bob", 5, 9)).news(before));
        assertEquals("Votre coucou a été vu", phones(phone("c", "", 5, 9)).news(before));
    }

    @Test
    public void twoPhonesOfTheSamePersonRingTogether() {
        long day = 86_400_000L, now = 20 * day + 3_600_000;
        WavePhones p = phones(phone("a", "Ana", now, 0), phone("b", "ana", now, now), phone("c", "Bob", now, 0), phone("d", "Cléo", 0, 0), phone("e", "Dan", 1, now - day));
        assertEquals(4, p.people.size());
        assertEquals(2, p.people.get(0).ids.size());
        assertEquals("vu à 01:00", WavePhones.state(p.people.get(0), now, ZoneOffset.UTC));
        assertEquals("pas encore vu", WavePhones.state(p.people.get(1), now, ZoneOffset.UTC));
        assertEquals("", WavePhones.state(p.people.get(2), now, ZoneOffset.UTC));
        assertEquals("vu hier", WavePhones.state(p.people.get(3), now, ZoneOffset.UTC));
    }
}
