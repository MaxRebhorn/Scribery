package de.scribery;

import de.scribery.core.ScribePrices;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;

/** Den Schreiber nach einem Wort fragen: ein Platz fuer den Smaragd und das eigene Inventar. */
public class ScribeAskMenu extends AbstractContainerMenu {
    /** Knopf "Trades": zurueck zu den Angeboten. */
    public static final int BUTTON_TRADES = 0;
    public static final int PAY_SLOT = 0, INV_START = 1, INV_END = 28, HOTBAR_END = 37;

    private final Container pay = new SimpleContainer(1);
    /** Nur auf dem Server gesetzt. */
    private final Villager scribe;

    public ScribeAskMenu(int id, Inventory inv) {
        this(id, inv, null);
    }

    public ScribeAskMenu(int id, Inventory inv, Villager scribe) {
        super(ModMenus.ASK.get(), id);
        this.scribe = scribe;
        addSlot(new Slot(pay, 0, 8, 31) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.is(Items.EMERALD);
            }
        });
        for (int r = 0; r < 3; r++) for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c + r * 9 + 9, 8 + c * 18, 84 + r * 18));
        for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c, 8 + c * 18, 142));
    }

    public boolean hasEmerald() {
        return pay.getItem(0).is(Items.EMERALD);
    }

    void pay() {
        pay.removeItem(0, 1);
        broadcastChanges();
    }

    /**
     * Eine Antwort zaehlt wie ein kleiner Handel: Der Schreiber bekommt Erfahrung und steigt damit auf (nach dem
     * Schliessen des Fensters, wie sonst auch), und es faellt eine Erfahrungskugel ab.
     */
    void reward() {
        if (scribe == null) return;
        scribe.notifyTrade(new MerchantOffer(new ItemCost(Items.EMERALD), new ItemStack(Items.PAPER), 1,
                ScribePrices.XP_SMALL, 0f));
    }

    void sound(Player player, SoundEvent sound) {
        if (scribe != null) scribe.playSound(sound, 1.0f, scribe.getVoicePitch());
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id != BUTTON_TRADES || scribe == null || !(player instanceof net.minecraft.server.level.ServerPlayer server)) return false;
        server.closeContainer();
        scribe.mobInteract(player, InteractionHand.MAIN_HAND);     // oeffnet die Angebote wie ein Rechtsklick
        return false;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (slot == null || !slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        if (index == PAY_SLOT) {
            if (!moveItemStackTo(stack, INV_START, HOTBAR_END, false)) return ItemStack.EMPTY;
        } else if (stack.is(Items.EMERALD)) {
            if (!moveItemStackTo(stack, PAY_SLOT, PAY_SLOT + 1, false)) return ItemStack.EMPTY;
        } else if (index < INV_END) {
            if (!moveItemStackTo(stack, INV_END, HOTBAR_END, false)) return ItemStack.EMPTY;
        } else if (!moveItemStackTo(stack, INV_START, INV_END, false)) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        slot.setChanged();
        return stack.getCount() == copy.getCount() ? ItemStack.EMPTY : copy;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (player.level().isClientSide) return;
        clearContainer(player, pay);
        if (scribe != null && scribe.getTradingPlayer() == player) scribe.setTradingPlayer(null);
    }

    @Override
    public boolean stillValid(Player player) {
        return scribe == null || scribe.isAlive() && player.distanceToSqr(scribe) < 64;
    }
}
