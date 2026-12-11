package de.scribery;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Block mit Ablage: Fertige Blaetter (gedruckt oder uebersetzt) bleiben hier liegen, bis ein Spieler sie nimmt. So
 * geht nichts verloren, wenn ein Bildschirm zu frueh geschlossen wird oder das Inventar gerade voll ist.
 */
public abstract class TrayBlockEntity extends SyncedBlockEntity {
    private final List<ItemStack> tray = new ArrayList<>();

    protected TrayBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public List<ItemStack> tray() { return tray; }

    public void putInTray(ItemStack stack) {
        tray.add(stack);
        trayChanged();
    }

    /** Alles aus der Ablage ins Inventar; was nicht passt, faellt vor die Fuesse. */
    public boolean giveTray(Player player) {
        if (tray.isEmpty()) return false;
        for (ItemStack s : tray) {
            if (!player.getInventory().add(s)) player.drop(s, false);
        }
        tray.clear();
        trayChanged();
        return true;
    }

    /** Beim Abbauen des Blocks. */
    public void dropTray(Level level, BlockPos pos) {
        for (ItemStack s : tray) Containers.dropItemStack(level, pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5, s);
        tray.clear();
    }

    protected void trayChanged() {
        changed();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (tray.isEmpty()) return;
        ListTag list = new ListTag();
        for (ItemStack s : tray) list.add(s.save(registries));
        tag.put("tray", list);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        tray.clear();
        for (Tag t : tag.getList("tray", Tag.TAG_COMPOUND)) {
            ItemStack s = ItemStack.parseOptional(registries, (CompoundTag) t);
            if (!s.isEmpty()) tray.add(s);
        }
    }
}
