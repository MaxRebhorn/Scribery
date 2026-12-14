package de.scribery.neoforge;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;

import de.scribery.Platform;
import de.scribery.Scribery;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.neoforged.fml.util.ObfuscationReflectionHelper;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.network.PacketDistributor;

/** NeoForge-Umsetzung der Plattform-Schnittstelle. */
final class NeoPlatform implements Platform {
    /** Attachments, die beim RegisterEvent in ihre Registry gehen. */
    static final List<Pair<ResourceLocation, AttachmentType<?>>> ATTACHMENTS = new ArrayList<>();

    @Override
    public net.minecraft.world.level.GameRules.Key<net.minecraft.world.level.GameRules.BooleanValue> booleanRule(String name,
            boolean initial) {
        return net.minecraft.world.level.GameRules.register(name, net.minecraft.world.level.GameRules.Category.PLAYER,
                net.minecraft.world.level.GameRules.BooleanValue.create(initial));
    }

    @Override
    public net.minecraft.world.level.GameRules.Key<net.minecraft.world.level.GameRules.IntegerValue> intRule(String name, int initial) {
        return net.minecraft.world.level.GameRules.register(name, net.minecraft.world.level.GameRules.Category.PLAYER,
                net.minecraft.world.level.GameRules.IntegerValue.create(initial));
    }

    @Override
    public <T> PlayerData<T> playerData(String name, Supplier<T> initial, Codec<T> codec) {
        AttachmentType<T> type = AttachmentType.builder(initial).serialize(codec).copyOnDeath().build();
        ATTACHMENTS.add(Pair.of(ResourceLocation.fromNamespaceAndPath(Scribery.MODID, name), type));
        return new PlayerData<>() {
            @Override
            public T get(Player player) {
                return player.getData(type);
            }

            @Override
            public void set(Player player, T value) {
                player.setData(type, value);
            }
        };
    }

    @Override
    public int burnTime(ItemStack stack) {
        return stack.getBurnTime(RecipeType.SMELTING);
    }

    @Override
    public ItemStack remainder(ItemStack stack) {
        return stack.getCraftingRemainingItem();
    }

    @Override
    public CreativeModeTab.Builder tabBuilder() {
        return CreativeModeTab.builder();
    }

    @Override
    public void sendToServer(CustomPacketPayload payload) {
        PacketDistributor.sendToServer(payload);
    }

    @Override
    public void sendToPlayer(ServerPlayer player, CustomPacketPayload payload) {
        PacketDistributor.sendToPlayer(player, payload);
    }

    @Override
    @SuppressWarnings("unchecked")
    public PoolAccess poolAccess(StructureTemplatePool pool) {
        Field rawF = ObfuscationReflectionHelper.findField(StructureTemplatePool.class, "rawTemplates");
        Field tplF = ObfuscationReflectionHelper.findField(StructureTemplatePool.class, "templates");
        return new PoolAccess() {
            @Override
            public List<Pair<StructurePoolElement, Integer>> rawTemplates() {
                try {
                    return (List<Pair<StructurePoolElement, Integer>>) rawF.get(pool);
                } catch (IllegalAccessException e) {
                    throw new IllegalStateException(e);
                }
            }

            @Override
            public void setRawTemplates(List<Pair<StructurePoolElement, Integer>> raw) {
                try {
                    rawF.set(pool, raw);
                } catch (IllegalAccessException e) {
                    throw new IllegalStateException(e);
                }
            }

            @Override
            public ObjectArrayList<StructurePoolElement> templates() {
                try {
                    return (ObjectArrayList<StructurePoolElement>) tplF.get(pool);
                } catch (IllegalAccessException e) {
                    throw new IllegalStateException(e);
                }
            }
        };
    }
}
