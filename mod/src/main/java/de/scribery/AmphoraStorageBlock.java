package de.scribery;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Lager-Amphore: rote Amphore mit Korkstopfen und neun Plaetzen im Inneren (ein Rechtsklick oeffnet sie). Gleiche Form wie
 * die Amphore, siehe {@link AmphoraBlock}. Rezept wie eine Truhe aus Scherben, siehe art/gen_lamp_amphora.py.
 */
public class AmphoraStorageBlock extends BaseEntityBlock {
    public static final MapCodec<AmphoraStorageBlock> CODEC = simpleCodec(AmphoraStorageBlock::new);
    public static final net.minecraft.world.level.block.state.properties.DirectionProperty FACING = net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;
    /** Henkel im Modell links und rechts (Blickrichtung Norden); StationShapes dreht die Form mit. */
    private static final java.util.Map<net.minecraft.core.Direction, VoxelShape> SHAPES = StationShapes.build(new double[][] {
            {5, 0, 5, 11, 2, 11}, {3, 2, 3, 13, 10, 13}, {4, 10, 4, 12, 12, 12},
            {6, 12, 6, 10, 15, 10}, {6, 15, 6, 10, 16, 10}, {4, 12, 7, 6, 15, 9}, {10, 12, 7, 12, 15, 9}});

    public AmphoraStorageBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(FACING, net.minecraft.core.Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(net.minecraft.world.level.block.state.StateDefinition.Builder<net.minecraft.world.level.block.Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(net.minecraft.world.item.context.BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    protected BlockState rotate(BlockState state, net.minecraft.world.level.block.Rotation rot) {
        return state.setValue(FACING, rot.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, net.minecraft.world.level.block.Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new AmphoraStorageBlockEntity(pos, state);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPES.get(state.getValue(FACING));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (level.getBlockEntity(pos) instanceof AmphoraStorageBlockEntity amphora) player.openMenu(amphora);
        return InteractionResult.CONSUME;
    }

    /** Der Inhalt bleibt im Item (Loot-Tabelle kopiert die Komponente container), wie bei der Schulkerbox: kein Ausschuetten. */
    @Override
    public void appendHoverText(ItemStack stack, net.minecraft.world.item.Item.TooltipContext ctx,
                                java.util.List<net.minecraft.network.chat.Component> tip, net.minecraft.world.item.TooltipFlag flag) {
        super.appendHoverText(stack, ctx, tip, flag);
        var contents = stack.get(net.minecraft.core.component.DataComponents.CONTAINER);
        if (contents == null) return;
        int shown = 0, more = 0;
        for (ItemStack s : contents.nonEmptyItems()) {
            if (shown < 5) {
                tip.add(net.minecraft.network.chat.Component.translatable("container.shulkerBox.itemCount", s.getHoverName(), s.getCount()));
                shown++;
            } else {
                more++;
            }
        }
        if (more > 0) tip.add(net.minecraft.network.chat.Component.translatable("container.shulkerBox.more", more)
                .withStyle(net.minecraft.ChatFormatting.ITALIC));
    }
}
