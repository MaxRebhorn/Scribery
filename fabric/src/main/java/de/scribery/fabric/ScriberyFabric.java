package de.scribery.fabric;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.stream.Stream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import de.scribery.ArchiveService;
import de.scribery.FirstJoin;
import de.scribery.ModCommands;
import de.scribery.ModItems;
import de.scribery.ModNetwork;
import de.scribery.ModVillagers;
import de.scribery.Platform;
import de.scribery.Reg;
import de.scribery.ScribeTradeEvents;
import de.scribery.Scribery;
import de.scribery.VillageInjection;
import de.scribery.WorldgenTest;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.object.builder.v1.trade.TradeOfferHelper;
import net.fabricmc.fabric.api.registry.FuelRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;

/** Einstieg der Fabric-Fassung; die eigentliche Arbeit steht im gemeinsamen Code (de.scribery). */
public final class ScriberyFabric implements ModInitializer {
    private static final Logger LOG = LoggerFactory.getLogger("scribery");
    /** Client-Empfaenger, die erst der Client-Einstieg anmeldet. */
    static final List<Runnable> CLIENT_RECEIVERS = new ArrayList<>();

    @Override
    public void onInitialize() {
        Platform.set(new FabricPlatform());
        Scribery.init();
        registerAll();
        registerNetwork();
        registerEvents();
        registerFuel();
        net.fabricmc.fabric.api.registry.FabricBrewingRecipeRegistryBuilder.BUILD.register(de.scribery.ModPotions::addBrewing);
        registerBiomeModifiers();
    }

    /** Die Eintraege aus Reg in die echten Registries; Bloecke zuerst, dann Items, dann der Rest. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void registerAll() {
        List<ResourceKey<? extends Registry<?>>> keys = new ArrayList<>(Reg.keys());
        keys.sort(Comparator.comparingInt(k -> k.equals(Registries.BLOCK) ? 0 : k.equals(Registries.ITEM) ? 1 : 2));
        for (ResourceKey<? extends Registry<?>> key : keys) {
            Registry registry = BuiltInRegistries.REGISTRY.get(key.location());
            Reg.forEach(key, (id, value) -> {
                Registry.register(registry, id, value);
                if (value instanceof PoiType poi) FabricPoi.registerStates(registry, id, poi);
            });
        }
    }

    private static void registerNetwork() {
        ModNetwork.register(new ModNetwork.Registrar() {
            @Override
            public <T extends CustomPacketPayload> void toServer(CustomPacketPayload.Type<T> type,
                    StreamCodec<? super RegistryFriendlyByteBuf, T> codec, BiConsumer<T, ServerPlayer> handler) {
                PayloadTypeRegistry.playC2S().register(type, codec);
                ServerPlayNetworking.registerGlobalReceiver(type, (payload, ctx) -> handler.accept(payload, ctx.player()));
            }

            @Override
            public <T extends CustomPacketPayload> void toClient(CustomPacketPayload.Type<T> type,
                    StreamCodec<? super RegistryFriendlyByteBuf, T> codec, Consumer<T> handler) {
                PayloadTypeRegistry.playS2C().register(type, codec);
                CLIENT_RECEIVERS.add(() -> FabricClientNet.receive(type, handler));
            }
        });
    }

    private static void registerEvents() {
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ArchiveService.onLogin(handler.player);
            FirstJoin.onLogin(handler.player);
        });
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> ArchiveService.onRespawn(newPlayer));
        ServerLifecycleEvents.SERVER_STARTING.register(VillageInjection::onServerAboutToStart);
        ServerLifecycleEvents.SERVER_STARTED.register(WorldgenTest::onStarted);
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> ModCommands.register(dispatcher));
        for (int level = 1; level <= 5; level++) {
            final int lvl = level;
            TradeOfferHelper.registerVillagerOffers(ModVillagers.SCRIBE.get(), lvl, list -> list.add(ScribeTradeEvents.listing(lvl)));
        }
    }

    /** NeoForge liest den Brennwert aus data/neoforge/data_maps/item/furnace_fuels.json; Fabric braucht ihn im Code. */
    private static void registerFuel() {
        FuelRegistry.INSTANCE.add(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(Scribery.MODID, "papyrus_scrap")), 100);
        FuelRegistry.INSTANCE.add(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(Scribery.MODID, "tallow")), 40);
    }

    /**
     * Die Biome-Modifier von NeoForge (data/scribery/neoforge/biome_modifier/*.json) setzen Features in Biome-Tags. Fabric kennt
     * sie nicht, also liest dieser Code dieselben Dateien und setzt dasselbe ueber die Fabric-API.
     */
    private static void registerBiomeModifiers() {
        var container = FabricLoader.getInstance().getModContainer(Scribery.MODID).orElseThrow();
        Path dir = container.findPath("data/scribery/neoforge/biome_modifier").orElse(null);
        if (dir == null) {
            LOG.warn("Keine Biome-Modifier gefunden, Funde und Strukturen mit Features werden nicht erzeugt");
            return;
        }
        try (Stream<Path> files = Files.list(dir)) {
            for (Path file : (Iterable<Path>) files.filter(p -> p.toString().endsWith(".json")).sorted()::iterator) {
                try (Reader in = Files.newBufferedReader(file)) {
                    JsonObject json = JsonParser.parseReader(in).getAsJsonObject();
                    addFeature(file.getFileName().toString().replace(".json", ""), json);
                }
            }
        } catch (IOException e) {
            LOG.error("Biome-Modifier konnten nicht gelesen werden", e);
        }
    }

    private static void addFeature(String name, JsonObject json) {
        String biomes = json.get("biomes").getAsString();
        if (!biomes.startsWith("#")) {
            LOG.warn("Biome-Modifier {}: nur Tags werden unterstuetzt, uebersprungen", name);
            return;
        }
        TagKey<Biome> tag = TagKey.create(Registries.BIOME, ResourceLocation.parse(biomes.substring(1)));
        JsonElement f = json.get("features");
        ResourceKey<PlacedFeature> feature = ResourceKey.create(Registries.PLACED_FEATURE, ResourceLocation.parse(f.getAsString()));
        GenerationStep.Decoration step = GenerationStep.Decoration.valueOf(json.get("step").getAsString().toUpperCase(java.util.Locale.ROOT));
        BiomeModifications.addFeature(BiomeSelectors.tag(tag), step, feature);
    }
}
