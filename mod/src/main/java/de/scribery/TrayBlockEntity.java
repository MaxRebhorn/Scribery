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

    /**
     * Legt ein Blatt in die Ablage. Boegen desselben Fragments, die aneinander anschliessen, werden dabei zu einem
     * zusammenhaengenden Blatt: Die Presse teilt lange Fragmente nur auf, weil die Setzform nicht mehr Zeilen fasst.
     */
    public void putInTray(ItemStack stack) {
        ItemStack merged = stack;
        boolean again = true;
        while (again) {
            again = false;
            for (int i = 0; i < tray.size(); i++) {
                ItemStack joined = join(tray.get(i), merged);
                if (joined == null) continue;
                tray.remove(i);
                merged = joined;
                again = true;   // das groessere Blatt passt vielleicht noch an ein weiteres
                break;
            }
        }
        tray.add(merged);
        trayChanged();
    }

    /** Zwei Blaetter derselben Art als eines, oder null, wenn sie nicht aneinander anschliessen. */
    private static ItemStack join(ItemStack a, ItemStack b) {
        if (a.getItem() != b.getItem() || !(a.getItem() instanceof SheetItem)) return null;
        SheetData d = SheetData.merge(a.get(ModComponents.SHEET.get()), b.get(ModComponents.SHEET.get()));
        return d == null ? null : SheetItem.of(a.getItem(), d);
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
