package de.scribery;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Was als Tinte in Letter Cabinet und Translator's Desk gilt. Tintenfischbeutel fuellen {@link CabinetBlockEntity#INK_PER_SAC},
 * verduennte Tinte (Wasserflasche plus schwarze Farbe oder Kohle, siehe {@link DilutedInkRecipe}) die Haelfte und gibt die
 * Glasflasche zurueck. Herausnehmen gibt immer Tintenfischbeutel.
 */
public final class Ink {
    public static final int PER_DILUTED = CabinetBlockEntity.INK_PER_SAC / 2;

    private Ink() {}

    /** Tintenmenge eines Items, 0 wenn es keine Tinte ist. */
    public static int value(ItemStack stack) {
        if (stack.is(Items.INK_SAC)) return CabinetBlockEntity.INK_PER_SAC;
        if (stack.is(ModItems.DILUTED_INK.get())) return PER_DILUTED;
        return 0;
    }

    /** Was nach dem Einfuellen von {@code count} Stueck zurueckbleibt (Glasflaschen), sonst leer. */
    public static ItemStack leftover(ItemStack stack, int count) {
        return stack.is(ModItems.DILUTED_INK.get()) ? new ItemStack(Items.GLASS_BOTTLE, count) : ItemStack.EMPTY;
    }
}
