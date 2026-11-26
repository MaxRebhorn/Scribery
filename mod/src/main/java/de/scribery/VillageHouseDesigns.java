package de.scribery;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.FrontAndTop;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.JigsawBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.entity.JigsawBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;

/**
 * Entwuerfe fuer Schreiberhaeuser in den Doerfern, nebeneinander in einer Testwelt (Befehl {@code /scribery_villagehouses}).
 * Die drei vorhandenen (Ebene, Taiga, Schnee) werden aus ihren Vorlagen gesetzt, die neuen (Wueste, Savanne, Schreibstand,
 * Scriptorium) aus Code. Alle sind so gebaut wie die Vorlagen: Strasse an der Seite z = 0, Jigsaw fuer den Eingang und fuer den
 * Platz des Dorfbewohners, damit man sie in der Testwelt von Hand anpassen und mit dem Structure Block als Vorlage speichern kann.
 */
public final class VillageHouseDesigns {
    /** Ein Entwurf: Name, Groesse (x, y, z) und der Baumeister. */
    record Design(String name, int w, int h, int d, java.util.function.Consumer<Builder> build) {}

    static final List<Design> NEW = List.of(
            new Design("desert", 9, 10, 11, VillageHouseDesigns::desert),
            new Design("savanna", 9, 10, 11, VillageHouseDesigns::savanna),
            new Design("stall", 7, 8, 6, VillageHouseDesigns::stall),
            new Design("scriptorium", 11, 14, 13, VillageHouseDesigns::scriptorium));

    private static final String[] EXISTING = { "plains", "taiga", "snowy" };
    private static final int SPACING = 18;

    private VillageHouseDesigns() {}

    // ------------------------------------------------------------------ alle nebeneinander setzen

    /** Setzt alle Entwuerfe in einer Reihe nach Osten, ab {@code start} (Oberflaeche des Bodens). Liefert die Zahl der Haeuser. */
    public static int placeAll(ServerLevel level, BlockPos start) {
        int i = 0;
        for (String style : EXISTING) {
            BlockPos o = start.offset(i * SPACING, 0, 0);
            clearArea(level, o, 9, 11, style);
            var tpl = level.getStructureManager().get(ResourceLocation.fromNamespaceAndPath(Scribery.MODID, "village_scribe_house_" + style));
            if (tpl.isPresent()) {
                tpl.get().placeInWorld(level, o, o, new StructurePlaceSettings().setIgnoreEntities(true), RandomSource.create(1L), 2);
            }
            sign(level, o.offset(4, 1, -4), style + " (existing)");
            i++;
        }
        for (Design d : NEW) {
            BlockPos o = start.offset(i * SPACING, 0, 0);
            clearArea(level, o, d.w(), d.d(), d.name());
            d.build().accept(new Builder(level, o));
            sign(level, o.offset(d.w() / 2, 1, -4), d.name() + " (new)");
            i++;
        }
        return i;
    }

    /** Raeumt Platz (Luft darueber, Rasen darunter) und legt vor dem Haus ein Stueck Dorfstrasse. */
    private static void clearArea(ServerLevel level, BlockPos o, int w, int d, String name) {
        for (int x = -3; x < w + 3; x++) {
            for (int z = -6; z < d + 3; z++) {
                BlockPos p = o.offset(x, 0, z);
                level.setBlock(p, z >= -3 && z <= -1 ? Blocks.DIRT_PATH.defaultBlockState() : Blocks.GRASS_BLOCK.defaultBlockState(), 2);
                for (int y = 1; y <= 18; y++) level.setBlock(p.above(y), Blocks.AIR.defaultBlockState(), 2);
            }
        }
    }

    private static void sign(ServerLevel level, BlockPos pos, String text) {
        level.setBlock(pos, Blocks.OAK_SIGN.defaultBlockState().setValue(StandingSignBlock.ROTATION, 8), 2);
        if (level.getBlockEntity(pos) instanceof SignBlockEntity s) {
            s.setText(s.getFrontText().setMessage(0, Component.literal(text)), true);
            s.setChanged();
        }
    }

    // ------------------------------------------------------------------ Baumeister

    /** Setzt Bloecke relativ zur kleinsten Ecke der Vorlage (x = Breite, y = Hoehe, z = Tiefe, Strasse bei z = 0). */
    static final class Builder {
        final ServerLevel level;
        final BlockPos o;

