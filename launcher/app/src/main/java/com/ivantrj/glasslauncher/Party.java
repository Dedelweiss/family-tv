package com.ivantrj.glasslauncher;

import java.util.ArrayList;
import java.util.List;

/** Who plays: names, pawns, and the phones when there are some. Player n has colour n. */
final class Party {

    static final String[] SHAPES = {"lighthouse", "sailboat", "train", "crepe", "suitcase", "umbrella",
            "father", "mother", "daughter", "son", "tuxedo", "tabby", "yorkie", "angelcat", "angelrabbit",
            "grandpa", "granny", "baby", "ginger", "greycat", "labrador", "hens", "turtles"}; // the numbers are kept: add at the end

    final String[] names;
    final int[] shapes, ids; // ids: who they are in the family, 0 for a guest
    final Room room;         // null when the remote goes round
    int[] team;              // of each player; null when each plays for oneself

    private Party(String[] names, int[] shapes, int[] ids, Room room) {
        this.names = names;
        this.shapes = shapes;
        this.ids = ids;
        this.room = room;
    }

    /** With the remote; null stands for a guest. */
    static Party of(List<Family.Person> people) {
        int n = people.size(), guests = 0;
        Party p = new Party(new String[n], new int[n], new int[n], null);
        for (int i = 0; i < n; i++) {
            Family.Person who = people.get(i);
            p.names[i] = who != null ? who.name : ++guests == 1 ? "Invité" : "Invité " + guests;
            p.shapes[i] = who != null ? who.shape : i % SHAPES.length;
            p.ids[i] = who != null ? who.id : 0;
        }
        return p;
    }

    /** A saved game goes on with the remote. */
    static Party resumed(Family family, String[] names, int[] shapes) { return new Party(names, shapes, ids(family, names), null); }

    private static int[] ids(Family family, String[] names) {
        int[] ids = new int[names.length];
        for (int i = 0; i < ids.length; i++) {
            Family.Person p = family.find(names[i]);
            ids[i] = p == null ? 0 : p.id;
        }
        return ids;
    }

    static Party phones(Room room) {
        room.close();
        int n = room.seats.size();
        String[] names = new String[n];
        int[] shapes = new int[n];
        for (int i = 0; i < n; i++) {
            names[i] = room.seats.get(i).name;
            shapes[i] = room.seats.get(i).shape;
        }
        return new Party(names, shapes, ids(room.join(names, shapes), names), room);
    }

    /** The same phones as in the saved game sit where they were; the others take the empty chairs. */
    Party seatedAs(String[] saved) {
        List<Room.Seat> left = new ArrayList<>(room.seats);
        Room.Seat[] chairs = new Room.Seat[saved.length];
        for (int i = 0; i < saved.length; i++) {
            for (Room.Seat s : left) if (chairs[i] == null && s.name.equalsIgnoreCase(saved[i])) chairs[i] = s;
            left.remove(chairs[i]);
        }
        for (int i = 0; i < saved.length; i++) {
            if (chairs[i] == null) chairs[i] = left.remove(0);
            chairs[i].name = saved[i];
            room.seats.set(i, chairs[i]);
        }
        return phones(room);
    }

    /** The same people, then some seats for the TV. */
    Party with(int tv) {
        int n = size();
        Party p = new Party(java.util.Arrays.copyOf(names, n + tv), java.util.Arrays.copyOf(shapes, n + tv), java.util.Arrays.copyOf(ids, n + tv), room);
        for (int i = 0, shape = 0; i < tv; i++) {
            p.names[n + i] = tv == 1 ? "La télé" : "Télé " + (i + 1);
            for (int k = 0; k < n + i; k++) if (p.shapes[k] == shape) { shape++; k = -1; } // one nobody has
            p.shapes[n + i] = shape;
        }
        return p;
    }

    int size() { return names.length; }

    // ---------------------------------------------------------------- teams

    Party inTeams(int[] team) {
        Party p = new Party(names, shapes, ids, room);
        p.team = team.clone();
        return p;
    }

    /** The same teams, seated one from each in turn. */
    Party alternated() {
        int n = size();
        int[] order = Teams.alternated(team), shape = new int[n], id = new int[n], side = new int[n];
        String[] name = new String[n];
        List<Room.Seat> seats = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            name[i] = names[order[i]];
            shape[i] = shapes[order[i]];
            id[i] = ids[order[i]];
            side[i] = team[order[i]];
            if (room != null) seats.add(room.seats.get(order[i]));
        }
        for (int i = 0; i < seats.size(); i++) room.seats.set(i, seats.get(i));
        return new Party(name, shape, id, room).inTeams(side);
    }

    /** This player and those of the team. */
    List<Integer> mates(int player) {
        List<Integer> out = new ArrayList<>();
        for (int i = 0; i < size(); i++) if (Teams.same(team, i, player)) out.add(i);
        return out;
    }

    /** "Ana", or "Ana et Bob" for a team. */
    String side(int player) { return join(names, mates(player)); }

    /** "Ana gagne", "Ana et Bob gagnent". */
    String wins(int player) { return side(player) + (mates(player).size() > 1 ? " gagnent" : " gagne"); }

    /** "avec Bob", or "" without a team. */
    String partners(int player) {
        List<Integer> m = mates(player);
        m.remove((Integer) player);
        return m.isEmpty() ? "" : "avec " + join(names, m);
    }

    static String join(String[] names, List<Integer> who) {
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < who.size(); i++) s.append(i == 0 ? "" : i == who.size() - 1 ? " et " : ", ").append(names[who.get(i)]);
        return s.toString();
    }

    String pawn(int player) { return SHAPES[shapes[player]] + player % Look.PLAYERS.length; }
}
