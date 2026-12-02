package de.scribery;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** Jeder Spieler bekommt beim ersten Beitritt das Handbuch ("The Scribe's Handbook"), einmal pro Spieler. */
public final class FirstJoin {
    private FirstJoin() {}

    /** Vom Lader aufgerufen, wenn ein Spieler beitritt. */
    public static void onLogin(ServerPlayer player) {
        if (ModAttachments.GOT_HANDBOOK.get(player)) return;
        ModAttachments.GOT_HANDBOOK.set(player, true);
        ItemStack stack = new ItemStack(ModItems.HANDBOOK.get());
        if (!player.getInventory().add(stack)) player.drop(stack, false);
    }
}
