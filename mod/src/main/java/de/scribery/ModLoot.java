package de.scribery;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;

/** Eigene Loot-Funktionen. */
public final class ModLoot {
    public static final Reg.Registrar<LootItemFunctionType<?>> FUNCTIONS = Reg.create(Registries.LOOT_FUNCTION_TYPE);

    public static final Reg.Entry<LootItemFunctionType<RandomManuscriptFunction>> RANDOM_MANUSCRIPT =
            FUNCTIONS.register("random_manuscript", () -> new LootItemFunctionType<>(RandomManuscriptFunction.CODEC));

    public static final Reg.Entry<LootItemFunctionType<RandomJokeFunction>> RANDOM_JOKE =
            FUNCTIONS.register("random_joke", () -> new LootItemFunctionType<>(RandomJokeFunction.CODEC));

    /** Erzwingt das Laden der Klasse (die Registrierung geschieht beim Laden). */
    public static void init() {}

    private ModLoot() {}
}
