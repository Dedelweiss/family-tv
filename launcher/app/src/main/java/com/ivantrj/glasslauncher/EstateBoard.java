package com.ivantrj.glasslauncher;

/** The board of Nos villes: 28 squares, five cities of three places, three lines. */
final class EstateBoard {

    enum Kind { GO, LAND, LINE, CARD, TAX, JAIL, REST, POLICE }

    static final class Square {
        final String name;
        final Kind kind;
        final int group, price, rent;

        Square(String name, Kind kind, int group, int price, int rent) {
            this.name = name;
            this.kind = kind;
            this.group = group;
            this.price = price;
            this.rent = rent;
        }

        boolean buyable() { return kind == Kind.LAND || kind == Kind.LINE; }
    }

    static final class Card {
        final String text;
        final int money, perHouse, perHotel, each, goTo; // goTo: a square, -1 for none
        final boolean jail, pass; // pass: leaves prison free, kept until used

        private Card(String text, int money, int perHouse, int perHotel, int each, int goTo, boolean jail, boolean pass) {
            this.text = text;
            this.money = money;
            this.perHouse = perHouse;
            this.perHotel = perHotel;
            this.each = each;
            this.goTo = goTo;
            this.jail = jail;
            this.pass = pass;
        }
    }

    static final String[] CITIES = new String[OurPlaces.TOWNS];
    static final int[] HOUSE_COST = {50, 50, 100, 150, 200};
    static final int[] LINE_RENT = {25, 50, 100};
    static final int JAIL = 9, SIZE = 28, HOTEL = 5;
    /** The bank's stock, for fifteen places: a shortage is part of the game. */
    static final int HOUSES = 22, HOTELS = 8;

    /** Rent with one to four houses, then a hotel, for each bare rent: the official scale. */
    private static final int[][] RENTS = {
            {4, 20, 60, 180, 320, 450}, {6, 30, 90, 270, 400, 550}, {8, 40, 100, 300, 450, 600}, {10, 50, 150, 450, 625, 750},
            {14, 70, 200, 550, 750, 950}, {16, 80, 220, 600, 800, 1000}, {22, 110, 330, 800, 975, 1150},
            {24, 120, 360, 850, 1025, 1200}, {28, 150, 450, 1000, 1200, 1400}, {35, 175, 500, 1100, 1300, 1500},
            {50, 200, 600, 1400, 1700, 2000}};

    static int rent(int square, int buildings) {
        for (int[] scale : RENTS) if (scale[0] == SQUARES[square].rent) return scale[buildings];
        return SQUARES[square].rent;
    }

    static final Square[] SQUARES = new Square[SIZE];
    static Card[] CARDS;

    static { name(OurPlaces.now()); }

    /** Writes the towns of the household on the board; prices and places never change. */
    static void name(OurPlaces our) {
        for (int i = 0; i < CITIES.length; i++) CITIES[i] = our.town(i).name;
        Square[] all = {
                plain("Départ", Kind.GO), land(our, 0, 0, 60, 4), plain("Carte", Kind.CARD), land(our, 0, 1, 60, 4),
                line("TER", 200), land(our, 0, 2, 80, 6), land(our, 1, 0, 100, 8), plain("Carte", Kind.CARD),
                land(our, 1, 1, 100, 8), plain("Prison", Kind.JAIL), land(our, 1, 2, 120, 10),
                land(our, 2, 0, 160, 14), line("TGV", 200), land(our, 2, 1, 180, 14), plain("Plage", Kind.REST),
                land(our, 2, 2, 200, 16), tax("Impôts", 200), land(our, 3, 0, 240, 22),
                plain("Carte", Kind.CARD), land(our, 3, 1, 260, 22), land(our, 3, 2, 280, 24), line("Avion", 200),
                tax("Bagages perdus", 100), plain("Allez en prison", Kind.POLICE), land(our, 4, 0, 320, 28),
                land(our, 4, 1, 350, 35), plain("Carte", Kind.CARD), land(our, 4, 2, 400, 50)};
        System.arraycopy(all, 0, SQUARES, 0, SIZE);
        CARDS = cards(our);
    }

    private static Card[] cards(OurPlaces our) {
        return new Card[] {
                money("La banque s'est trompée en votre faveur : recevez 150 €.", 150),
                money("Vide-grenier " + our.town(0).at() + " : recevez 80 €.", 80),
                money("Train en retard, billet remboursé : recevez 50 €.", 50),
                money("Vos crêpes remportent le concours : recevez 100 €.", 100),
                money("Facture de chauffage : payez 80 €.", -80),
                money("Stationnement interdit " + our.town(3).at() + " : payez 60 €.", -60),
                money("Les crêpes ont brûlé, la poêle aussi : payez 40 €.", -40),
                new Card("C'est votre anniversaire : chaque joueur vous donne 20 €.", 0, 0, 0, 20, -1, false, false),
                new Card("Tempête sur la côte : payez 40 € par maison et 115 € par hôtel.", 0, 40, 115, 0, -1, false, false),
                go("Un voyage vous attend " + our.town(4).at() + " ! Direction : " + SQUARES[27].name + ".", 27),
                go("Week-end " + our.town(2).at() + ". Direction : " + SQUARES[13].name + ".", 13),
                go("Vous attrapez le TGV de justesse.", 12), go("Clés oubliées à la maison : retournez au départ.", 0),
                new Card("Contrôle des billets, le vôtre a disparu : allez en prison.", 0, 0, 0, 0, -1, true, false),
                pass("Un voisin gendarme vous doit un service : sortez de prison gratuitement, quand vous voudrez."),
                pass("Le chef de gare était à l'école avec vous : gardez cette carte pour sortir de prison.")};
    }

    private static Square plain(String name, Kind kind) { return new Square(name, kind, -1, 0, 0); }

    private static Square tax(String name, int amount) { return new Square(name, Kind.TAX, -1, amount, 0); }

    private static Square land(OurPlaces our, int town, int spot, int price, int rent) { return new Square(our.town(town).spots[spot], Kind.LAND, town, price, rent); }

    private static Square line(String name, int price) { return new Square(name, Kind.LINE, -1, price, 0); }

    private static Card money(String text, int amount) { return new Card(text, amount, 0, 0, 0, -1, false, false); }

    private static Card go(String text, int square) { return new Card(text, 0, 0, 0, 0, square, false, false); }

    private static Card pass(String text) { return new Card(text, 0, 0, 0, 0, -1, false, true); }

    private EstateBoard() {}
}