        Builder(ServerLevel level, BlockPos o) {
            this.level = level;
            this.o = o;
        }

        void put(int x, int y, int z, BlockState s) {
            level.setBlock(o.offset(x, y, z), s, 2);
        }

        void put(int x, int y, int z, Block b) {
            put(x, y, z, b.defaultBlockState());
        }

        void fill(int x1, int y1, int z1, int x2, int y2, int z2, Block b) {
            for (int x = x1; x <= x2; x++) for (int y = y1; y <= y2; y++) for (int z = z1; z <= z2; z++) put(x, y, z, b);
        }

        /** Die Aussenwand eines Rechtecks (nur der Rand) in den Hoehen y1 bis y2. */
        void ring(int x1, int z1, int x2, int z2, int y1, int y2, Block b) {
            for (int y = y1; y <= y2; y++) {
                for (int x = x1; x <= x2; x++) { put(x, y, z1, b); put(x, y, z2, b); }
                for (int z = z1; z <= z2; z++) { put(x1, y, z, b); put(x2, y, z, b); }
            }
        }

        BlockState facing(Block b, Direction d) {
            return b.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, d);
        }

        BlockState stair(Block b, Direction ascending) {
            return b.defaultBlockState().setValue(StairBlock.FACING, ascending).setValue(StairBlock.HALF, Half.BOTTOM);
        }

        BlockState slab(Block b, boolean top) {
            return b.defaultBlockState().setValue(BlockStateProperties.SLAB_TYPE, top ? SlabType.TOP : SlabType.BOTTOM);
        }

        BlockState pillar(Block log) {
            return log.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
        }

        void door(int x, int y, int z, Block door, Direction facing) {
            BlockState lower = door.defaultBlockState().setValue(DoorBlock.FACING, facing).setValue(DoorBlock.HINGE, DoorHingeSide.LEFT)
                    .setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER);
            put(x, y, z, lower);
            put(x, y + 1, z, lower.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        }

        void jigsaw(int x, int y, int z, FrontAndTop orientation, String name, String pool, String finalState, JigsawBlockEntity.JointType joint) {
            put(x, y, z, Blocks.JIGSAW.defaultBlockState().setValue(JigsawBlock.ORIENTATION, orientation));
            if (level.getBlockEntity(o.offset(x, y, z)) instanceof JigsawBlockEntity be) {
                be.setName(ResourceLocation.parse(name));
                be.setTarget(ResourceLocation.parse(name));
                be.setPool(ResourceKey.create(Registries.TEMPLATE_POOL, ResourceLocation.parse(pool)));
                be.setFinalState(finalState);
                be.setJoint(joint);
                be.setChanged();
            }
        }

