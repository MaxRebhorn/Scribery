package de.scribery;

import net.minecraft.world.level.GameRules;

/** Spielregeln des Mods; umschaltbar mit /gamerule oder beim Erstellen der Welt. */
public final class ModRules {
    /** Funde kommen vor allem der Reihe nach, Geschichte fuer Geschichte (StoryOrder). Standardmaessig an. */
    public static final GameRules.Key<GameRules.BooleanValue> STORY_ORDER =
            Platform.get().booleanRule("scriberyStoryOrder", true);

    /**
     * Nach so vielen Minecraft-Tagen, in denen ein gefundenes, aber nie eingetragenes Fragment nicht getragen wurde, kann es
     * wieder fallen (siehe FoundLog). 0 = nie.
     */
    public static final GameRules.Key<GameRules.IntegerValue> FIND_EXPIRY_DAYS =
            Platform.get().intRule("scriberyFindExpiryDays", 3);

    /** Erzwingt das Laden der Klasse. */
    public static void init() {}

    private ModRules() {}
}
