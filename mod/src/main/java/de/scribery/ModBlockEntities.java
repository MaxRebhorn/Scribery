package de.scribery;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;

public final class ModBlockEntities {
    public static final Reg.Registrar<BlockEntityType<?>> TYPES = Reg.create(Registries.BLOCK_ENTITY_TYPE);

    public static final Reg.Entry<BlockEntityType<LecternBlockEntity>> LECTERN =
            TYPES.register("scribe_lectern", () -> BlockEntityType.Builder
                    .of(LecternBlockEntity::new, ModBlocks.SCRIBE_LECTERN.get()).build(null));

    public static final Reg.Entry<BlockEntityType<CabinetBlockEntity>> CABINET =
            TYPES.register("letter_cabinet", () -> BlockEntityType.Builder
                    .of(CabinetBlockEntity::new, ModBlocks.LETTER_CABINET.get()).build(null));

    public static final Reg.Entry<BlockEntityType<DeskBlockEntity>> DESK =
            TYPES.register("translator_desk", () -> BlockEntityType.Builder
                    .of(DeskBlockEntity::new, ModBlocks.TRANSLATOR_DESK.get()).build(null));

    public static final Reg.Entry<BlockEntityType<AmphoraStorageBlockEntity>> AMPHORA_STORAGE =
            TYPES.register("amphora_storage", () -> BlockEntityType.Builder
                    .of(AmphoraStorageBlockEntity::new, ModBlocks.AMPHORA_STORAGE.get()).build(null));

    public static final Reg.Entry<BlockEntityType<MintBlockEntity>> MINT =
            TYPES.register("minting_table", () -> BlockEntityType.Builder
                    .of(MintBlockEntity::new, ModBlocks.MINTING_TABLE.get()).build(null));

    public static final Reg.Entry<BlockEntityType<PressBlockEntity>> PRESS =
            TYPES.register("printing_press", () -> BlockEntityType.Builder
                    .of(PressBlockEntity::new, ModBlocks.PRINTING_PRESS.get()).build(null));

    public static final Reg.Entry<BlockEntityType<ArchiveBlockEntity>> ARCHIVE =
            TYPES.register("manuscript_archive", () -> BlockEntityType.Builder
                    .of(ArchiveBlockEntity::new, ModBlocks.MANUSCRIPT_ARCHIVE.get()).build(null));

    /** Erzwingt das Laden der Klasse (die Registrierung geschieht beim Laden). */
    public static void init() {}

    private ModBlockEntities() {}
}
