package de.scribery;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Die Presse: haelt die gedruckten Boegen, bis sie jemand nimmt. Ihr Blockzustand zeigt, ob eines daliegt. */
public class PressBlockEntity extends TrayBlockEntity {
    public PressBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PRESS.get(), pos, state);
    }

    @Override
    protected void trayChanged() {
        if (level != null && getBlockState().hasProperty(GroupStationBlock.LOADED)) {
            BlockState want = getBlockState().setValue(GroupStationBlock.LOADED, !tray().isEmpty());
            if (want != getBlockState()) level.setBlock(worldPosition, want, 3);
        }
        super.trayChanged();
    }

    /** Die Presse im Stationsnetz um {@code start} (bei mehreren immer dieselbe), oder null. Server und Client. */
    public static BlockPos find(Level level, BlockPos start) {
        BlockPos best = null;
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        queue.add(start);
        seen.add(start);
        while (!queue.isEmpty() && seen.size() < 256) {
            BlockPos p = queue.poll();
            Block b = level.getBlockState(p).getBlock();
            boolean press = b == ModBlocks.PRINTING_PRESS.get();
            if (!press && b != ModBlocks.LETTER_CABINET.get() && b != ModBlocks.TRANSLATOR_DESK.get()
                    && b != ModBlocks.SCRIBE_LECTERN.get()) continue;
            if (press && (best == null || p.asLong() < best.asLong())) best = p;
            for (Direction d : Direction.Plane.HORIZONTAL) {
                BlockPos n = p.relative(d);
                if (seen.add(n)) queue.add(n);
            }
        }
        return best;
    }
}
