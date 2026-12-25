package com.ivantrj.glasslauncher;

/** The surprises hidden in Bataille, Petits chevaux and Bataille navale. What each one does belongs to the game. */
enum Power {
    BOLT("Foudre", "thunder", 0xFFFFC43A), POTION("Potion", "drink", 0xFF8E6BFF), SHEEP("Mouton", "baa", 0xFFFFF4E0), SHIELD("Bouclier", "coin", 0xFF2E86D1),
    MAGNET("Aimant", "love", 0xFFD8402A), BOMB("Bombe", "boom", 0xFFFF7A2E), TWISTER("Tornade", "wind", 0xFF3AA893), RADAR("Radar", "sonar", 0xFF5CC3E0),
    CARROT("Carotte", "neigh", 0xFFFF8A2A), SPRING("Tremplin", "boing", 0xFFD8402A), CLOVER("Trèfle", "four", 0xFF3FA05A), MUD("Boue", "squelch", 0xFFC58B52);

    final String title, sound;
    final int color;

    Power(String title, String sound, int color) {
        this.title = title;
        this.sound = sound;
        this.color = color;
    }

    String piece() { return "power_" + name().toLowerCase(java.util.Locale.ROOT); }
}
