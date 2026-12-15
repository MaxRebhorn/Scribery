package de.scribery;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Das Manuscript Archive. Rechtsklick mit einem Fragment, einem gedruckten oder einem uebersetzten Bogen traegt es in die
 * Sammlung dieses Archivs ein (das Item wandert hinein; im Archiv-Screen nimmt ein Klick es wieder heraus, der Fortschritt
 * bleibt). Die Sammlung gehoert dem Block: Alle, die hier eintragen, teilen sie. Ein Duplikat bleibt beim Spieler und ist
 * fuer den Scribe Villager. Rechtsklick mit leerer Hand oeffnet den Text des Evangeliums mit seinen drei Spalten.
 */
public class ArchiveBlock extends FacingBlock implements EntityBlock {
    public static final MapCodec<ArchiveBlock> CODEC = simpleCodec(ArchiveBlock::new);

    public ArchiveBlock(Properties props) {
        super(props);
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ArchiveBlockEntity(pos, state);
    }

    /** Das Archiv an dieser Stelle, mit dem alten Spieler-Archiv zusammengefuehrt, falls noch nicht geschehen; sonst null. */
    static ArchiveBlockEntity archiveFor(ServerPlayer player, BlockPos pos) {
        if (!(player.level().getBlockEntity(pos) instanceof ArchiveBlockEntity archive)) return null;
        ArchiveService.migrate(archive, player);
        return archive;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        boolean fragment = held.getItem() instanceof ManuscriptFragmentItem;
        boolean printed = held.is(ModItems.PRINTED_SHEET.get()), translated = held.is(ModItems.TRANSLATED_SHEET.get());
        if (!fragment && !printed && !translated) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (level.isClientSide) return ItemInteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer sp)) return ItemInteractionResult.CONSUME;
        ArchiveBlockEntity archive = archiveFor(sp, pos);
        if (archive == null) return ItemInteractionResult.CONSUME;

        String held0 = fragment ? held.get(ModComponents.MANUSCRIPT.get()) : null;
        if (held0 != null && held0.indexOf('+') >= 0) {
            // Gestitchter Text: faellt im Archiv in seine Teile auseinander
            var parts = java.util.Arrays.asList(held0.split("\\+"));
            if (Manuscripts.stitchIndex(parts) < 0) return ItemInteractionResult.CONSUME;
            ArchiveService.unstitch(archive, sp, parts);
            if (!player.getAbilities().instabuild) held.shrink(1);
            level.playSound(null, pos, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 1f, 1f);
            ArchiveService.message(player, "The stitched text falls apart into its parts. Take them out one by one.");
            ArchiveService.sync(sp, archive);
            return ItemInteractionResult.CONSUME;
        }

        ArchiveService.Result result;
        SheetData sheet = fragment ? null : held.get(ModComponents.SHEET.get());
        if (fragment) {
            result = ArchiveService.registerFragment(archive, held);
        } else {
            result = sheet == null ? ArchiveService.Result.NOT_ACCEPTED : ArchiveService.registerSheet(archive, sheet, translated);
        }
        String id = fragment ? held.get(ModComponents.MANUSCRIPT.get()) : null;
        String sheetKey = sheet == null ? null : ArchiveService.sheetKey(sheet);
        boolean putBack = result == ArchiveService.Result.ALREADY_THERE
                && (fragment ? id != null && !archive.isStored(id) : sheetKey != null && !archive.isStored(sheetKey));
        if (putBack) {
            // schon eingetragen, aber herausgenommen: wieder einlagern
            if (fragment) ArchiveService.storeFragment(archive, sp, id);
            else archive.store(sheetKey);
            if (!player.getAbilities().instabuild) held.shrink(1);
            level.playSound(null, pos, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 1f, 1f);
            ArchiveService.message(player, "Put back into the archive.");
            ArchiveService.sync(sp, archive);
            return ItemInteractionResult.CONSUME;
        }
        switch (result) {
            case ADDED -> {
                if (fragment) ArchiveService.storeFragment(archive, sp, id);   // Item wandert ins Archiv
                if (!player.getAbilities().instabuild) held.shrink(1);
                level.playSound(null, pos, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 1f, 1f);
                ArchiveService.message(player, fragment ? "Filed in the archive: the Greek text is now in its collection. Click its Greek text in the archive to take it out again."
                        : translated ? "Filed in the archive: the translation is now in its collection. Click it there to take the sheet out again."
                        : "Filed in the archive: the transliteration is now in its collection. Click it there to take the sheet out again.");
                ArchiveService.sync(sp, archive);
            }
            case ALREADY_THERE -> ArchiveService.message(player, fragment
                    ? "This archive already has this one. Keep it as a duplicate: the Scribe takes loose fragments."
                    : "This archive already has this one. Keep it as a duplicate.");
            case NOT_ACCEPTED -> ArchiveService.message(player, "The archive cannot file this.");
        }
        return ItemInteractionResult.CONSUME;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) {
            de.scribery.client.ClientHooks.openArchive(pos);
        } else if (player instanceof ServerPlayer sp) {
            ArchiveBlockEntity archive = archiveFor(sp, pos);
            if (archive != null) ArchiveService.sync(sp, archive);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Im Kreativmodus gibt es keinen Drop: ein volles Archiv faellt trotzdem als Item heraus, wie eine Shulker-Box. */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && player.isCreative() && level.getBlockEntity(pos) instanceof ArchiveBlockEntity archive
                && !archive.isEmpty()) {
            ItemStack stack = new ItemStack(this);
            stack.applyComponents(archive.collectComponents());
            popResource(level, pos, stack);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }
}
