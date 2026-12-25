package com.ivantrj.glasslauncher;

import org.junit.Test;

import java.util.Random;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** The leaflet's rules, one by one, then whole games played at random. */
public class EstateGameTest {

    private final EstateGame g = new EstateGame(new String[] {"Ana", "Bob", "Cléo"}, 0, new Random(1));
    private final EstateProperty p = g.property;

    private void own(int player, int... squares) { for (int s : squares) p.owner[s] = player; }

    @Test
    public void buysThenCollectsRentAndNothingOnceMortgaged() {
        g.roll(1, 2);
        g.land();
        assertEquals(3, g.offer);
        g.buy();
        assertEquals(1440, g.money[0]);
        g.next();
        g.roll(1, 2);
        g.land();
        assertEquals(1496, g.money[1]);
        p.mortgage(3);
        assertEquals(1474, g.money[0]);
        g.next();
        g.roll(1, 2);
        g.land();
        assertEquals(1500, g.money[2]);
        p.redeem(3);
        assertEquals(1441, g.money[0]); // 30 plus 10 %
    }

    @Test
    public void fourHousesThenAHotelBuiltEvenly() {
        own(0, 1, 3, 5);
        assertEquals(8, p.rent(1));
        p.build(1);
        assertFalse(p.canBuild(0, 1));
        assertFalse(p.canMortgage(0, 3));
        assertFalse(p.canTrade(5));
        p.build(3);
        p.build(5);
        for (int i = 0; i < 3; i++) for (int s : new int[] {1, 3, 5}) p.build(s);
        assertEquals(320, p.rent(1));
        assertEquals(10, p.housesLeft());
        p.build(1);
        assertEquals(450, p.rent(1));
        assertEquals(14, p.housesLeft());
        assertFalse(p.canBuild(0, 1));
        assertFalse(p.canSellBuilding(0, 3)); // the hotel first
        p.sellBuilding(1);
        assertEquals(4, p.buildings[1]);
    }

    @Test
    public void nothingToBuildWhenTheBankHasNoHouseLeft() {
        own(0, 1, 3, 5, 6, 8, 10, 11, 13, 15);
        for (int s : new int[] {1, 3, 5, 6, 8, 10}) p.buildings[s] = 4;
        assertTrue(p.housesLeft() < 0 || !p.canBuild(0, 11));
        p.buildings[10] = 2;
        assertEquals(0, p.housesLeft());
        assertFalse(p.canBuild(0, 11));
    }

    @Test
    public void prisonOpensWithADoubleACardOrMoney() {
        g.roll(1, 1);
        g.roll(1, 1);
        assertFalse(g.roll(2, 2));
        assertEquals(EstateBoard.JAIL, g.pos[0]);
        assertFalse(g.roll(1, 2));
        assertTrue(g.roll(3, 3));
        assertFalse(g.again);
        g.jail[0] = 3;
        g.passes[0] = 1;
        assertTrue(g.usePass());
        assertEquals(0, g.jail[0]);
        g.jail[0] = 1;
        int before = g.money[0];
        g.pos[0] = EstateBoard.JAIL;
        assertTrue(g.roll(1, 2)); // third miss: pays and leaves
        assertEquals(before - 50, g.money[0]);
    }

    @Test
    public void aDebtWaitsUntilEnoughIsRaised() {
        own(1, 27);
        own(0, 1, 4);
        g.money[0] = 10;
        g.pos[0] = 27;
        g.land();
        assertEquals(1, g.debts.size());
        p.mortgage(4);
        g.settle();
        assertTrue(g.debts.isEmpty());
        assertEquals(60, g.money[0]);
        assertEquals(1550, g.money[1]);
    }

    @Test
    public void theCreditorTakesEverythingAndTheBankAuctionsIt() {
        own(1, 27);
        own(0, 1, 4);
        p.mortgaged[4] = true;
        g.money[0] = 10;
        g.passes[0] = 1;
        g.pos[0] = 27;
        g.land();
        g.bankrupt();
        assertTrue(g.out[0]);
        assertEquals(1, p.owner[4]);
        assertEquals(1500, g.money[1]); // 10 received, 10 of interest on the mortgaged line
        assertEquals(1, g.passes[1]);
        g.next();
        g.money[1] = 0;
        g.pos[1] = 16;
        g.land();
        g.bankrupt();
        assertTrue(g.over());
        assertEquals(EstateGame.BANK, p.owner[27]);
        assertEquals(2, g.winner());
    }

