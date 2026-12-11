package de.scribery;

import net.minecraft.world.level.GameRules;

/** Spielregeln des Mods; umschaltbar mit /gamerule oder beim Erstellen der Welt. */
public final class ModRules {
    /** Funde kommen vor allem der Reihe nach, Geschichte fuer Geschichte (StoryOrder). Standardmaessig an. */
    public static final GameRules.Key<GameRules.BooleanValue> STORY_ORDER =
            Platform.get().booleanRule("scriberyStoryOrder", true);

    /** Erzwingt das Laden der Klasse. */
    public static void init() {}

    private ModRules() {}
}
