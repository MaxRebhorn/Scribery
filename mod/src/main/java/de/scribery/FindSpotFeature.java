package de.scribery;

import com.mojang.serialization.Codec;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;

/**
 * Ein Fundort aus Suspicious Mud oder Suspicious Sand, nur dort, wo ringsum schon Schlamm bzw. Sand liegt (alle acht Nachbarn).
 * Es entsteht nirgends neuer Untergrund; wo es keinen Schlamm oder Sand gibt, gibt es auch keine Funde.
 */
public class FindSpotFeature extends Feature<FindSpotFeature.Config> {
    public record Config(boolean mud) implements FeatureConfiguration {
        public static final Codec<Config> CODEC = Codec.STRING.xmap(s -> new Config(s.equals("mud")), c -> c.mud() ? "mud" : "sand")
                .fieldOf("mode").codec();
    }

    public FindSpotFeature() {
        super(Config.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<Config> ctx) {
        WorldGenLevel level = ctx.level();
        RandomSource random = ctx.random();
        Block block = ctx.config().mud() ? ModBlocks.SUSPICIOUS_MUD.get() : ModBlocks.SUSPICIOUS_SAND.get();
        java.util.function.Predicate<BlockState> base = ctx.config().mud() ? s -> s.is(Blocks.MUD) : FindSpotFeature::isSand;
        // Mehrere Versuche in der Naehe: gesetzt wird nur auf vorhandenem Schlamm bzw. Sand, dessen acht Nachbarn auch so sind.
        // Es wird nie Untergrund erzeugt oder veraendert.
        boolean placed = false;
        for (int i = 0; i < 8; i++) {
            BlockPos start = ctx.origin().offset(random.nextInt(15) - 7, 0, random.nextInt(15) - 7);
            BlockPos ground = findGround(level, start);
            if (ground == null || !aroundAll(level, ground, base)) continue;
            level.setBlock(ground, block.defaultBlockState(), 2);
            placed = true;
            for (int k = 0; k < 2; k++) {
                BlockPos n = ground.offset(random.nextInt(3) - 1, 0, random.nextInt(3) - 1);
                if (aroundAll(level, n, s -> base.test(s) || s.is(block))) level.setBlock(n, block.defaultBlockState(), 2);
            }
            break;
        }
        return placed;
    }

    /** Oberster feste Untergrund in der Naehe: von etwas ueber dem Ursprung nach unten. */
    private static BlockPos findGround(WorldGenLevel level, BlockPos origin) {
        for (int dy = 2; dy >= -3; dy--) {
            BlockPos p = origin.above(dy);
            BlockState s = level.getBlockState(p);
            if ((s.is(Blocks.MUD) || isSand(s)) && !level.getBlockState(p.above()).isSolidRender(level, p.above())) return p;
        }
        return null;
    }

    private static boolean isSand(BlockState s) {
        return s.is(Blocks.SAND) || s.is(Blocks.RED_SAND);
    }

    // ------------------------------------------------------------------ Hilfen

    /** Alle acht Nachbarn auf gleicher Hoehe und der Block selbst erfuellen die Bedingung. */
    private static boolean aroundAll(WorldGenLevel level, BlockPos p, java.util.function.Predicate<BlockState> test) {
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            if (!test.test(level.getBlockState(p.offset(dx, 0, dz)))) return false;
        }
        return true;
    }

    private static void place(WorldGenLevel level, BlockPos p, Block block) {
        level.setBlock(p, block.defaultBlockState(), 2);
    }
}
