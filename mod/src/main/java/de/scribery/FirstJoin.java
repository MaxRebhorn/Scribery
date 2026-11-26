package de.scribery;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/** Jeder Spieler bekommt beim ersten Beitritt das Handbuch ("The Scribe's Handbook"), einmal pro Spieler. */
@EventBusSubscriber(modid = Scribery.MODID)
public final class FirstJoin {
    private FirstJoin() {}

    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (player.getData(ModAttachments.GOT_HANDBOOK.get())) return;
        player.setData(ModAttachments.GOT_HANDBOOK.get(), true);
        ItemStack stack = new ItemStack(ModItems.HANDBOOK.get());
        if (!player.getInventory().add(stack)) player.drop(stack, false);
    }
}
