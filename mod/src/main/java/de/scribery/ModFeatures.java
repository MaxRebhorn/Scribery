package de.scribery;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.feature.Feature;

/** Eigene Features der Weltgenerierung (siehe tools/gen_worldgen.py). */
public final class ModFeatures {
    public static final Reg.Registrar<Feature<?>> FEATURES = Reg.create(Registries.FEATURE);

    public static final Reg.Entry<CaveWreckFeature> CAVE_WRECK = FEATURES.register("cave_wreck", CaveWreckFeature::new);

    public static final Reg.Entry<FindSpotFeature> FIND_SPOT = FEATURES.register("find_spot", FindSpotFeature::new);

    /** Erzwingt das Laden der Klasse (die Registrierung geschieht beim Laden). */
    public static void init() {}

    private ModFeatures() {}
}
