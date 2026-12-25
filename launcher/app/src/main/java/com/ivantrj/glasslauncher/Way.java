package com.ivantrj.glasslauncher;

import android.graphics.Canvas;

import java.util.Arrays;

/** One way to play a game: a card with a picture and a sentence, and the settings that belong to it. */
final class Way {

    /** Draws the picture of a card, standing on {@code floor}, around {@code x}. */
    interface Art { void draw(Look look, Canvas c, float x, float floor); }

    final String name, line;
    final Art art;
    final Runnable play;
    final SetupScreen.Option[] options;
    String closed; // why it cannot be played now, or null

    Way(String name, String line, Art art, Runnable play, SetupScreen.Option... options) {
        this.name = name;
        this.line = line;
        this.art = art;
        this.play = play;
        this.options = options;
    }

    Way closed(String why) {
        closed = why;
        return this;
    }

    SetupScreen.Option[] useful() { return Arrays.stream(options).filter(SetupScreen.Option::useful).toArray(SetupScreen.Option[]::new); }

    /** The settings in one line: "Le monde, lieux connus, 5 manches". */
    String summary() {
        StringBuilder s = new StringBuilder();
        for (SetupScreen.Option o : useful()) if (!o.brief().isEmpty()) s.append(s.length() == 0 ? "" : ", ").append(o.brief());
        if (s.length() > 0) s.setCharAt(0, Character.toUpperCase(s.charAt(0)));
        return s.toString();
    }

    boolean changed() { return Arrays.stream(options).anyMatch(o -> o.index != o.usual); }

    void reset() { for (SetupScreen.Option o : options) o.index = o.usual; }
}
