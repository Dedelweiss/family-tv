package com.ivantrj.glasslauncher;

import android.content.Context;
import android.content.Intent;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * What the family at the foot of the clock is for: "Coucou" (to whom, who says it, then the phones
 * ring), and the journey of the one who is away.
 */
final class FamilyMenu {

    interface Host {
        void announce(String text);
        void cheer();
    }

    private static final long PAUSE = 20_000; // a child on the button must not ring all day

    private final Context context;
    private final SideMenu menu;
    private final RelayLink relay;
    private final Host host;
    private Trip trip;
    private final Map<String, Long> last = new HashMap<>(); // by receiver

    FamilyMenu(Context context, SideMenu menu, RelayLink relay, Host host) {
        this.context = context;
        this.menu = menu;
        this.relay = relay;
        this.host = host;
    }

    /** What choosing the family offers, in a few words; "" when there is neither a relay nor a journey. */
    static String offer(Context context) {
        Trip trip = TripActivity.read(context.getFilesDir());
        boolean relay = RelayLink.configured(context.getFilesDir());
        if (trip == null) return relay ? "Faire coucou" : "";
        return relay ? "Faire coucou, suivre " + trip.who : "Suivre " + trip.who;
    }

    /** In place of the figures when the household took them away: a title for everybody, a line under it, and the one when it is chosen. */
    static String[] sign(Context context) {
        Trip trip = TripActivity.read(context.getFilesDir());
        if (trip == null) return new String[] {"La famille", "faire coucou", "faire coucou"};
        return new String[] {"La famille", news(trip, System.currentTimeMillis(), ZoneId.systemDefault()), RelayLink.configured(context.getFilesDir()) ? "Coucou et voyage" : "Voir le voyage"};
    }

    /** "Zoé part dans 68 jours", "Zoé : Krabi", "Zoé est de retour". */
    static String news(Trip trip, long now, ZoneId home) {
        if (trip.over(now)) return trip.who + " est de retour";
        int stop = trip.at(now);
        return trip.who + (stop < 0 ? trip.where(now, home).replace("départ", " part") : " : " + trip.stops.get(stop).name);
    }

    void show() {
        trip = TripActivity.read(context.getFilesDir());
        List<SideMenu.Item> rows = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();
        if (RelayLink.configured(context.getFilesDir())) greetings(rows, actions);
        if (trip != null) {
            rows.add(new SideMenu.Item("Suivre " + trip.who, true).under("Le voyage").note(trip.where(System.currentTimeMillis(), ZoneId.systemDefault())));
            actions.add(() -> context.startActivity(new Intent(context, TripActivity.class)));
        }
        if (rows.size() == 1) actions.get(0).run();
        else if (!rows.isEmpty()) menu.show("La famille", rows, 0, i -> actions.get(i).run());
    }

    /** To whom: everybody first, unless there is only one possible answer. */
    private void greetings(List<SideMenu.Item> rows, List<Runnable> actions) {
        WavePhones phones = relay.phones();
        int from = rows.size();
        if (phones.people.size() + (phones.nameless > 0 ? 1 : 0) != 1 || phones.people.isEmpty()) {
            rows.add(new SideMenu.Item(phones.people.isEmpty() ? "Faire coucou" : "Tout le monde", true));
            actions.add(() -> from(null));
        }
        for (WavePhones.Someone s : phones.people) {
            rows.add(new SideMenu.Item(s.name, true).note(WavePhones.state(s, System.currentTimeMillis(), ZoneId.systemDefault())));
            actions.add(() -> from(s));
        }
        if (!phones.people.isEmpty()) rows.get(from).under("Faire coucou à");
    }

    /** {@code to} is null for everybody. */
    private void from(WavePhones.Someone to) {
        List<SideMenu.Item> rows = new ArrayList<>();
        List<String> names = new ArrayList<>();
        boolean everybody = to == null && !relay.phones().people.isEmpty();
        String away = trip == null ? "" : trip.who, who = to != null ? to.name : everybody ? "" : away;
        String there = who.isEmpty() || who.equalsIgnoreCase(away) ? there(trip, System.currentTimeMillis()) : "";
        rows.add(new SideMenu.Item("Toute la famille", true).under(there.isEmpty() ? "De la part de" : there));
        names.add("");
        for (Family.Person p : new Scores(context).family.people) {
            if (p.name.equalsIgnoreCase(who)) continue; // not to oneself
            rows.add(new SideMenu.Item(p.name, true));
            names.add(p.name);
        }
        menu.show(everybody ? "Coucou à tous" : who.isEmpty() ? "Faire coucou" : "Coucou, " + who, rows, 0,
                i -> send(names.get(i), to == null ? List.of() : to.ids, everybody ? "tout le monde" : who));
    }

    /** "Il est 03:20 là-bas, de la part de": rather not at night, but it is up to them. */
    static String there(Trip trip, long now) {
        int stop = trip == null || trip.over(now) ? -1 : trip.at(now);
        if (stop < 0) return "";
        return "Il est " + Instant.ofEpochMilli(now).atZone(trip.stops.get(stop).zone).format(DateTimeFormatter.ofPattern("HH:mm")) + " là-bas, de la part de";
    }

    private void send(String by, List<String> to, String who) {
        long now = System.currentTimeMillis();
        if (now - last.getOrDefault(who, 0L) < PAUSE) {
            host.announce("Un coucou vient déjà de partir");
            return;
        }
        last.put(who, now);
        host.cheer();
        host.announce("Le coucou s'envole…");
        relay.wave(by, to, told -> {
            if (told == RelayLink.FAILED) last.remove(who);
            host.announce(result(told, who));
        });
    }

    static String result(int told, String who) {
        if (told == RelayLink.FAILED) return "Pas de réseau : le coucou n'est pas parti";
        if (told == RelayLink.KEPT) return "Coucou gardé pour " + (who.isEmpty() ? "la prochaine visite" : "la prochaine visite " + (who.matches("(?i)[aeiouyhéèêàâîôû].*") ? "d'" : "de ") + who) + " sur sa page";
        return who.isEmpty() ? "Coucou envoyé" : "Coucou envoyé à " + who;
    }
}
