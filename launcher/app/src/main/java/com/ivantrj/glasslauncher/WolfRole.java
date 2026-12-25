package com.ivantrj.glasslauncher;

/** The cards of Loups-garous: who they side with, and what the phone and the TV say about them. */
enum WolfRole {
    VILLAGER("Villageois", "villager", false, "Aucun pouvoir, mais une voix : trouvez les loups."),
    WOLF("Loup-garou", "wolf", false, "Chaque nuit, dévorez quelqu'un avec les autres loups. Le jour, mentez."),
    SEER("Voyante", "seer", false, "Chaque nuit, vous découvrez la carte d'une personne."),
    WITCH("Sorcière", "witch", false, "Deux potions, une fois chacune : guérir la victime des loups, ou empoisonner."),
    HUNTER("Chasseur", "hunter", false, "Si vous mourez, vous emportez quelqu'un avec vous."),
    CUPID("Cupidon", "cupid", false, "La première nuit, vous rendez deux personnes amoureuses. Si l'une meurt, l'autre aussi."),
    GIRL("Petite Fille", "girl", false, "Vous pouvez entrouvrir les yeux pendant le tour des loups. Ne vous faites pas prendre."),
    THIEF("Voleur", "thief", false, "La première nuit, vous pouvez échanger votre carte contre l'une des deux qui restent."),
    SAVIOUR("Salvateur", "saviour", true, "Chaque nuit, vous protégez quelqu'un des loups. Jamais la même personne deux nuits de suite."),
    ELDER("Ancien", "elder", true, "Vous survivez à la première attaque des loups. Si le village vous élimine, il perd ses pouvoirs."),
    FOOL("Idiot du village", "fool", true, "Si le village vote contre vous, il vous gracie, mais vous ne votez plus."),
    GOAT("Bouc émissaire", "goat", true, "En cas d'égalité au vote, c'est vous qui partez. Vous choisissez alors qui votera le lendemain."),
    FOX("Renard", "fox", true, "Chaque nuit, flairez trois voisins. S'il n'y a aucun loup parmi eux, vous perdez votre flair."),
    RAVEN("Corbeau", "raven", true, "Chaque nuit, vous pouvez accuser quelqu'un : deux voix contre lui au prochain vote."),
    BEAR("Montreur d'ours", "bear", true, "Chaque matin, l'ours grogne si l'un de vos deux voisins est un loup."),
    KNIGHT("Chevalier à l'épée rouillée", "knight", true, "Si les loups vous dévorent, le premier loup à votre gauche meurt la nuit suivante."),
    CHILD("Enfant sauvage", "child", true, "Choisissez un modèle la première nuit. S'il meurt, vous devenez loup-garou."),
    BIG_WOLF("Grand méchant loup", "bigwolf", true, "Tant qu'aucun loup n'est mort, vous dévorez une deuxième personne chaque nuit."),
    FATHER("Infect père des loups", "father", true, "Une fois dans la partie, la victime des loups devient loup-garou au lieu de mourir."),
    WHITE("Loup-garou blanc", "whitewolf", true, "Une nuit sur deux, vous pouvez tuer un loup. Vous gagnez seulement si vous restez seul."),
    PIPER("Joueur de flûte", "piper", true, "Chaque nuit, vous charmez deux personnes. Vous gagnez quand tous les survivants sont charmés."),
    ANGEL("Ange", "angel", true, "Faites-vous éliminer au premier vote ou la première nuit, et vous gagnez. Sinon, vous êtes villageois.");

    final String title, art, power;
    final boolean advanced;

    WolfRole(String title, String art, boolean advanced, String power) {
        this.title = title;
        this.art = art;
        this.advanced = advanced;
        this.power = power;
    }

    boolean wolf() { return this == WOLF || this == BIG_WOLF || this == FATHER || this == WHITE; }

    /** Alone against everybody. */
    boolean solitary() { return this == WHITE || this == PIPER; }
}
