package de.scribery.fabric;

import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.village.poi.PoiType;

/** Der POI-Typ muss auch seine Blockzustaende melden, sonst findet kein Dorfbewohner den Arbeitsblock (bei NeoForge macht das die Registry). */
final class FabricPoi {
    private FabricPoi() {}

    @SuppressWarnings({"unchecked", "rawtypes"})
    static void registerStates(Registry registry, ResourceLocation id, PoiType poi) {
        FabricPoiInvoker.register(registry.getHolderOrThrow(net.minecraft.resources.ResourceKey.create(registry.key(), id)), poi.matchingStates());
    }
}
