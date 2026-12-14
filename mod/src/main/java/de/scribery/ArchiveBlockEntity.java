package de.scribery;

import java.util.ArrayList;
import java.util.List;

import com.mojang.serialization.Codec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Die Sammlung eines Manuscript Archive. Sie gehoert dem Block, nicht dem Spieler: Wer an diesem Block eintraegt, teilt
 * den Stand mit allen anderen hier. Eingelagert sind nur Kennungen ("P7" = Fragment, "P7#0t" = Bogen, siehe
 * ArchiveService.sheetKey); die Items entstehen beim Herausnehmen neu. Abgebaut bleibt alles im Block-Item.
 */
public class ArchiveBlockEntity extends BlockEntity {
    private static final Codec<List<String>> KEYS = Codec.STRING.listOf();

    private ArchiveData progress = ArchiveData.EMPTY;
    private final List<String> stored = new ArrayList<>();

    public ArchiveBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ARCHIVE.get(), pos, state);
    }

    public ArchiveData progress() { return progress; }

    public List<String> stored() { return List.copyOf(stored); }

    public boolean isStored(String key) { return stored.contains(key); }

    public boolean isEmpty() { return progress.entries().isEmpty() && stored.isEmpty(); }

    public void setProgress(ArchiveData data) {
        progress = data;
        setChanged();
    }

    public void store(String key) {
        stored.add(key);
        setChanged();
    }

    /** Nimmt eine Kennung heraus; false, wenn sie nicht eingelagert ist. */
    public boolean take(String key) {
        boolean removed = stored.remove(key);
        if (removed) setChanged();
        return removed;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        var ops = registries.createSerializationContext(NbtOps.INSTANCE);
        ArchiveData.CODEC.encodeStart(ops, progress).ifSuccess(t -> tag.put("progress", t));
        KEYS.encodeStart(ops, stored).ifSuccess(t -> tag.put("stored", t));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        var ops = registries.createSerializationContext(NbtOps.INSTANCE);
        progress = tag.contains("progress") ? ArchiveData.CODEC.parse(ops, tag.get("progress")).result().orElse(ArchiveData.EMPTY)
                : ArchiveData.EMPTY;
        stored.clear();
        if (tag.contains("stored")) KEYS.parse(ops, tag.get("stored")).result().ifPresent(stored::addAll);
    }

    /** Beim Abbauen wandert die Sammlung ins Item (Loot-Table copy_components); beim Setzen laedt BlockItem sie zurueck. */
    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (isEmpty() || level == null) return;
        CompoundTag tag = saveCustomOnly(level.registryAccess());
        BlockEntity.addEntityType(tag, getType());
        components.set(DataComponents.BLOCK_ENTITY_DATA, CustomData.of(tag));
    }
}
