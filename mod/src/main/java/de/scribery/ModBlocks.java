package de.scribery;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

/** Platzhalter-Blöcke der Stationen: nur Registrierung, Textur und Drop, noch keine Funktion. */
public final class ModBlocks {
    public static final Reg.Registrar<Block> BLOCKS = Reg.create(net.minecraft.core.registries.Registries.BLOCK);
    public static final Reg.ItemRegistrar BLOCK_ITEMS = Reg.items();
    public static final List<Reg.Entry<Block>> ALL = new ArrayList<>();

    private static Reg.Entry<Block> station(String id) {
        return station(id, FacingBlock::new);
    }

    private static Reg.Entry<Block> station(String id, java.util.function.Function<BlockBehaviour.Properties, Block> factory) {
        return station(id, factory, true, 0);
    }

    /** cube = false: Block mit eigenem Modell (kein Wuerfel), dann nicht lichtdicht; light: Helligkeit (Ofen am Minting Table). */
    private static Reg.Entry<Block> station(String id, java.util.function.Function<BlockBehaviour.Properties, Block> factory,
                                                boolean cube, int light) {
        Reg.Entry<Block> b = BLOCKS.register(id, () -> {
            BlockBehaviour.Properties p = BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD).strength(2.0F, 3.0F).sound(SoundType.WOOD).ignitedByLava();
            if (!cube) p = p.noOcclusion();
            if (light > 0) p = p.lightLevel(s -> light);
            return factory.apply(p);
        });
        BLOCK_ITEMS.registerSimpleBlockItem(id, b, new Item.Properties());
        ALL.add(b);
        return b;
    }

    public static final Reg.Entry<Block> SCRIBE_LECTERN = station("scribe_lectern", ScribeLecternBlock::new, false, 5);
    public static final Reg.Entry<Block> LETTER_CABINET = station("letter_cabinet", CabinetBlock::new, false, 0);
    public static final Reg.Entry<Block> PRINTING_PRESS = station("printing_press", GroupStationBlock::new, false, 0);
    public static final Reg.Entry<Block> TRANSLATOR_DESK = station("translator_desk", DeskBlock::new, false, 0);
    public static final Reg.Entry<Block> MANUSCRIPT_ARCHIVE = station("manuscript_archive", ArchiveBlock::new);
    public static final Reg.Entry<Block> MINTING_TABLE = station("minting_table",
            p -> new MintBlock(p.lightLevel(s -> s.getValue(MintBlock.LIT) ? 7 : 0)), false, 0);
    public static final Reg.Entry<Block> BOOKSHELF = station("bookshelf");

    /** Eisblock mit eingefrorenem Fragment (Testblock fuer das Modell, noch ohne Funktion). */
    public static final Reg.Entry<Block> FROZEN_FRAGMENT_BLOCK = BLOCKS.register("frozen_fragment_block",
            () -> new TransparentBlock(BlockBehaviour.Properties.of().mapColor(MapColor.ICE).strength(0.5F)
                    .sound(SoundType.GLASS).noOcclusion().isValidSpawn((st, l, p, e) -> false)
                    .isRedstoneConductor((st, l, p) -> false).isSuffocating((st, l, p) -> false)
                    .isViewBlocking((st, l, p) -> false)));
    /** Amphore (Container-Platzhalter, noch ohne Inhalt). */
    public static final Reg.Entry<Block> AMPHORA = BLOCKS.register("amphora",
            () -> new AmphoraBlock(BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_WHITE)
                    .strength(0.6F).sound(SoundType.DECORATED_POT).noOcclusion()));
    /** Schlamm mit gebleichtem Holz und Papierstuecken (Optik per Blockzustand dusted 0-3, noch keine Pinsel-Logik). */
    public static final Reg.Entry<Block> SUSPICIOUS_MUD = BLOCKS.register("suspicious_mud",
            () -> new SuspiciousFindBlock(BlockBehaviour.Properties.of().mapColor(MapColor.DIRT)
                    .strength(0.25F).sound(SoundType.MUD)));
    /** Sand mit dunklem Holz und Papierstuecken (Wueste). */
    public static final Reg.Entry<Block> SUSPICIOUS_SAND = BLOCKS.register("suspicious_sand",
            () -> new SuspiciousFindBlock(BlockBehaviour.Properties.of().mapColor(MapColor.SAND)
                    .strength(0.25F).sound(SoundType.SAND)));
    /** Asche mit verkohltem Holz und angesengtem Papier (verkohlte Fragmente). */
    public static final Reg.Entry<Block> SUSPICIOUS_ASHES = BLOCKS.register("suspicious_ashes",
            () -> new SuspiciousFindBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_GRAY)
                    .strength(0.25F).sound(SoundType.SAND)));
    /** Zerbrochene Amphoren in verschiedener Lage (Wracks, Ruinen). Modelle: art/gen_amphora_variants.py. */
    private static Reg.Entry<Block> brokenAmphora(String id, BrokenAmphoraBlock.Kind kind) {
        Reg.Entry<Block> b = BLOCKS.register(id, () -> new BrokenAmphoraBlock(kind, BlockBehaviour.Properties.of()
                .mapColor(MapColor.TERRACOTTA_WHITE).strength(0.5F).sound(SoundType.DECORATED_POT).noOcclusion()));
        BLOCK_ITEMS.registerSimpleBlockItem(id, b, new Item.Properties());
        ALL.add(b);
        return b;
    }

    public static final Reg.Entry<Block> AMPHORA_LYING = brokenAmphora("amphora_lying", BrokenAmphoraBlock.Kind.LYING);
    public static final Reg.Entry<Block> AMPHORA_LYING_BROKEN = brokenAmphora("amphora_lying_broken", BrokenAmphoraBlock.Kind.LYING_BROKEN);
    public static final Reg.Entry<Block> AMPHORA_BROKEN_NECK = brokenAmphora("amphora_broken_neck", BrokenAmphoraBlock.Kind.BROKEN_NECK);
    public static final Reg.Entry<Block> AMPHORA_HALF = brokenAmphora("amphora_half", BrokenAmphoraBlock.Kind.HALF);
    public static final Reg.Entry<Block> AMPHORA_SHARDS = brokenAmphora("amphora_shards", BrokenAmphoraBlock.Kind.SHARDS);
    public static final Reg.Entry<Block> AMPHORA_TILTED = brokenAmphora("amphora_tilted", BrokenAmphoraBlock.Kind.TILTED);
    /** Alle Amphoren-Varianten, fuer das Wrack zum Auswuerfeln. */
    public static final List<Reg.Entry<Block>> AMPHORA_VARIANTS = List.of(AMPHORA_LYING, AMPHORA_LYING_BROKEN,
            AMPHORA_BROKEN_NECK, AMPHORA_HALF, AMPHORA_SHARDS, AMPHORA_TILTED);

    /** Normaler Asche-Block: das, was Suspicious Ashes beim Abbauen zurueckgibt. */
    public static final Reg.Entry<Block> ASHES = BLOCKS.register("ashes",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_GRAY)
                    .strength(0.25F).sound(SoundType.SAND)));
    /** Scherbenhaufen: Tonscherben, spaeter mit Ostraka und Fragmenten darin. */
    public static final Reg.Entry<Block> SHARD_PILE = BLOCKS.register("shard_pile",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_WHITE)
                    .strength(0.4F).sound(SoundType.GRAVEL)));
    /** Talgkerze: wie eine Vanilla-Kerze, qualmt aber mehr (siehe TallowCandleBlock). */
    public static final Reg.Entry<Block> TALLOW_CANDLE = BLOCKS.register("tallow_candle",
            () -> new TallowCandleBlock(BlockBehaviour.Properties.ofFullCopy(net.minecraft.world.level.block.Blocks.CANDLE)));
    static {
        BLOCK_ITEMS.registerSimpleBlockItem("tallow_candle", TALLOW_CANDLE, new Item.Properties());
        BLOCK_ITEMS.registerSimpleBlockItem("amphora", AMPHORA, new Item.Properties());
        BLOCK_ITEMS.registerSimpleBlockItem("suspicious_mud", SUSPICIOUS_MUD, new Item.Properties());
        BLOCK_ITEMS.registerSimpleBlockItem("suspicious_sand", SUSPICIOUS_SAND, new Item.Properties());
        BLOCK_ITEMS.registerSimpleBlockItem("suspicious_ashes", SUSPICIOUS_ASHES, new Item.Properties());
        BLOCK_ITEMS.registerSimpleBlockItem("ashes", ASHES, new Item.Properties());
        BLOCK_ITEMS.registerSimpleBlockItem("shard_pile", SHARD_PILE, new Item.Properties());
        ALL.add(AMPHORA);
        ALL.add(SHARD_PILE);
        ALL.add(TALLOW_CANDLE);
        ALL.add(SUSPICIOUS_SAND);
        ALL.add(SUSPICIOUS_MUD);
        ALL.add(SUSPICIOUS_ASHES);
        ALL.add(ASHES);
    }
    // ------------------------------------------------------------------ Katakomben: roemische Ziegel und Mosaikboeden
    // Texturen, Modelle und Loot: art/gen_catacomb_blocks.py

    private static Reg.Entry<Block> catacomb(String id, java.util.function.Supplier<Block> factory) {
        Reg.Entry<Block> b = BLOCKS.register(id, factory);
        BLOCK_ITEMS.registerSimpleBlockItem(id, b, new Item.Properties());
        ALL.add(b);
        return b;
    }

    private static BlockBehaviour.Properties brickProps() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_ORANGE).strength(1.6F, 6.0F)
                .sound(SoundType.STONE).requiresCorrectToolForDrops();
    }

    private static BlockBehaviour.Properties mosaicProps() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.SAND).strength(1.2F, 5.0F)
                .sound(SoundType.STONE).requiresCorrectToolForDrops();
    }

    public static final Reg.Entry<Block> ROMAN_BRICKS = catacomb("roman_bricks", () -> new Block(brickProps()));
    public static final Reg.Entry<Block> ROMAN_BRICK_STAIRS = catacomb("roman_brick_stairs",
            () -> new net.minecraft.world.level.block.StairBlock(ROMAN_BRICKS.get().defaultBlockState(), brickProps()));
    public static final Reg.Entry<Block> ROMAN_BRICK_SLAB = catacomb("roman_brick_slab",
            () -> new net.minecraft.world.level.block.SlabBlock(brickProps()));
    public static final Reg.Entry<Block> ROMAN_BRICKS_WEATHERED = catacomb("roman_bricks_weathered",
            () -> new Block(brickProps().strength(1.4F, 5.0F)));
    /** Oellampe: steht ausgeschaltet in den Katakomben, mit Feuerzeug anzuzuenden. */
    public static final Reg.Entry<Block> OIL_LAMP = catacomb("oil_lamp",
            () -> new OilLampBlock(BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_ORANGE).strength(0.4F)
                    .sound(SoundType.DECORATED_POT).noOcclusion().lightLevel(s -> s.getValue(OilLampBlock.LIT) ? 12 : 0)));
    /** Lager-Amphore mit neun Plaetzen. */
    public static final Reg.Entry<Block> AMPHORA_STORAGE = catacomb("amphora_storage",
            () -> new AmphoraStorageBlock(BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_RED).strength(0.8F)
                    .sound(SoundType.DECORATED_POT).noOcclusion()));
    /** Normaler Steinboden im Stil des Mosaiks: der Boden um die Mosaikbilder. */
    public static final Reg.Entry<Block> ROMAN_FLOOR = catacomb("roman_floor", () -> new Block(mosaicProps()));
    /** Rissige und bruechige Ziegel: zwischen die alten Ziegel gemischt. */
    public static final Reg.Entry<Block> ROMAN_BRICKS_CRACKED = catacomb("roman_bricks_cracked",
            () -> new Block(brickProps().strength(1.2F, 4.0F)));
    public static final Reg.Entry<Block> ROMAN_BRICKS_CRUMBLING = catacomb("roman_bricks_crumbling",
            () -> new Block(brickProps().strength(0.8F, 3.0F)));
    public static final Reg.Entry<Block> ROMAN_FLOOR_CRACKED = catacomb("roman_floor_cracked",
            () -> new Block(mosaicProps().strength(1.0F, 4.0F)));
    public static final Reg.Entry<Block> ROMAN_FLOOR_BROKEN = catacomb("roman_floor_broken",
            () -> new Block(mosaicProps().strength(0.8F, 3.0F)));
    public static final Reg.Entry<Block> MOSAIC_PLAIN = catacomb("mosaic_plain", () -> new Block(mosaicProps()));
    public static final Reg.Entry<Block> MOSAIC_DAMAGED = catacomb("mosaic_damaged", () -> new Block(mosaicProps().strength(0.8F, 3.0F)));
    /** Mosaikbilder aus 3 x 3 Bloecken (Eigenschaft part), siehe MosaicPictureBlock. */
    public static final Reg.Entry<Block> MOSAIC_LOAVES = catacomb("mosaic_loaves", () -> new MosaicPictureBlock(mosaicProps()));
    public static final Reg.Entry<Block> MOSAIC_CHI_RHO = catacomb("mosaic_chi_rho", () -> new MosaicPictureBlock(mosaicProps()));

    static {
        BLOCK_ITEMS.registerSimpleBlockItem("frozen_fragment_block", FROZEN_FRAGMENT_BLOCK, new Item.Properties());
        ALL.add(FROZEN_FRAGMENT_BLOCK);
    }

    /** Erzwingt das Anlegen aller Bloecke (die Registrierung geschieht beim Laden der Klasse). */
    public static void init() {}

    private ModBlocks() {}
}
