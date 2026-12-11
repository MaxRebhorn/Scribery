package de.scribery;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Uebersetzungstisch. Rechtsklick mit einem bedruckten Bogen legt ihn auf, mit einem Manuskript legt man das Original auf
 * (fuer Fortgeschrittene: uebersetzt wird dann direkt aus dem Griechischen); mit Tintenbeutel, Papier oder
 * Holztaefelchen fuellt man die Vorraete; leere Hand oeffnet die Uebersetzung; Schleichen nimmt alles zurueck.
 */
public class DeskBlock extends FacingBlock implements EntityBlock {
    public static final MapCodec<DeskBlock> CODEC = simpleCodec(DeskBlock::new);

    public DeskBlock(Properties props) {
        super(props);
    }

    @Override
    protected double[][] boxes() {
        return StationShapes.TRANSLATOR_DESK;
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new DeskBlockEntity(pos, state);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof DeskBlockEntity be)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        boolean sheet = held.is(ModItems.PRINTED_SHEET.get()) && be.sheet().isEmpty();
        boolean text = !sheet && LecternBlockEntity.indexOfItem(held) >= 0 && be.manuscript().isEmpty();
        boolean ink = Ink.value(held) > 0, paper = held.is(Items.PAPER), tablets = held.is(ModItems.WOODEN_WORD_TABLET.get());
        if (!sheet && !text && !ink && !paper && !tablets) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide) {
            int n = held.getCount();
            if (sheet) {
                be.setSheet(held.copyWithCount(1));
                n = 1;
            } else if (text) {
                be.setManuscript(held.copyWithCount(1));
                n = 1;
            } else if (ink) be.addInk(n * Ink.value(held));
            else if (paper) be.addPaper(n);
            else be.addTablets(n);
            ItemStack rest = ink && !sheet && !text ? Ink.leftover(held, n) : ItemStack.EMPTY;
            if (!player.getAbilities().instabuild) {
                held.shrink(n);
                if (!rest.isEmpty() && !player.getInventory().add(rest)) player.drop(rest, false);
            }
            level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.6f, 1.2f);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof DeskBlockEntity be)) return InteractionResult.PASS;
        // Nur noch fertige Blaetter auf dem Tisch: ein Klick nimmt sie
        if (!player.isShiftKeyDown() && be.sheet().isEmpty() && be.manuscript().isEmpty() && !be.tray().isEmpty()) {
            if (!level.isClientSide) be.giveTray(player);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (player.isShiftKeyDown()) {
            if (!level.isClientSide) {
                be.giveTray(player);
                if (!be.sheet().isEmpty()) {
                    ItemStack back = be.sheet();
                    be.setSheet(ItemStack.EMPTY);
                    if (!player.getInventory().add(back)) player.drop(back, false);
                }
                if (!be.manuscript().isEmpty()) {
                    ItemStack m = be.manuscript();
                    be.setManuscript(ItemStack.EMPTY);
                    if (!player.getInventory().add(m)) player.drop(m, false);
                }
                Give.items(player, ModItems.DILUTED_INK.get(), be.ink() / Ink.PER_DILUTED);
                Give.items(player, Items.PAPER, be.paper());
                Give.items(player, ModItems.WOODEN_WORD_TABLET.get(), be.tablets());
                be.clearResources();
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (level.isClientSide) {
            SheetData d = be.sheetData();
            boolean direct = d == null && be.manuscriptIndex() >= 0;
            if (d == null && !direct) player.displayClientMessage(Component.literal("Place a printed sheet or a manuscript on the desk first"), true);
            else if (d != null && !d.translatable()) player.displayClientMessage(Component.literal("This sheet cannot be translated"), true);
            else de.scribery.client.ClientHooks.openDesk(pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!state.is(newState.getBlock()) && !level.isClientSide && level.getBlockEntity(pos) instanceof DeskBlockEntity be) {
            double x = pos.getX() + .5, y = pos.getY() + .5, z = pos.getZ() + .5;
            be.dropTray(level, pos);
            Containers.dropItemStack(level, x, y, z, be.sheet());
            Containers.dropItemStack(level, x, y, z, be.manuscript());
            drop(level, x, y, z, ModItems.DILUTED_INK.get(), be.ink() / Ink.PER_DILUTED);
            drop(level, x, y, z, Items.PAPER, be.paper());
            drop(level, x, y, z, ModItems.WOODEN_WORD_TABLET.get(), be.tablets());
        }
        super.onRemove(state, level, pos, newState, moving);
    }

    private static void drop(Level level, double x, double y, double z, net.minecraft.world.item.Item item, int count) {
        while (count > 0) {
            int n = Math.min(count, item.getDefaultMaxStackSize());
            Containers.dropItemStack(level, x, y, z, new ItemStack(item, n));
            count -= n;
        }
    }
}
