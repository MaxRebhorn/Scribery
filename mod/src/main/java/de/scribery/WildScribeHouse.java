package de.scribery;

import java.util.Optional;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pools.JigsawPlacement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.pools.alias.PoolAliasLookup;
import net.minecraft.world.level.levelgen.structure.structures.JigsawStructure;

/**
 * Ein einzelnes Schreiberhaus in der Wildnis, ohne Dorf (data/scribery/worldgen/structure/wild_scribe_house_*.json). Gebaut
 * wird wie bei einem Dorfhaus ueber das Jigsaw-System, also mit derselben Vorlage und einem Dorfbewohner aus dem Pool des
 * Dorftyps, der das Pult als Arbeitsplatz nimmt.
 *
 * Normalerweise entsteht nur an einem Teil der moeglichen Stellen ein Haus ({@link #CHANCE}): die Haeuser stehen ja schon in
 * den Doerfern. Hat ein anderer Mod die Doerfer ersetzt ({@link VillageCompat}), kommen unsere Haeuser dort nicht vor; dann
 * entsteht an jeder moeglichen Stelle eines.
 */
public class WildScribeHouse extends Structure {
    /** Anteil der Stellen mit Haus, wenn die Dorfhaeuser normal erscheinen. */
    static final float CHANCE = 0.35F;

    public static final MapCodec<WildScribeHouse> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            settingsCodec(i),
            StructureTemplatePool.CODEC.fieldOf("start_pool").forGetter(s -> s.startPool)).apply(i, WildScribeHouse::new));

    private final Holder<StructureTemplatePool> startPool;

    public WildScribeHouse(StructureSettings settings, Holder<StructureTemplatePool> startPool) {
        super(settings);
        this.startPool = startPool;
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext ctx) {
        if (!VillageCompat.villagesReplaced() && ctx.random().nextFloat() >= CHANCE) return Optional.empty();
        ChunkPos cp = ctx.chunkPos();
        int x = cp.getMiddleBlockX(), z = cp.getMiddleBlockZ();
        // Nur an Land: an keiner Ecke des Hauses darf Wasser stehen oder das Gelaende stark abfallen
        int base = Integer.MIN_VALUE, lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
        for (int dx = -6; dx <= 6; dx += 6) {
            for (int dz = -7; dz <= 7; dz += 7) {
                int top = ctx.chunkGenerator().getFirstOccupiedHeight(x + dx, z + dz, Heightmap.Types.WORLD_SURFACE_WG, ctx.heightAccessor(), ctx.randomState());
                int floor = ctx.chunkGenerator().getFirstOccupiedHeight(x + dx, z + dz, Heightmap.Types.OCEAN_FLOOR_WG, ctx.heightAccessor(), ctx.randomState());
                if (top != floor || floor < ctx.chunkGenerator().getSeaLevel()) return Optional.empty();
                lo = Math.min(lo, floor);
                hi = Math.max(hi, floor);
                if (dx == 0 && dz == 0) base = floor;
            }
        }
        if (hi - lo > 4) return Optional.empty();
        return JigsawPlacement.addPieces(ctx, startPool, Optional.empty(), 1, new BlockPos(x, 0, z), false,
                Optional.of(Heightmap.Types.WORLD_SURFACE_WG), 80, PoolAliasLookup.EMPTY,
                JigsawStructure.DEFAULT_DIMENSION_PADDING, JigsawStructure.DEFAULT_LIQUID_SETTINGS);
    }

    @Override
    public StructureType<?> type() {
        return ModStructures.WILD_SCRIBE_HOUSE.get();
    }
}
