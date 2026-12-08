package de.scribery;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;

/** Eigene Rezepttypen. */
public final class ModRecipes {
    public static final Reg.Registrar<RecipeSerializer<?>> SERIALIZERS = Reg.create(Registries.RECIPE_SERIALIZER);

    public static final Reg.Entry<RecipeSerializer<DilutedInkRecipe>> DILUTED_INK =
            SERIALIZERS.register("diluted_ink", () -> new SimpleCraftingRecipeSerializer<>(DilutedInkRecipe::new));

    /** Erzwingt das Laden der Klasse (die Registrierung geschieht beim Laden). */
    public static void init() {}

    private ModRecipes() {}
}
