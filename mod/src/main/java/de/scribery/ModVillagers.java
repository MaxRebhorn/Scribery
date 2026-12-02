package de.scribery;

import com.google.common.collect.ImmutableSet;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.ai.village.poi.PoiType;

/**
 * Beruf "scribery:scribe" (Schreiber). Arbeitsblock ist das Scribe Lectern; der POI-Typ kennt alle Blockzustaende des Pults
 * (die Blickrichtung ist ein eigener Zustand). Aussehen: textures/entity/villager/profession/scribe.png, Barett in
 * client/ScribeBeretLayer. Handel: siehe docs/DESIGN-VILLAGER.md.
 */
public final class ModVillagers {
    public static final Reg.Registrar<PoiType> POI = Reg.create(Registries.POINT_OF_INTEREST_TYPE);
    public static final Reg.Registrar<VillagerProfession> PROFESSIONS = Reg.create(Registries.VILLAGER_PROFESSION);

    public static final Reg.Entry<PoiType> SCRIBE_POI = POI.register("scribe",
            () -> new PoiType(ImmutableSet.copyOf(ModBlocks.SCRIBE_LECTERN.get().getStateDefinition().getPossibleStates()), 1, 1));

    private static final ResourceKey<PoiType> SCRIBE_POI_KEY =
            ResourceKey.create(Registries.POINT_OF_INTEREST_TYPE, net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(Scribery.MODID, "scribe"));

    public static final Reg.Entry<VillagerProfession> SCRIBE = PROFESSIONS.register("scribe",
            () -> new VillagerProfession("scribe", holder -> holder.is(SCRIBE_POI_KEY), holder -> holder.is(SCRIBE_POI_KEY),
                    ImmutableSet.of(), ImmutableSet.of(), SoundEvents.VILLAGER_WORK_LIBRARIAN));

    private ModVillagers() {}

    /** Erzwingt das Laden der Klasse (die Registrierung geschieht beim Laden). */
    public static void init() {}
}
