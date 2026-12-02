package de.scribery.fabric.mixin;

import java.util.Set;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

import net.minecraft.core.Holder;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.level.block.state.BlockState;

/** PoiTypes.registerBlockStates ist privat (Fabric nutzt denselben Aufruf in PointOfInterestHelper). */
@Mixin(PoiTypes.class)
public interface PoiTypesInvoker {
    @Invoker("registerBlockStates")
    static void scribery$registerBlockStates(Holder<PoiType> poi, Set<BlockState> states) {
        throw new AssertionError();
    }
}
