package de.scribery.fabric;

import java.util.Set;

import de.scribery.fabric.mixin.PoiTypesInvoker;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.level.block.state.BlockState;

final class FabricPoiInvoker {
    private FabricPoiInvoker() {}

    static void register(Holder<PoiType> poi, Set<BlockState> states) {
        PoiTypesInvoker.scribery$registerBlockStates(poi, states);
    }
}
