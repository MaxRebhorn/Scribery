package de.scribery;

import java.util.ArrayList;
import java.util.List;

import com.mojang.datafixers.util.Pair;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.server.MinecraftServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Haengt das Schreiberhaus (Pult, Presse, Buecherregale) an die Haeuser der Dorftypen Ebene, Taiga, Schnee, Savanne und Wueste an.
 * Ebene, Taiga und Savanne nutzen dasselbe zweistoeckige Haus in der Holzart des Bioms (tools/house_tool.py), die Wueste ein eigenes. Die Vorlagen liegen unter data/scribery/structure/village_scribe_house_*.nbt
 * (gebaut von DebugVillageHouse); eingehaengt wird beim Serverstart in den bestehenden Pool, damit andere Mods ihre Eintraege behalten.
 */
public final class VillageInjection {
    private static final Logger LOG = LoggerFactory.getLogger("scribery-village");
    /** Gewicht im Haeuser-Pool (die Vanilla-Haeuser wiegen zusammen etwa 40 bis 60): so steht in etwa zwei von drei Doerfern ein Haus (Test mit Gewicht 10: 3 von 4 Doerfern, teils 2 bis 4 Haeuser). */
    static final int WEIGHT = 12;

    private VillageInjection() {}

    /** Vom Lader aufgerufen, kurz bevor der Server startet. */
    public static void onServerAboutToStart(MinecraftServer server) {
        VillageCompat.detect(server);
        Registry<StructureTemplatePool> pools = server.registryAccess().registryOrThrow(Registries.TEMPLATE_POOL);
        inject(pools, "minecraft:village/plains/houses", "scribery:village_scribe_house_plains");
        inject(pools, "minecraft:village/taiga/houses", "scribery:village_scribe_house_taiga");
        inject(pools, "minecraft:village/snowy/houses", "scribery:village_scribe_house_snowy");
        inject(pools, "minecraft:village/savanna/houses", "scribery:village_scribe_house_savanna");
        inject(pools, "minecraft:village/desert/houses", "scribery:village_scribe_house_desert");
    }

    private static void inject(Registry<StructureTemplatePool> pools, String pool, String template) {
        StructureTemplatePool target = pools.get(ResourceLocation.parse(pool));
        if (target == null) {
            LOG.warn("Dorf-Pool {} nicht gefunden, {} wird nicht eingehaengt", pool, template);
            return;
        }
        try {
            StructurePoolElement element = StructurePoolElement.legacy(template).apply(StructureTemplatePool.Projection.RIGID);
            Platform.PoolAccess access = Platform.get().poolAccess(target);
            List<Pair<StructurePoolElement, Integer>> raw = new ArrayList<>(access.rawTemplates());
            raw.add(Pair.of(element, WEIGHT));
            access.setRawTemplates(raw);
            var templates = access.templates();
            for (int i = 0; i < WEIGHT; i++) templates.add(element);
            LOG.info("{} in {} eingehaengt (Gewicht {})", template, pool, WEIGHT);
        } catch (RuntimeException e) {
            LOG.error("Konnte {} nicht in {} einhaengen", template, pool, e);
        }
    }
}