    @Test
    public void auctionsGoToTheHighestBidder() {
        g.money[2] = 45;
        Auction a = new Auction(g, 6, 1);
        a.raise(10);
        assertEquals(2, a.who);
        a.raise(10);
        a.raise(50);
        assertEquals(1, a.who); // the third cannot follow, the second can
        a.pass();
        assertTrue(a.over());
        a.close();
        assertEquals(0, p.owner[6]);
        assertEquals(1430, g.money[0]);
        Auction none = new Auction(g, 8, 0);
        while (!none.over()) none.pass();
        none.close();
        assertEquals(EstateGame.BANK, p.owner[8]);
    }

    @Test
    public void swapsPlacesAndCash() {
        own(0, 1);
        own(1, 27);
        assertTrue(p.trade(0, 27, 1, 300));
        assertEquals(0, p.owner[27]);
        assertEquals(1, p.owner[1]);
        assertEquals(1200, g.money[0]);
        assertFalse(p.trade(2, 27, -1, 5000));
    }

    @Test
    public void aSavedGameComesBackTheSame() {
        own(1, 4, 27);
        p.buildings[1] = 5;
        p.mortgaged[4] = true;
        g.round = 7;
        EstateGame back = EstateSave.read(EstateSave.write(g), new Random(1));
        assertNotNull(back);
        assertEquals(EstateSave.write(g), EstateSave.write(back));
        assertEquals("Cléo", back.names[2]);
        assertNull(EstateSave.read("2 0 1", new Random(1)));
        assertNull(EstateSave.read("", new Random(1)));
    }

    @Test
    public void randomGamesStaySound() {
        int ended = 0;
        for (int seed = 0; seed < 150; seed++) {
            Random r = new Random(seed);
            EstateGame g = new EstateGame(new String[] {"a", "b", "c", "d"}, 200, r);
            for (int turns = 0; !g.over(); turns++) {
                assertTrue(turns < 5000);
                playTurn(g, r);
                for (int m : g.money) assertTrue(m >= 0);
                assertTrue(g.property.housesLeft() >= 0 && g.property.hotelsLeft() >= 0);
                g.next();
            }
            if (g.alive() == 1) ended++;
        }
        assertTrue("most games end by ruin: " + ended, ended > 60);
    }

    private static void playTurn(EstateGame g, Random r) {
        for (int at : g.property.ownedBy(g.turn)) while (g.money[g.turn] > 350 && g.property.canBuild(g.turn, at)) g.property.build(at);
        if (g.round > 25 && r.nextInt(4) == 0) { // someone trades from time to time
            int at = r.nextInt(EstateBoard.SIZE);
            if (g.property.canTrade(at) && g.property.owner[at] != g.turn) g.property.trade(g.turn, at, -1, 100);
        }
        if (g.roll(1 + r.nextInt(6), 1 + r.nextInt(6))) {
            pay(g, r);
            if (g.out[g.turn]) return;
            g.land();
            pay(g, r);
            if (g.goTo >= 0) {
                g.travel(g.goTo);
                g.land();
                pay(g, r);
            }
            if (g.offer >= 0 && g.money[g.turn] >= EstateBoard.SQUARES[g.offer].price) g.buy();
            else if (g.offer >= 0) auction(g, g.offer, r);
        }
    }

    private static void pay(EstateGame g, Random r) {
        while (!g.debts.isEmpty()) {
            if (!g.property.raiseCash(g.debts.peek().from)) g.bankrupt();
            g.settle();
        }
        while (!g.toAuction.isEmpty()) auction(g, g.toAuction.remove(), r);
    }

    private static void auction(EstateGame g, int square, Random r) {
        int first = g.turn;
        while (g.out[first]) first = (first + 1) % 4;
        Auction a = new Auction(g, square, first);
        while (!a.over()) {
            if (a.canRaise(10) && r.nextInt(3) > 0) a.raise(10);
            else a.pass();
        }
        a.close();
    }
}
