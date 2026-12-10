package de.scribery.neoforge;

import de.scribery.ModBlockEntities;
import de.scribery.ModMenus;
import de.scribery.Scribery;
import de.scribery.client.AskButton;
import de.scribery.client.ClientEvents;
import de.scribery.client.ScribeAskScreen;
import de.scribery.client.ClientModEvents;
import de.scribery.client.MintScreen;
import de.scribery.client.ScribeBeretEvents;
import de.scribery.client.ScribeBeretLayer;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.client.renderer.entity.VillagerRenderer;
import net.minecraft.world.entity.EntityType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;

/** Client-Ereignisse der NeoForge-Fassung. */
@EventBusSubscriber(modid = Scribery.MODID, value = Dist.CLIENT)
public final class ScriberyNeoForgeClient {
    private ScriberyNeoForgeClient() {}

    @SubscribeEvent
    static void onRegisterCommands(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(ClientEvents.<CommandSourceStack>debugCommand());
    }

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        ClientEvents.onClientTick();
    }

    @SubscribeEvent
    static void onRegisterScreens(RegisterMenuScreensEvent event) {
        event.register(ModMenus.MINT.get(), MintScreen::new);
        event.register(ModMenus.ASK.get(), ScribeAskScreen::new);
    }

    @SubscribeEvent
    static void onScreenInit(ScreenEvent.Init.Post event) {
        var ask = AskButton.forScreen(event.getScreen());
        if (ask != null) event.addListener(ask);
    }

    @SubscribeEvent
    static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlockEntities.LECTERN.get(), ClientModEvents.lecternRenderer());
        event.registerBlockEntityRenderer(ModBlockEntities.DESK.get(), ClientModEvents.deskRenderer());
    }

    @SubscribeEvent
    static void onLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(ScribeBeretLayer.LOCATION, ScribeBeretLayer::createLayer);
    }

    @SubscribeEvent
    static void onAddLayers(EntityRenderersEvent.AddLayers event) {
        var renderer = event.getRenderer(EntityType.VILLAGER);
        var layer = ScribeBeretEvents.layerFor(renderer, event.getEntityModels());
        if (layer != null) ((VillagerRenderer) renderer).addLayer(layer);
    }
}
