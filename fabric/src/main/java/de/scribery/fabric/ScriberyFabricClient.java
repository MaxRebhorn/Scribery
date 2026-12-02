package de.scribery.fabric;

import de.scribery.ModBlockEntities;
import de.scribery.ModMenus;
import de.scribery.client.ClientEvents;
import de.scribery.client.ClientModEvents;
import de.scribery.client.MintScreen;
import de.scribery.client.ScribeBeretEvents;
import de.scribery.client.ScribeBeretLayer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;

/** Client-Einstieg der Fabric-Fassung. */
public final class ScriberyFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ScriberyFabric.CLIENT_RECEIVERS.forEach(Runnable::run);
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
                dispatcher.register(ClientEvents.<FabricClientCommandSource>debugCommand()));
        ClientTickEvents.END_CLIENT_TICK.register(client -> ClientEvents.onClientTick());
        MenuScreens.register(ModMenus.MINT.get(), MintScreen::new);
        BlockEntityRenderers.register(ModBlockEntities.LECTERN.get(), ClientModEvents.lecternRenderer());
        BlockEntityRenderers.register(ModBlockEntities.DESK.get(), ClientModEvents.deskRenderer());
        EntityModelLayerRegistry.registerModelLayer(ScribeBeretLayer.LOCATION, ScribeBeretLayer::createLayer);
        LivingEntityFeatureRendererRegistrationCallback.EVENT.register((entityType, renderer, helper, context) -> {
            var layer = ScribeBeretEvents.layerFor(renderer, context.getModelSet());
            if (layer != null) helper.register(layer);
        });
    }
}
