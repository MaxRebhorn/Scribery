package de.scribery;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/**
 * Formloses Rezept {@code scribery:diluted_ink}: eine Wasserflasche und etwas Schwarzes (schwarze Farbe, Holzkohle oder Kohle)
 * ergeben eine Flasche verduennte Tinte. Eigene Klasse, weil ein JSON-Rezept die Wasserflasche nicht von anderen Traenken
 * unterscheiden kann.
 */
public class DilutedInkRecipe extends CustomRecipe {
    public DilutedInkRecipe(CraftingBookCategory category) {
        super(category);
    }

    static boolean isWater(ItemStack s) {
        if (!s.is(Items.POTION)) return false;
        PotionContents c = s.get(net.minecraft.core.component.DataComponents.POTION_CONTENTS);
        return c != null && c.is(Potions.WATER);
    }

    static boolean isBlack(ItemStack s) {
        return s.is(Items.BLACK_DYE) || s.is(Items.CHARCOAL) || s.is(Items.COAL);
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        int water = 0, black = 0;
        for (ItemStack s : input.items()) {
            if (s.isEmpty()) continue;
            if (isWater(s)) water++;
            else if (isBlack(s)) black++;
            else return false;
        }
        return water == 1 && black == 1;
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        return new ItemStack(ModItems.DILUTED_INK.get());
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        return NonNullList.withSize(input.size(), ItemStack.EMPTY);   // die Flasche steckt in der Tinte
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 2;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipes.DILUTED_INK.get();
    }
}