        /** Eingang zur Strasse und Platz fuer den Dorfbewohner, wie bei den Vorlagen. */
        void jigsaws(int entranceX, int villagerX, int villagerZ, String villagers, String floorBlock) {
            jigsaw(entranceX, 1, 0, FrontAndTop.NORTH_UP, "minecraft:building_entrance", "minecraft:empty", "minecraft:structure_void",
                    JigsawBlockEntity.JointType.ALIGNED);
            jigsaw(villagerX, 1, villagerZ, FrontAndTop.UP_NORTH, "minecraft:bottom", villagers, floorBlock, JigsawBlockEntity.JointType.ROLLABLE);
        }
    }

    /** Die Einrichtung im Raum von 5 x 6 Feldern (x 2 bis 6, z 3 bis 8), wie im Haus der Ebene. */
    private static void furnish(Builder b, Block carpet, Block potted) {
        b.put(2, 2, 7, b.facing(ModBlocks.SCRIBE_LECTERN.get(), Direction.EAST));
        for (int x = 2; x <= 5; x++) for (int y = 2; y <= 3; y++) b.put(x, y, 8, b.facing(ModBlocks.BOOKSHELF.get(), Direction.NORTH));
        b.put(6, 2, 5, b.facing(ModBlocks.PRINTING_PRESS.get(), Direction.WEST));
        b.put(6, 2, 4, b.facing(ModBlocks.LETTER_CABINET.get(), Direction.WEST));
        BlockState bed = Blocks.RED_BED.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH);
        b.put(6, 2, 7, bed.setValue(BlockStateProperties.BED_PART, BedPart.FOOT));
        b.put(6, 2, 8, bed.setValue(BlockStateProperties.BED_PART, BedPart.HEAD));
        b.fill(3, 2, 4, 4, 2, 5, carpet);
        b.put(4, 4, 5, Blocks.LANTERN.defaultBlockState().setValue(BlockStateProperties.HANGING, true));
        b.put(4, 4, 8, Blocks.WHITE_CANDLE.defaultBlockState().setValue(BlockStateProperties.LIT, true));
        b.put(2, 2, 3, Blocks.BARREL);
        b.put(6, 2, 3, potted);
    }

    // ------------------------------------------------------------------ Wuestenhaus: Sandstein, Flachdach mit Terrasse

    private static void desert(Builder b) {
        Block wall = Blocks.SANDSTONE, cut = Blocks.CUT_SANDSTONE, smooth = Blocks.SMOOTH_SANDSTONE;
        b.fill(0, 0, 0, 8, 9, 10, Blocks.STRUCTURE_VOID);
        b.fill(2, 2, 3, 6, 4, 8, Blocks.AIR);
        b.fill(3, 2, 1, 5, 4, 1, Blocks.AIR);
        b.fill(1, 0, 1, 7, 0, 9, wall);
        b.fill(2, 1, 3, 6, 1, 8, smooth);
        b.ring(1, 2, 7, 9, 1, 1, wall);
        b.ring(1, 2, 7, 9, 2, 4, wall);
        b.ring(1, 2, 7, 9, 2, 2, Blocks.ORANGE_TERRACOTTA);                       // Band am Fuss, wie bei den Vanilla-Wuestenhaeusern
        for (int[] c : new int[][] {{1, 2}, {7, 2}, {1, 9}, {7, 9}}) for (int y = 1; y <= 4; y++) b.put(c[0], y, c[1], cut);
        for (int[] w : new int[][] {{1, 4}, {1, 7}, {7, 4}, {7, 7}, {2, 2}, {6, 2}}) b.put(w[0], 3, w[1], Blocks.GLASS_PANE);
        b.put(4, 3, 9, Blocks.GLASS_PANE);
        b.door(4, 2, 2, Blocks.JUNGLE_DOOR, Direction.NORTH);
        b.put(4, 1, 1, b.stair(Blocks.SANDSTONE_STAIRS, Direction.SOUTH));
        b.put(3, 1, 1, wall); b.put(5, 1, 1, wall);
        b.put(3, 2, 1, Blocks.SANDSTONE_WALL); b.put(5, 2, 1, Blocks.SANDSTONE_WALL);
        b.put(3, 3, 1, Blocks.LANTERN); b.put(5, 3, 1, Blocks.LANTERN);
        // Sonnensegel ueber dem Eingang: Streifen aus orangener und weisser Wolle
        for (int x = 3; x <= 5; x++) {
            Block wool = x == 4 ? Blocks.WHITE_WOOL : Blocks.ORANGE_WOOL;
            b.put(x, 4, 0, wool);
            b.put(x, 4, 1, wool);
        }
        // Flachdach mit Brustwehr und Terrasse
        b.fill(1, 5, 2, 7, 5, 9, smooth);
        for (int x = 1; x <= 7; x++) { b.put(x, 6, 2, b.slab(Blocks.SANDSTONE_SLAB, false)); b.put(x, 6, 9, b.slab(Blocks.SANDSTONE_SLAB, false)); }
        for (int z = 2; z <= 9; z++) { b.put(1, 6, z, b.slab(Blocks.SANDSTONE_SLAB, false)); b.put(7, 6, z, b.slab(Blocks.SANDSTONE_SLAB, false)); }
        for (int[] c : new int[][] {{1, 2}, {7, 2}, {1, 9}, {7, 9}}) b.put(c[0], 6, c[1], Blocks.SANDSTONE_WALL);
        b.put(2, 6, 3, Blocks.POTTED_CACTUS);
        b.put(6, 6, 3, Blocks.POTTED_DEAD_BUSH);
        b.put(3, 6, 8, Blocks.BARREL);
        b.put(5, 6, 8, b.stair(Blocks.SANDSTONE_STAIRS, Direction.NORTH));
        furnish(b, Blocks.ORANGE_CARPET, Blocks.POTTED_CACTUS);
        // Amphoren als Schmuck neben der Tuer und auf dem Dach
        b.put(2, 2, 4, ModBlocks.AMPHORA.get());
        b.put(2, 6, 7, ModBlocks.AMPHORA.get());
        b.jigsaws(4, 4, 6, "minecraft:village/desert/villagers", "minecraft:smooth_sandstone");
    }

    // ------------------------------------------------------------------ Savannenhaus: Akazie, Terrakotta, Veranda

    private static void savanna(Builder b) {
        Block planks = Blocks.ACACIA_PLANKS, log = Blocks.ACACIA_LOG;
        b.fill(0, 0, 0, 8, 9, 10, Blocks.STRUCTURE_VOID);
        b.fill(2, 2, 3, 6, 4, 8, Blocks.AIR);
        b.fill(3, 2, 1, 5, 4, 1, Blocks.AIR);
        b.fill(1, 0, 1, 7, 0, 9, Blocks.DIRT);
        b.fill(2, 1, 3, 6, 1, 8, planks);
        b.ring(1, 2, 7, 9, 1, 1, Blocks.COBBLESTONE);
        b.ring(1, 2, 7, 9, 2, 4, planks);
        b.ring(1, 2, 7, 9, 2, 2, Blocks.ORANGE_TERRACOTTA);
        b.ring(1, 2, 7, 9, 4, 4, Blocks.WHITE_TERRACOTTA);
        BlockState pillar = b.pillar(log);
        for (int[] c : new int[][] {{1, 2}, {7, 2}, {1, 9}, {7, 9}}) for (int y = 1; y <= 4; y++) b.put(c[0], y, c[1], pillar);
        for (int[] w : new int[][] {{1, 4}, {1, 7}, {7, 4}, {7, 7}, {2, 2}, {6, 2}}) b.put(w[0], 3, w[1], Blocks.GLASS_PANE);
        b.put(4, 3, 9, Blocks.GLASS_PANE);
        b.door(4, 2, 2, Blocks.ACACIA_DOOR, Direction.NORTH);
        // Veranda: zwei Pfosten, ein Dach aus Platten, Strohballen und Laternen
        b.put(4, 1, 1, b.stair(Blocks.ACACIA_STAIRS, Direction.SOUTH));
        b.put(3, 1, 1, Blocks.COBBLESTONE); b.put(5, 1, 1, Blocks.COBBLESTONE);
        for (int y = 2; y <= 3; y++) { b.put(3, y, 1, Blocks.ACACIA_FENCE); b.put(5, y, 1, Blocks.ACACIA_FENCE); }
        b.put(3, 3, 0, Blocks.LANTERN); b.put(5, 3, 0, Blocks.LANTERN);
        b.fill(2, 4, 0, 6, 4, 1, planks);
        b.put(2, 2, 1, Blocks.HAY_BLOCK);
        b.put(6, 2, 1, Blocks.HAY_BLOCK);
        // Schraegdach: aussen Stufen, innen Planken, oben eine Platte
        for (int z = 1; z <= 10; z++) {
            b.put(0, 5, z, b.stair(Blocks.ACACIA_STAIRS, Direction.EAST)); b.put(8, 5, z, b.stair(Blocks.ACACIA_STAIRS, Direction.WEST));
            b.fill(1, 5, z, 7, 5, z, planks);
            b.put(1, 6, z, b.stair(Blocks.ACACIA_STAIRS, Direction.EAST)); b.put(7, 6, z, b.stair(Blocks.ACACIA_STAIRS, Direction.WEST));
            b.fill(2, 6, z, 6, 6, z, Blocks.ORANGE_TERRACOTTA);
        }
        b.fill(2, 7, 2, 6, 7, 10, Blocks.AIR);
        furnish(b, Blocks.ORANGE_CARPET, Blocks.POTTED_ACACIA_SAPLING);
        b.put(2, 2, 4, ModBlocks.AMPHORA_STORAGE.get());
        b.jigsaws(4, 4, 6, "minecraft:village/savanna/villagers", "minecraft:acacia_planks");
    }

    // ------------------------------------------------------------------ Schreibstand: kleine Bude an der Strasse

    private static void stall(Builder b) {
        Block planks = Blocks.OAK_PLANKS, log = Blocks.OAK_LOG;
        b.fill(0, 0, 0, 6, 7, 5, Blocks.STRUCTURE_VOID);
        b.fill(1, 1, 1, 5, 4, 4, Blocks.AIR);
        b.fill(0, 0, 0, 6, 0, 5, Blocks.DIRT_PATH);
        b.fill(1, 0, 1, 5, 0, 4, Blocks.DIRT);
        b.fill(1, 1, 1, 5, 1, 4, planks);                                             // Boden der Bude
        BlockState pillar = b.pillar(log);
        for (int[] c : new int[][] {{1, 1}, {5, 1}, {1, 4}, {5, 4}}) for (int y = 2; y <= 5; y++) b.put(c[0], y, c[1], pillar);
        // Seitenwaende bis zur halben Hoehe, Rueckwand mit Regal
        for (int z = 2; z <= 3; z++) { b.fill(1, 2, z, 1, 3, z, planks); b.fill(5, 2, z, 5, 3, z, planks); }
        for (int x = 2; x <= 4; x++) for (int y = 2; y <= 3; y++) b.put(x, y, 4, b.facing(ModBlocks.BOOKSHELF.get(), Direction.NORTH));
        // Theke an der Strasse mit dem Pult
        b.put(2, 2, 1, b.slab(Blocks.OAK_SLAB, false)); b.put(4, 2, 1, b.slab(Blocks.OAK_SLAB, false));
        b.put(3, 2, 1, b.facing(ModBlocks.SCRIBE_LECTERN.get(), Direction.NORTH));
        b.put(4, 2, 3, Blocks.BARREL);
        b.put(2, 2, 3, ModBlocks.AMPHORA.get());
        // Dach aus Platten mit gestreiftem Vordach (rot und weiss)
        b.fill(0, 5, 1, 6, 5, 4, planks);
        for (int x = 0; x <= 6; x++) {
            Block wool = x % 2 == 0 ? Blocks.RED_WOOL : Blocks.WHITE_WOOL;
            b.put(x, 5, 0, wool);
            b.put(x, 4, 0, wool == Blocks.RED_WOOL ? Blocks.RED_CARPET : Blocks.WHITE_CARPET);
        }
        b.put(3, 4, 2, Blocks.LANTERN.defaultBlockState().setValue(BlockStateProperties.HANGING, true));
        b.jigsaws(3, 3, 3, "minecraft:village/plains/villagers", "minecraft:oak_planks");
    }

    // ------------------------------------------------------------------ Scriptorium: zwei Stockwerke mit Balkon

    private static void scriptorium(Builder b) {
        Block planks = Blocks.OAK_PLANKS, log = Blocks.OAK_LOG, stairs = Blocks.OAK_STAIRS;
        int w = 11, d = 13;
        b.fill(0, 0, 0, w - 1, 13, d - 1, Blocks.STRUCTURE_VOID);
        b.fill(2, 2, 3, w - 3, 4, d - 3, Blocks.AIR);
        b.fill(2, 6, 3, w - 3, 8, d - 3, Blocks.AIR);
        b.fill(4, 2, 1, 6, 4, 1, Blocks.AIR);
        b.fill(1, 0, 1, w - 2, 0, d - 2, Blocks.DIRT);
        b.fill(2, 1, 3, w - 3, 1, d - 3, planks);
        b.ring(1, 2, w - 2, d - 2, 1, 1, Blocks.COBBLESTONE);
        b.ring(1, 2, w - 2, d - 2, 2, 8, planks);
        b.ring(1, 2, w - 2, d - 2, 5, 5, log);                                       // Balken in Deckenhoehe
        b.fill(2, 5, 3, w - 3, 5, d - 3, planks);                                     // Zwischendecke
        BlockState pillar = b.pillar(log);
        for (int[] c : new int[][] {{1, 2}, {w - 2, 2}, {1, d - 2}, {w - 2, d - 2}}) for (int y = 1; y <= 8; y++) b.put(c[0], y, c[1], pillar);
        // Fenster unten und oben
        for (int z = 5; z <= d - 4; z += 3) { b.put(1, 3, z, Blocks.GLASS_PANE); b.put(w - 2, 3, z, Blocks.GLASS_PANE); b.put(1, 7, z, Blocks.GLASS_PANE); b.put(w - 2, 7, z, Blocks.GLASS_PANE); }
        for (int x : new int[] {3, 7}) { b.put(x, 3, 2, Blocks.GLASS_PANE); b.put(x, 7, 2, Blocks.GLASS_PANE); }
        b.put(5, 7, d - 2, Blocks.GLASS_PANE);
        // Tuer, Stufe, Vorbau; oben eine Tuer auf den Balkon
        b.door(5, 2, 2, Blocks.OAK_DOOR, Direction.NORTH);
        b.put(5, 1, 1, b.stair(stairs, Direction.SOUTH));
        b.put(4, 1, 1, Blocks.COBBLESTONE); b.put(6, 1, 1, Blocks.COBBLESTONE);
        b.put(4, 2, 1, Blocks.OAK_FENCE); b.put(6, 2, 1, Blocks.OAK_FENCE);
        b.put(4, 3, 1, Blocks.LANTERN); b.put(6, 3, 1, Blocks.LANTERN);
        b.door(5, 6, 2, Blocks.OAK_DOOR, Direction.NORTH);
        b.fill(3, 5, 0, 7, 5, 1, planks);                                             // Balkon
        for (int x = 3; x <= 7; x++) b.put(x, 6, 0, Blocks.OAK_FENCE);
        b.put(3, 6, 1, Blocks.OAK_FENCE); b.put(7, 6, 1, Blocks.OAK_FENCE);
        // Treppe an der Ostwand: unten nach oben, Loch in der Decke
        for (int i = 0; i < 4; i++) b.put(w - 3, 2 + i, 4 + i, b.stair(stairs, Direction.SOUTH));
        b.fill(w - 3, 5, 5, w - 3, 5, 8, Blocks.AIR);
        // Giebeldach quer ueber die Breite
        for (int z = 1; z <= d - 1; z++) {
            for (int k = 0; k < 5; k++) {
                b.put(k, 9 + k, z, b.stair(stairs, Direction.EAST)); b.put(w - 1 - k, 9 + k, z, b.stair(stairs, Direction.WEST));
                if (k < 4) { b.fill(k + 1, 9 + k, z, w - 2 - k, 9 + k, z, planks); }
            }
            b.put(5, 13, z, b.slab(Blocks.OAK_SLAB, false));
        }
        // unten: Pult, Presse, Schrank, Regale; oben: Uebersetzungstisch, Archiv, Regale, Bett
        b.put(2, 2, 8, b.facing(ModBlocks.SCRIBE_LECTERN.get(), Direction.EAST));
        b.put(8, 2, 10, b.facing(ModBlocks.PRINTING_PRESS.get(), Direction.WEST));
        b.put(8, 2, 9, b.facing(ModBlocks.LETTER_CABINET.get(), Direction.WEST));
        for (int x = 3; x <= 7; x++) for (int y = 2; y <= 3; y++) b.put(x, y, d - 3, b.facing(ModBlocks.BOOKSHELF.get(), Direction.NORTH));
        b.fill(4, 2, 5, 6, 2, 6, Blocks.RED_CARPET);
        b.put(5, 4, 6, Blocks.LANTERN.defaultBlockState().setValue(BlockStateProperties.HANGING, true));
        b.put(3, 6, d - 4, b.facing(ModBlocks.TRANSLATOR_DESK.get(), Direction.SOUTH));
        b.put(7, 6, d - 4, b.facing(ModBlocks.MANUSCRIPT_ARCHIVE.get(), Direction.SOUTH));
        for (int x = 3; x <= 7; x++) b.put(x, 6, d - 3, b.facing(ModBlocks.BOOKSHELF.get(), Direction.NORTH));
        BlockState bed = Blocks.RED_BED.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH);
        b.put(2, 6, 5, bed.setValue(BlockStateProperties.BED_PART, BedPart.FOOT));
        b.put(2, 6, 6, bed.setValue(BlockStateProperties.BED_PART, BedPart.HEAD));
        b.put(5, 8, 7, Blocks.LANTERN.defaultBlockState().setValue(BlockStateProperties.HANGING, true));
        b.put(2, 2, 3, Blocks.BARREL);
        b.jigsaws(5, 5, 7, "minecraft:village/plains/villagers", "minecraft:oak_planks");
    }
}
