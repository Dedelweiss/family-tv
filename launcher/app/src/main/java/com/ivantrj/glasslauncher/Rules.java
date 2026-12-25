package com.ivantrj.glasslauncher;

import android.content.res.AssetManager;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** How each game is played, from assets/rules.json: the same words on the TV and on the phones. */
final class Rules {

    /** Something to see beside the words: cards, a piece, or a key of the remote. */
    static final class Figure {
        final String text, name, piece, key;
        final int[] cards;    // -1 for the back of a card
        final String[] under; // what each card is worth, or nothing

        private Figure(JSONObject o) {
            text = o.optString("text");
            name = o.optString("name");
            piece = o.optString("piece");
            key = o.optString("key");
            String codes = o.optString("cards"), worth = o.optString("under");
            String[] all = codes.isEmpty() ? new String[0] : codes.split(" ");
            cards = new int[all.length];
            for (int i = 0; i < all.length; i++) cards[i] = card(all[i]);
            under = worth.isEmpty() ? new String[0] : worth.split(" ");
        }
    }

    static final class Page {
        final String title, note;
        final List<String> lines = new ArrayList<>();
        final List<Figure> figures = new ArrayList<>();

        private Page(JSONObject o) throws JSONException {
            title = o.getString("title");
            note = o.optString("note");
            JSONArray l = o.getJSONArray("lines"), f = o.optJSONArray("show");
            for (int i = 0; i < l.length(); i++) lines.add(l.getString(i));
            for (int i = 0; f != null && i < f.length(); i++) figures.add(new Figure(f.getJSONObject(i)));
        }
    }

    private static final String RANKS = "A 2 3 4 5 6 7 8 9 10 V D R", SUITS = "♠♥♣♦";

    private Rules() {}

    /** "10♥" as the games number their cards; "?" is a hidden one. */
    static int card(String code) {
        if (code.equals("?")) return -1;
        int suit = SUITS.indexOf(code.charAt(code.length() - 1)), rank = java.util.Arrays.asList(RANKS.split(" ")).indexOf(code.substring(0, code.length() - 1));
        if (suit < 0 || rank < 0) throw new IllegalArgumentException(code);
        return suit * 13 + rank;
    }

    /** The pages of that game, by the name it has in the menu; empty when there are none. */
    static List<Page> parse(String json, String game) throws JSONException {
        List<Page> out = new ArrayList<>();
        JSONArray pages = new JSONObject(json).optJSONArray(game);
        for (int i = 0; pages != null && i < pages.length(); i++) out.add(new Page(pages.getJSONObject(i)));
        return out;
    }

    static List<Page> of(AssetManager assets, String game) {
        try (InputStream in = assets.open("rules.json")) {
            ByteArrayOutputStream buf = new ByteArrayOutputStream();
            byte[] b = new byte[16_384];
            for (int n; (n = in.read(b)) > 0; ) buf.write(b, 0, n);
            return parse(OurPlaces.now().fill(new String(buf.toByteArray(), StandardCharsets.UTF_8)), game);
        } catch (IOException | JSONException e) {
            return new ArrayList<>();
        }
    }
}
