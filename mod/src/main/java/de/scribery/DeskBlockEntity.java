package de.scribery;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/** Der Uebersetzungstisch: haelt den aufgelegten Bogen sowie Tinte, Papier und Holztaefelchen. */
public class DeskBlockEntity extends TrayBlockEntity {
    private ItemStack sheet = ItemStack.EMPTY;
    /** Ein Manuskript (oder Ostrakon), direkt auf den Tisch gelegt: Uebersetzen aus dem griechischen Original, ohne Druck. */
    private ItemStack manuscript = ItemStack.EMPTY;
    private int ink, paper, tablets;
    /** Angefangene Uebersetzung (Stand des Bildschirms), wie die Setzform beim Letter Cabinet; leer = keine. */
    private String progress = "";

    public DeskBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.DESK.get(), pos, state);
    }

    public ItemStack sheet() { return sheet; }
    public ItemStack manuscript() { return manuscript; }
    public void setManuscript(ItemStack s) { manuscript = s; changed(); }

    /** Index des Textes auf dem Tisch (Manuskript), oder -1. */
    public int manuscriptIndex() { return LecternBlockEntity.indexOfItem(manuscript); }

    /** Zustand des aufgelegten Manuskripts (0 normal, sonst eine Variante). */
    public int manuscriptVariant() {
        if (manuscript.getItem() instanceof OstrakonItem) return LecternBlockEntity.OSTRAKON_LOOK;
        return manuscript.getItem() instanceof ManuscriptFragmentItem ? ManuscriptFragmentItem.variant(manuscript) : 0;
    }
    public String progress() { return progress; }
    public void setProgress(String s) { if (!progress.equals(s)) { progress = s; changed(); } }
    public int ink() { return ink; }
    public int paper() { return paper; }
    public int tablets() { return tablets; }

    /** Der aufgelegte Bogen, wenn es ein bedruckter ist, der sich uebersetzen laesst. */
    public SheetData sheetData() {
        return sheet.isEmpty() ? null : sheet.get(ModComponents.SHEET.get());
    }

    public void setSheet(ItemStack s) { sheet = s; changed(); }
    public void addInk(int units) { ink += units; changed(); }
    public void addPaper(int n) { paper += n; changed(); }
    public void addTablets(int n) { tablets += n; changed(); }

    /**
     * Zieht ab, was beim Schreiben verbraucht wurde. Der Client meldet nur den Verbrauch, nie seinen Bestand: So gehen
     * Nachfuellungen (auch die eines Mitspielers) waehrend der Arbeit nicht verloren.
     */
    public boolean spend(int inkUsed, int tabletsUsed) {
        if (inkUsed < 0 || inkUsed > ink || tabletsUsed < 0 || tabletsUsed > tablets) return false;
        if (inkUsed == 0 && tabletsUsed == 0) return true;
        ink -= inkUsed;
        tablets -= tabletsUsed;
        changed();
        return true;
    }

    public boolean usePaper() {
        if (paper <= 0) return false;
        paper--;
        changed();
        return true;
    }

    public void clearResources() {
        ink = 0;
        paper = 0;
        tablets = 0;
        changed();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (!sheet.isEmpty()) tag.put("sheet", sheet.save(registries));
        if (!manuscript.isEmpty()) tag.put("manuscript", manuscript.save(registries));
        tag.putInt("ink", ink);
        tag.putInt("paper", paper);
        tag.putInt("tablets", tablets);
        if (!progress.isEmpty()) tag.putString("progress", progress);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        sheet = tag.contains("sheet") ? ItemStack.parseOptional(registries, tag.getCompound("sheet")) : ItemStack.EMPTY;
        manuscript = tag.contains("manuscript") ? ItemStack.parseOptional(registries, tag.getCompound("manuscript")) : ItemStack.EMPTY;
        ink = tag.getInt("ink");
        paper = tag.getInt("paper");
        tablets = tag.getInt("tablets");
        progress = tag.getString("progress");
    }
}
