package de.scribery;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Talgkerze: eine Kerze wie die aus Vanilla (bis zu vier, anzuenden, loeschen, unter Wasser setzen), sieht auch genauso aus,
 * qualmt aber deutlich mehr, weil Talg schlechter brennt als Bienenwachs. Rezept: Faden ueber Talg (siehe candle_from_tallow).
 * Steht im Tag minecraft:candles, passt also zum Rezept des Scribe's Lectern.
 */
public class TallowCandleBlock extends CandleBlock {
    public static final MapCodec<TallowCandleBlock> CODEC = simpleCodec(TallowCandleBlock::new);

    public TallowCandleBlock(Properties props) {
        super(props);
    }

    @Override
    public MapCodec<CandleBlock> codec() {
        @SuppressWarnings("unchecked")
        MapCodec<CandleBlock> c = (MapCodec<CandleBlock>) (MapCodec<?>) CODEC;
        return c;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        super.animateTick(state, level, pos, random);
        if (!state.getValue(LIT)) return;
        // Mehr Qualm als Vanilla (dort hoechstens 30 % Rauch je Kerze und Tick): fast immer duenner Rauch, oft eine Rauchfahne
        for (Vec3 offset : getParticleOffsets(state)) {
            double x = pos.getX() + offset.x, y = pos.getY() + offset.y + 0.1, z = pos.getZ() + offset.z;
            if (random.nextFloat() < 0.7F) level.addParticle(ParticleTypes.SMOKE, x, y, z, 0.0, 0.01, 0.0);
            if (random.nextFloat() < 0.25F) level.addParticle(ParticleTypes.LARGE_SMOKE, x, y + 0.05, z, 0.0, 0.02, 0.0);
        }
    }
}
