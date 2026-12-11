package de.scribery;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Presse und Lettern-Schrank: Rechtsklick oeffnet die gemeinsame Druck-Oberflaeche. Welche Teile sie
 * zeigt, haengt davon ab, welche Stationen angrenzen.
 */
public class GroupStationBlock extends FacingBlock implements EntityBlock {
    /** Es liegt ein gedruckter Bogen auf der Presse. */
    public static final BooleanProperty LOADED = BooleanProperty.create("loaded");

    public static final MapCodec<GroupStationBlock> CODEC = simpleCodec(GroupStationBlock::new);

    public GroupStationBlock(Properties props) {
        super(props);
        registerDefaultState(defaultBlockState().setValue(LOADED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(LOADED);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PressBlockEntity(pos, state);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!state.is(newState.getBlock()) && !level.isClientSide && level.getBlockEntity(pos) instanceof PressBlockEntity be) {
            be.dropTray(level, pos);
        }
        super.onRemove(state, level, pos, newState, moving);
    }

    @Override
    protected double[][] boxes() {
        return StationShapes.PRINTING_PRESS;
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        // Schleichen: die liegenden Boegen nehmen, ohne die Oberflaeche zu oeffnen
        if (player.isShiftKeyDown()) {
            if (!level.isClientSide && level.getBlockEntity(pos) instanceof PressBlockEntity be) be.giveTray(player);
        } else if (level.isClientSide) de.scribery.client.ClientHooks.openPress(pos);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
