package com.ivantrj.glasslauncher;

/** Every moment of Loups-garous, in the order the storyteller calls them. */
enum WolfStep {
    DEAL(null),
    // The night. A role is called while its card may still be asleep somewhere
    THIEF(WolfRole.THIEF), CUPID(WolfRole.CUPID), SEER(WolfRole.SEER), FOX(WolfRole.FOX), LOVERS(null), CHILD(WolfRole.CHILD),
    RAVEN(WolfRole.RAVEN), SAVIOUR(WolfRole.SAVIOUR), WOLVES(null), FATHER(WolfRole.FATHER), WHITE(WolfRole.WHITE),
    BIG_WOLF(WolfRole.BIG_WOLF), WITCH(WolfRole.WITCH), PIPER(WolfRole.PIPER), CHARMED(null),
    // The day
    MORNING(null), BEAR(null), CAPTAIN(null), DEBATE(null), VOTE(null), VERDICT(null),
    // After a death
    HUNTER(null), NEWS(null), HEIR(null), GOAT(null),
    OVER(null);

    final WolfRole role;

    WolfStep(WolfRole role) { this.role = role; }

    boolean night() { return compareTo(THIEF) >= 0 && compareTo(CHARMED) <= 0; }

    boolean firstNightOnly() { return this == THIEF || this == CUPID || this == LOVERS || this == CHILD; }

    /** Everyone answers, and may change their mind until the last answer. */
    boolean group() { return this == WOLVES || this == CAPTAIN || this == VOTE; }

    /** Only something to read or hear: the screen goes on by itself. */
    boolean silent() { return this == MORNING || this == BEAR || this == DEBATE || this == VERDICT || this == NEWS || this == OVER; }
}
