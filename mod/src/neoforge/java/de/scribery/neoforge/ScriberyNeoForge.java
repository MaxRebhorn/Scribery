package de.scribery.neoforge;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

import de.scribery.ArchiveService;
import de.scribery.CatacombSpawnGuard;
import de.scribery.FirstJoin;
import de.scribery.ModCommands;
import de.scribery.ModNetwork;
import de.scribery.ModVillagers;
import de.scribery.Platform;
import de.scribery.Reg;
import de.scribery.ScribeTradeEvents;
import de.scribery.Scribery;
import de.scribery.VillageInjection;
import de.scribery.WorldgenTest;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.npc.VillagerTrades.ItemListing;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.village.VillagerTradesEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.neoforge.registries.RegisterEvent;

/** Einstieg und Ereignisse der NeoForge-Fassung; die eigentliche Arbeit steht im gemeinsamen Code (de.scribery). */
@Mod(Scribery.MODID)
@EventBusSubscriber(modid = Scribery.MODID)
public final class ScriberyNeoForge {
    public ScriberyNeoForge(IEventBus modBus) {
        Platform.set(new NeoPlatform());
        Scribery.init();
        modBus.addListener(ScriberyNeoForge::onRegister);
        modBus.addListener(ScriberyNeoForge::onPayloads);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                (net.neoforged.neoforge.event.brewing.RegisterBrewingRecipesEvent e) -> de.scribery.ModPotions.addBrewing(e.getBuilder()));
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void onRegister(RegisterEvent event) {
        var key = event.getRegistryKey();
        Reg.forEach(key, (id, value) -> event.register((net.minecraft.resources.ResourceKey) key, id, () -> value));
        if (key.equals(NeoForgeRegistries.Keys.ATTACHMENT_TYPES)) {
            for (var a : NeoPlatform.ATTACHMENTS) event.register(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, a.getFirst(), () -> a.getSecond());
        }
    }

    private static void onPayloads(RegisterPayloadHandlersEvent event) {
        var r = event.registrar("1");
        ModNetwork.register(new ModNetwork.Registrar() {
            @Override
            public <T extends CustomPacketPayload> void toServer(CustomPacketPayload.Type<T> type,
                    StreamCodec<? super RegistryFriendlyByteBuf, T> codec, BiConsumer<T, ServerPlayer> handler) {
                r.playToServer(type, codec, (p, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer player) handler.accept(p, player);
                }));
            }

            @Override
            public <T extends CustomPacketPayload> void toClient(CustomPacketPayload.Type<T> type,
                    StreamCodec<? super RegistryFriendlyByteBuf, T> codec, Consumer<T> handler) {
                r.playToClient(type, codec, (p, ctx) -> ctx.enqueueWork(() -> handler.accept(p)));
            }
        });
    }

    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        ArchiveService.onLogin(player);
        FirstJoin.onLogin(player);
    }

    @SubscribeEvent
    static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) ArchiveService.onRespawn(player);
    }

    @SubscribeEvent
    static void onPositionCheck(MobSpawnEvent.PositionCheck event) {
        if (CatacombSpawnGuard.blocksSpawn(event.getSpawnType(), event.getEntity().getType().getCategory(), event.getLevel(),
                event.getX(), event.getY(), event.getZ())) {
            event.setResult(MobSpawnEvent.PositionCheck.Result.FAIL);
        }
    }

    @SubscribeEvent
    static void onServerAboutToStart(ServerAboutToStartEvent event) {
        VillageInjection.onServerAboutToStart(event.getServer());
    }

    @SubscribeEvent
    static void onServerStarted(ServerStartedEvent event) {
        WorldgenTest.onStarted(event.getServer());
    }

    @SubscribeEvent
    static void onRegisterCommands(RegisterCommandsEvent event) {
        ModCommands.register(event.getDispatcher());
    }

    @SubscribeEvent
    static void onTrades(VillagerTradesEvent event) {
        if (!ModVillagers.SCRIBE.getId().equals(BuiltInRegistries.VILLAGER_PROFESSION.getKey(event.getType()))) return;
        for (int level = 1; level <= 5; level++) {
            List<ItemListing> list = new ArrayList<>();
            list.add(ScribeTradeEvents.listing(level));
            event.getTrades().put(level, list);
        }
    }
}
