package de.scribery;

import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.mojang.serialization.JsonOps;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;

/**
 * Erkennt beim Serverstart, ob die Vanilla-Doerfer noch so erzeugt werden, dass unser Schreiberhaus darin vorkommen kann.
 * Mods, die Doerfer ueberarbeiten, ersetzen meist die Dorf-Strukturen (andere Start-Pools) oder nehmen sie aus dem
 * Struktur-Set {@code minecraft:villages}; dann haengt {@link VillageInjection} das Haus in Pools, die nie benutzt werden.
 * Ist das so, erscheint das Haus stattdessen haeufiger allein in der Wildnis ({@link WildScribeHouse}).
 */
public final class VillageCompat {
    private static final Logger LOG = LoggerFactory.getLogger("scribery-village");
    private static final String[] STYLES = { "plains", "taiga", "snowy", "savanna", "desert" };
    private static volatile boolean replaced;

    private VillageCompat() {}

    /** Ob ein anderer Mod die Doerfer ersetzt hat (beim letzten Serverstart ermittelt). */
    public static boolean villagesReplaced() {
        return replaced;
    }

    /** Vom Lader aufgerufen, kurz bevor der Server startet (vor dem Erzeugen der Welt). */
    public static void detect(MinecraftServer server) {
        var access = server.registryAccess();
        var ops = RegistryOps.create(JsonOps.INSTANCE, access);
        Registry<Structure> structures = access.registryOrThrow(Registries.STRUCTURE);
        StructureSet villages = access.registryOrThrow(Registries.STRUCTURE_SET).get(ResourceLocation.withDefaultNamespace("villages"));
        List<String> reasons = new ArrayList<>();
        if (villages == null) reasons.add("structure set minecraft:villages fehlt");
        for (String style : STYLES) {
            ResourceKey<Structure> key = ResourceKey.create(Registries.STRUCTURE, ResourceLocation.withDefaultNamespace("village_" + style));
            Structure s = structures.get(key);
            if (s == null) {
                reasons.add(key.location() + " fehlt");
                continue;
            }
            String expected = "minecraft:village/" + style + "/town_centers";
            String pool = Structure.DIRECT_CODEC.encodeStart(ops, s).result()
                    .filter(j -> j.isJsonObject() && j.getAsJsonObject().has("start_pool"))
                    .map(j -> j.getAsJsonObject().get("start_pool").toString().replace("\"", "")).orElse("?");
            if (!expected.equals(pool)) reasons.add(key.location() + " startet mit " + pool);
            if (villages != null && villages.structures().stream().noneMatch(e -> e.structure().is(key) && e.weight() > 0)) {
                reasons.add(key.location() + " nicht im Set minecraft:villages");
            }
        }
        // Zum Testen (oder wenn die Erkennung einen Dorf-Mod nicht bemerkt): -Dscribery.villagesReplaced=true
        if (Boolean.getBoolean("scribery.villagesReplaced")) reasons.add("per -Dscribery.villagesReplaced gesetzt");
        replaced = !reasons.isEmpty();
        if (replaced) {
            LOG.info("Doerfer werden von einem anderen Mod erzeugt ({}): Schreiberhaeuser erscheinen haeufiger in der Wildnis", String.join("; ", reasons));
        } else {
            LOG.info("Vanilla-Doerfer erkannt: Schreiberhaeuser in Doerfern, dazu selten in der Wildnis");
        }
    }
}
