package de.scribery;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/** Registrierung der Strukturen des Mods fuer die Weltgenerierung (siehe ScriberyStructure, tools/gen_worldgen.py). */
public final class ModStructures {
    public static final Reg.Registrar<StructureType<?>> TYPES = Reg.create(Registries.STRUCTURE_TYPE);
    public static final Reg.Registrar<StructurePieceType> PIECES = Reg.create(Registries.STRUCTURE_PIECE);

    public static final Reg.Entry<StructureType<ScriberyStructure>> SCRIBERY =
            TYPES.register("scribery", () -> () -> ScriberyStructure.CODEC);
    /** Ein Schreiberhaus allein in der Wildnis (siehe WildScribeHouse). */
    public static final Reg.Entry<StructureType<WildScribeHouse>> WILD_SCRIBE_HOUSE =
            TYPES.register("wild_scribe_house", () -> () -> WildScribeHouse.CODEC);
    public static final Reg.Entry<StructurePieceType> PIECE =
            PIECES.register("piece", () -> (StructurePieceType.ContextlessType) ScriberyPiece::new);

    /** Erzwingt das Laden der Klasse (die Registrierung geschieht beim Laden). */
    public static void init() {}

    private ModStructures() {}
}
