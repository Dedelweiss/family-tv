package com.ivantrj.glasslauncher;

import org.json.JSONException;
import org.json.JSONObject;
import org.junit.Test;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;

import static com.ivantrj.glasslauncher.WolfRole.*;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class WolfGameTest {

    private static WolfGame game(boolean captain, WolfRole... cards) {
        int n = cards.length;
        if (Arrays.asList(cards).contains(THIEF)) n -= 2;
        String[] names = new String[n];
        for (int i = 0; i < n; i++) names[i] = "p" + i;
        return new WolfGame(names, Arrays.asList(cards), captain, new Random(1));
    }

    /** Chance answers for everybody until that step; fails when it never comes. */
    private static void until(WolfGame g, WolfStep s) {
        for (int i = 0; i < 40; i++) {
            if (g.step == s) return;
            if (g.step == WolfStep.DEAL || g.step == WolfStep.LOVERS || g.step == WolfStep.CHARMED || g.step.silent()) g.force();
            assertTrue("stuck at " + g.step, g.finished());
            g.next();
        }
        throw new AssertionError("never " + s);
    }

    private static void all(WolfGame g, int target, int instead) {
        for (int p : g.actors()) g.answer(p, p == target ? instead : target);
    }

    private static void night(WolfGame g, int prey) {
        until(g, WolfStep.WOLVES);
        for (int p : g.actors()) g.answer(p, prey);
        g.next();
    }

    @Test
    public void wolvesMustAgreeAndMayChangeTheirMind() {
        WolfGame g = game(false, WOLF, WOLF, VILLAGER, VILLAGER, VILLAGER);
        until(g, WolfStep.WOLVES);
        g.answer(0, 2);
        g.answer(1, 3);
        assertFalse(g.finished());
        g.answer(1, 1); // not even an answer: a wolf does not eat a wolf
        g.answer(0, 3);
        assertTrue(g.finished());
        g.next();
        assertEquals(WolfStep.MORNING, g.step);
        assertFalse(g.alive[3]);
    }

    @Test
    public void theWitchHealsOnceAndPoisonsOnce() {
        WolfGame g = game(false, WOLF, WITCH, VILLAGER, VILLAGER, VILLAGER);
        night(g, 2);
        assertEquals(WolfStep.WITCH, g.step);
        assertEquals(Arrays.asList(2, WolfGame.NONE), g.options(1));
        g.answer(1, 2);
        g.answer(1, 3);
        g.next();
        assertTrue(g.alive[2]);
        assertFalse(g.alive[3]);
        until(g, WolfStep.VOTE);
        g.force();
        g.next();
        night(g, 4);
        assertTrue(g.actors().isEmpty()); // called all the same: nobody must know the potions are gone
        assertEquals(WolfStep.WITCH, g.step);
    }

    @Test
    public void loversDieTogetherAndAForbiddenPairWinsAlone() {
        WolfGame g = game(false, WOLF, CUPID, VILLAGER, VILLAGER);
        until(g, WolfStep.CUPID);
        g.answer(1, 0);
        g.answer(1, 0); // the same person twice is no couple
        assertFalse(g.finished());
        g.answer(1, 2);
        night(g, 1);
        until(g, WolfStep.VOTE);
        assertNull(g.winner());
        all(g, 3, 0);
        g.next();
        g.next();
        assertEquals(WolfStep.OVER, g.step);
        assertEquals(WolfTable.Winner.LOVERS, g.winner());
        assertTrue(g.won(0, g.winner()) && g.won(2, g.winner()) && !g.won(1, g.winner()));
    }

    @Test
    public void theHunterShootsBeforeAnyoneWins() {
        WolfGame g = game(false, WOLF, HUNTER, VILLAGER, VILLAGER);
        night(g, 1);
        g.next();
        assertEquals(WolfStep.HUNTER, g.step);
        g.answer(1, 0);
        g.next();
        assertEquals(WolfStep.NEWS, g.step);
        g.next();
        assertEquals(WolfTable.Winner.VILLAGE, g.winner());
    }

    @Test
    public void theCaptainCountsTwiceAndNamesAnHeir() {
        WolfGame g = game(true, WOLF, VILLAGER, VILLAGER, VILLAGER, VILLAGER, VILLAGER);
        night(g, 5);
        until(g, WolfStep.CAPTAIN);
        all(g, 1, 1);
        g.next();
        assertEquals(1, g.captain);
        until(g, WolfStep.VOTE);
        g.answer(0, 1);
        g.answer(2, 1);
        g.answer(1, 0);
        g.answer(3, 0);
        g.answer(4, 1);
        assertEquals(3, g.tally(true)[0]);
        g.next(); // three each: the captain's voice decides
        assertTrue(g.tie);
        assertFalse(g.alive[0]);
        g = game(true, WOLF, VILLAGER, VILLAGER, VILLAGER, VILLAGER);
        g.captain = 3;
        night(g, 3);
        g.next();
        assertEquals(WolfStep.HEIR, g.step);
        g.answer(3, 2);
        g.next();
        assertEquals(2, g.captain);
    }

    @Test
    public void theScapegoatPaysForATieAndChoosesTheVoters() {
        WolfGame g = game(false, WOLF, GOAT, VILLAGER, VILLAGER, VILLAGER, VILLAGER);
        night(g, 5);
        until(g, WolfStep.VOTE);
        int[] v = {2, 0, 0, 2, 3};
        for (int p = 0; p < 5; p++) g.answer(p, v[p]);
        g.next();
        assertFalse(g.alive[1]);
        g.next();
        assertEquals(WolfStep.GOAT, g.step);
        g.answer(1, 3);
        g.answer(1, WolfGame.NONE);
        g.next();
        night(g, 2);
        until(g, WolfStep.VOTE);
        assertEquals(Arrays.asList(3), g.actors());
    }

    @Test
    public void theElderSurvivesOnceAndTakesThePowersWithHim() {
        WolfGame g = game(false, WOLF, ELDER, SEER, VILLAGER, VILLAGER);
        until(g, WolfStep.SEER);
        g.force();
        night(g, 1);
        assertTrue(g.alive[1]);
        until(g, WolfStep.VOTE);
        all(g, 1, 2);
        g.next();
        assertTrue(g.powersLost);
        g.next();
        assertEquals(WolfStep.WOLVES, g.step); // the seer is not called any more
    }

    @Test
    public void theFoolIsSparedOnce() {
        WolfGame g = game(false, WOLF, FOOL, VILLAGER, VILLAGER, VILLAGER);
        night(g, 4);
        until(g, WolfStep.VOTE);
        all(g, 1, 2);
        g.next();
        assertTrue(g.spared && g.alive[1]);
        night(g, 3);
        until(g, WolfStep.VOTE);
        assertFalse(g.actors().contains(1));
    }

    @Test
    public void theSaviourStopsTheWolvesButNotForTheLittleGirl() {
        for (WolfRole other : new WolfRole[] {VILLAGER, GIRL}) {
            WolfGame g = game(false, WOLF, SAVIOUR, other, VILLAGER, VILLAGER);
            until(g, WolfStep.SAVIOUR);
            g.answer(1, 2);
            night(g, 2);
            assertEquals(other == VILLAGER, g.alive[2]);
        }
    }

    @Test
    public void theFatherMakesAWolfAndTheKnightTakesOneWithHim() {
        WolfGame g = game(false, FATHER, VILLAGER, VILLAGER, VILLAGER, VILLAGER);
        night(g, 2);
        assertEquals(WolfStep.FATHER, g.step);
        g.answer(0, WolfGame.YES);
        g.next();
        assertTrue(g.alive[2] && g.wolf(2));
        g = game(false, WOLF, KNIGHT, VILLAGER, WOLF, VILLAGER, VILLAGER, VILLAGER);
        night(g, 1);
        assertEquals(3, g.sick);
        until(g, WolfStep.VOTE);
        g.force();
        g.next();
        night(g, 4);
        assertFalse(g.alive[3]);
    }

    @Test
    public void theAngelWinsWhenTheFirstVoteTakesHim() {
        WolfGame g = game(false, WOLF, ANGEL, VILLAGER, VILLAGER);
        g.force();
        g.next();
        assertEquals(WolfStep.DEBATE, g.step); // the village speaks before the first night
        until(g, WolfStep.VOTE);
        all(g, 1, 2);
        g.next();
        g.next();
        assertEquals(WolfTable.Winner.ANGEL, g.winner());
    }

    @Test
    public void theThiefMustTakeAWolfWhenBothCardsAreWolves() {
        WolfGame g = game(false, THIEF, WOLF, VILLAGER, VILLAGER, WOLF, WOLF);
        until(g, WolfStep.THIEF);
        g.answer(0, WolfGame.NONE);
        assertFalse(g.finished());
        g.answer(0, 1);
        assertTrue(g.finished() && g.wolf(0));
    }

    private final Set<String> told = new TreeSet<>();

    /** Every phone can show its screen, and every way to answer has a button. */
    private static void look(WolfGame g) {
        WolfPhones phones = new WolfPhones(g, Party.of(Collections.nCopies(g.size(), null)));
        try {
            for (int p = 0; p < g.size(); p++) {
                JSONObject v = phones.view(p, 1, true, false);
                assertFalse(g.step.name(), v.getString("title").isEmpty());
                if (!g.waitsFor(p)) continue;
                assertEquals(g.step.name(), g.options(p).size(), v.getJSONArray("cast").length() + v.getJSONArray("buttons").length());
            }
        } catch (JSONException e) {
            throw new AssertionError(e);
        }
    }

    /** Every sentence the story needs is written down, and has a sound. */
    private void tell(WolfGame g, WolfStep before) {
        List<String> said = WolfStory.begin(g, before);
        if (WolfStory.end(g.step) != null) said.add(WolfStory.end(g.step));
        for (String s : said) {
            if (s.equals(WolfStory.SCENE) || !told.add(s)) continue;
            assertTrue(s, written().contains(s));
            assertTrue(s, new File("src/main/assets/voice/" + s + ".m4a").isFile());
        }
    }

    /** At the end every death is told once, with who did it and a sentence that is written and recorded. */
    private void retold(WolfGame g) {
        int dead = 0, scenes = 0;
        for (WolfTable.Death d : g.tale) {
            if (d.cause != null) dead++;
            if (d.cause != WolfTable.Cause.VOTE) assertFalse(d.scene, d.by.isEmpty());
            assertFalse(WolfTale.line(g, d), d.when.endsWith(" 0"));
        }
        assertEquals(g.size() - g.living().size(), dead);
        for (String s : WolfTale.tell(g, 0)) {
            if (s.equals(WolfStory.SCENE)) scenes++;
            else if (told.add(s)) assertTrue(s, written().contains(s) && new File("src/main/assets/voice/" + s + ".m4a").isFile());
        }
        assertEquals(g.tale.size(), scenes);
    }

    private static Set<String> written() {
        Set<String> names = new TreeSet<>();
        try {
            for (String l : Files.readAllLines(Paths.get("src/main/assets/conteur.txt"))) if (!l.startsWith("#")) names.add(l.split(" = ")[0]);
        } catch (IOException e) {
            throw new AssertionError(e);
        }
        return names;
    }

    /** Thousands of games by chance, with every card: they all end, and somebody answers for each step. */
    @Test
    public void everyGameEnds() {
        Random r = new Random(5);
        Map<WolfTable.Winner, Integer> ends = new EnumMap<>(WolfTable.Winner.class);
        for (int i = 0; i < 6000; i++) {
            WolfDeck d = new WolfDeck(4 + r.nextInt(9));
            d.preset(r.nextBoolean());
            for (int k = 0; k < 6; k++) {
                WolfRole c = WolfRole.values()[2 + r.nextInt(WolfRole.values().length - 2)];
                d.toggle(c);
                if (!d.ready()) d.toggle(c);
            }
            if (!d.ready()) continue;
            String[] names = new String[d.players];
            Arrays.fill(names, "x");
            List<WolfRole> cards = d.deal(r);
            assertEquals(d.players + (d.cards.contains(THIEF) ? 2 : 0), cards.size());
            WolfGame g = new WolfGame(names, cards, r.nextBoolean(), r);
            int steps = 0;
            WolfStep before = WolfStep.OVER;
            while (g.step != WolfStep.OVER) {
                assertTrue(d.write() + " " + g.step, steps++ < 3000);
                tell(g, before);
                look(g);
                before = g.step;
                for (int t = 0; t < 60 && !g.finished(); t++) {
                    List<Integer> who = g.actors();
                    int p = who.get(r.nextInt(who.size()));
                    List<Integer> o = g.options(p);
                    assertFalse(d.write() + " " + g.step, g.waitsFor(p) && o.isEmpty());
                    if (!o.isEmpty()) g.answer(p, o.get(r.nextInt(o.size())));
                    if (i % 10 == 0) look(g); // in the middle of an answer too
                }
                g.force();
                assertTrue(g.finished());
                g.next();
            }
            tell(g, before);
            retold(g);
            ends.merge(g.winner(), 1, Integer::sum);
        }
        assertEquals(EnumSet.allOf(WolfTable.Winner.class), ends.keySet());
        Set<String> unsaid = new TreeSet<>(written());
        unsaid.removeAll(told);
        assertEquals(new TreeSet<>(), unsaid);
    }

    @Test
    public void theUsualDecksFitAndAreKept() {
        for (int n = WolfDeck.MIN; n <= WolfDeck.MAX; n++) {
            for (boolean more : new boolean[] {false, true}) {
                WolfDeck d = new WolfDeck(n), e = new WolfDeck(n);
                d.preset(more);
                assertTrue(d.ready() && d.villagers() > 0);
                e.read(d.write());
                assertEquals(d.write(), e.write());
            }
        }
    }

    @Test
    public void theMorningDoesNotTellWhoStruck() {
        WolfGame g = new WolfGame(new String[] {"a", "b", "c", "d"}, Arrays.asList(WolfRole.VILLAGER, WolfRole.WOLF, WolfRole.VILLAGER, WolfRole.WITCH), false, new Random(1));
        g.lovers[0] = 2;
        g.lovers[1] = 3;
        g.kill(2, WolfTable.Cause.WOLVES);
        g.kill(0, WolfTable.Cause.POISON);
        g.mixNews();
        StringBuilder order = new StringBuilder();
        for (WolfTable.Death d : g.news) order.append(d.player).append(WolfDeaths.act(g, d)).append(' ');
        assertEquals("0taken 2taken 3love ", order.toString());
        g.causesShown = true;
        assertEquals("poison", WolfDeaths.act(g, g.news.get(0)));
    }
}
