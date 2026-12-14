package de.scribery.fabric;

import java.util.List;
import java.util.function.Supplier;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;

import de.scribery.Platform;
import de.scribery.Scribery;
import de.scribery.fabric.mixin.StructureTemplatePoolAccessor;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.fabricmc.fabric.api.registry.FuelRegistry;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;

/** Fabric-Umsetzung der Plattform-Schnittstelle. */
final class FabricPlatform implements Platform {
    @Override
    public net.minecraft.world.level.GameRules.Key<net.minecraft.world.level.GameRules.BooleanValue> booleanRule(String name,
            boolean initial) {
        return net.fabricmc.fabric.api.gamerule.v1.GameRuleRegistry.register(name, net.minecraft.world.level.GameRules.Category.PLAYER,
                net.fabricmc.fabric.api.gamerule.v1.GameRuleFactory.createBooleanRule(initial));
    }

    @Override
    public net.minecraft.world.level.GameRules.Key<net.minecraft.world.level.GameRules.IntegerValue> intRule(String name, int initial) {
        return net.fabricmc.fabric.api.gamerule.v1.GameRuleRegistry.register(name, net.minecraft.world.level.GameRules.Category.PLAYER,
                net.fabricmc.fabric.api.gamerule.v1.GameRuleFactory.createIntRule(initial, 0));
    }

    @Override
    public <T> PlayerData<T> playerData(String name, Supplier<T> initial, Codec<T> codec) {
        AttachmentType<T> type = AttachmentRegistry.create(ResourceLocation.fromNamespaceAndPath(Scribery.MODID, name),
                b -> b.persistent(codec).copyOnDeath().initializer(initial));
        return new PlayerData<>() {
            @Override
            public T get(Player player) {
                return player.getAttachedOrCreate(type);
            }

            @Override
            public void set(Player player, T value) {
                player.setAttached(type, value);
            }
        };
    }

    @Override
    public int burnTime(ItemStack stack) {
        Integer ticks = FuelRegistry.INSTANCE.get(stack.getItem());
        return ticks == null ? 0 : ticks;
    }

    @Override
    public ItemStack remainder(ItemStack stack) {
        Item rest = stack.getItem().getCraftingRemainingItem();
        return rest == null ? ItemStack.EMPTY : new ItemStack(rest);
    }

    @Override
    public CreativeModeTab.Builder tabBuilder() {
        return FabricItemGroup.builder();
    }

    @Override
    public void sendToServer(CustomPacketPayload payload) {
        FabricClientNet.send(payload);
    }

    @Override
    public void sendToPlayer(ServerPlayer player, CustomPacketPayload payload) {
        ServerPlayNetworking.send(player, payload);
    }

    @Override
    public PoolAccess poolAccess(StructureTemplatePool pool) {
        StructureTemplatePoolAccessor a = (StructureTemplatePoolAccessor) pool;
        return new PoolAccess() {
            @Override
            public List<Pair<StructurePoolElement, Integer>> rawTemplates() {
                return a.scribery$getRawTemplates();
            }

            @Override
            public void setRawTemplates(List<Pair<StructurePoolElement, Integer>> raw) {
                a.scribery$setRawTemplates(raw);
            }

            @Override
            public ObjectArrayList<StructurePoolElement> templates() {
                return a.scribery$getTemplates();
            }
        };
    }
}
