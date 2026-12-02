package de.scribery.fabric.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import de.scribery.CatacombSpawnGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.level.ServerLevelAccessor;

/** Fabric hat kein Ereignis fuer die Spawn-Pruefung (NeoForge: MobSpawnEvent.PositionCheck); hier greift der Mixin an derselben Stelle ein. */
@Mixin(SpawnPlacements.class)
public abstract class SpawnPlacementsMixin {
    @Inject(method = "checkSpawnRules", at = @At("HEAD"), cancellable = true)
    private static <T extends Entity> void scribery$catacombGuard(EntityType<T> type, ServerLevelAccessor level, MobSpawnType spawnType,
            BlockPos pos, RandomSource random, CallbackInfoReturnable<Boolean> cir) {
        if (CatacombSpawnGuard.blocksSpawn(spawnType, type.getCategory(), level, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5)) {
            cir.setReturnValue(false);
        }
    }
}
