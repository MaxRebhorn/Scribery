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
 * Ein Fundort aus Suspicious Mud oder Suspicious Sand, aber nur dort, wo ringsum der passende Untergrund liegt.
 * Sand: nur auf Sand, dessen acht Nachbarn auch Sand sind. Schlamm: ein kleiner Schlammfleck (Radius 2 bis 3) im Gelaende,
 * die Fundbloecke sitzen nur in dessen Innerem, nie am Rand. So liegt kein einzelner Block mitten im Gras.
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
        BlockPos ground = findGround(level, ctx.origin());
        if (ground == null) return false;
        return ctx.config().mud() ? mud(level, random, ground) : sand(level, random, ground);
    }

    /** Oberster fester Untergrund in der Naehe: von etwas ueber dem Ursprung nach unten, Wasser und Pflanzen werden uebersprungen. */
    private static BlockPos findGround(WorldGenLevel level, BlockPos origin) {
        for (int dy = 2; dy >= -3; dy--) {
            BlockPos p = origin.above(dy);
            if (isGround(level.getBlockState(p)) && !level.getBlockState(p.above()).isSolidRender(level, p.above())) return p;
        }
        return null;
    }

    private static boolean isGround(BlockState s) {
        return s.is(BlockTags.DIRT) || s.is(BlockTags.SAND) || s.is(Blocks.GRAVEL) || s.is(Blocks.CLAY);
    }

    private static boolean isSand(BlockState s) {
        return s.is(Blocks.SAND) || s.is(Blocks.RED_SAND);
    }

    // ------------------------------------------------------------------ Sand

    private static boolean sand(WorldGenLevel level, RandomSource random, BlockPos ground) {
        if (!aroundAll(level, ground, FindSpotFeature::isSand)) return false;
        place(level, ground, ModBlocks.SUSPICIOUS_SAND.get());
        for (int i = 0; i < 2; i++) {
            BlockPos n = ground.offset(random.nextInt(3) - 1, 0, random.nextInt(3) - 1);
            if (aroundAll(level, n, FindSpotFeature::isSand)) place(level, n, ModBlocks.SUSPICIOUS_SAND.get());
        }
        return true;
    }

    // ------------------------------------------------------------------ Schlamm

    private static boolean mud(WorldGenLevel level, RandomSource random, BlockPos ground) {
        int r = 2 + random.nextInt(2);
        int y0 = ground.getY();
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                if (dx * dx + dz * dz > r * r + 1) continue;
                BlockPos col = surface(level, ground.offset(dx, 0, dz), y0);
                if (col != null) level.setBlock(col, Blocks.MUD.defaultBlockState(), 2);
            }
        }
        boolean any = false;
        for (int i = 0; i < 6 && !any; i++) {
            for (int k = 0; k < 2; k++) {
                BlockPos c = surface(level, ground.offset(random.nextInt(3) - 1, 0, random.nextInt(3) - 1), y0);
                if (c != null && aroundAll(level, c, s -> s.is(Blocks.MUD))) {
                    place(level, c, ModBlocks.SUSPICIOUS_MUD.get());
                    any = true;
                }
            }
        }
        return true;
    }

    /** Der Untergrundblock in der Spalte neben dem Ursprung (hoechstens 2 Bloecke hoeher oder tiefer), oder null. */
    private static BlockPos surface(WorldGenLevel level, BlockPos near, int y0) {
        for (int dy = 2; dy >= -2; dy--) {
            BlockPos p = new BlockPos(near.getX(), y0 + dy, near.getZ());
            BlockState s = level.getBlockState(p);
            if ((isGround(s) || s.is(Blocks.MUD)) && !level.getBlockState(p.above()).isSolidRender(level, p.above())) return p;
        }
        return null;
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
