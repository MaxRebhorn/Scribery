package de.scribery;

import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;
import java.util.function.Predicate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import de.scribery.core.FindLuck;
import de.scribery.core.StoryOrder;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Die Fundart-Pools: Welcher Fundblock (Sand, Schlamm, Asche, Eis, Scherbenhaufen) liefert welche Manuskripte.
 * Daten aus tools/data/find-pools.json (erzeugt von tools/export_find_pools.py). Die Pools sind nicht exklusiv: Ein Fund
 * zieht meist aus dem Pool seiner Fundart, sonst aus allen Manuskripten, so kann jedes Manuskript ueberall auftauchen.
 * Der Fundblock bestimmt das Aussehen des Fragments ({@link #variantFor}), nicht das Manuskript. Siehe docs/DESIGN-FINDS.md.
 */
public final class FindPools {
    /** Die erlaubten Werte fuer das Feld "find" der Loot-Funktion. */
    public static final List<String> FINDS = List.of("sand", "mud", "ashes", "ice", "shards");

    /** Wert von custom_model_data fuer die Zustandsvarianten (siehe ModItems.VARIANT_NAMES). */
    public static final int CHARRED = 1, WATER_DAMAGED = 2, FADED = 3, FROZEN = 4;

    /** Anteil der Funde, die aus dem Pool der eigenen Fundart ziehen; der Rest zieht aus allen Manuskripten. */
    public static final double HOME_CHANCE = 0.7;

    /** Anteil der Sandfunde, die verblasst aussehen. */
    public static final double FADED_SAND_CHANCE = 0.35;

    private static Map<String, List<String>> pools;
    private static List<String> allIds;
    private static Map<String, String> findOfId;
    private static Map<String, Integer> tiers;
    private static List<List<String>> stories;

    private FindPools() {}

    private static synchronized Map<String, List<String>> pools() {
        if (pools != null) return pools;
        var in = FindPools.class.getResourceAsStream("/assets/scribery/data/find-pools.json");
        if (in == null) throw new IllegalStateException("find-pools.json fehlt im Mod");
        Map<String, List<String>> out = new LinkedHashMap<>();
        try (Reader r = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            JsonObject root = JsonParser.parseReader(r).getAsJsonObject();
            JsonObject all = root.getAsJsonObject("pools");
            Map<String, String> reverse = new java.util.HashMap<>();
            Map<String, Integer> tier = new java.util.HashMap<>();
            for (var e : root.getAsJsonObject("tiers").entrySet()) tier.put(e.getKey(), e.getValue().getAsInt());
            tiers = Map.copyOf(tier);
            for (String find : FINDS) {
                List<String> ids = new ArrayList<>();
                for (JsonElement e : all.getAsJsonArray(find)) {
                    ids.add(e.getAsString());
                    reverse.put(e.getAsString(), find);
                }
                out.put(find, List.copyOf(ids));
            }
            findOfId = Map.copyOf(reverse);
            List<String> every = new ArrayList<>();
            for (List<String> ids : out.values()) every.addAll(ids);
            allIds = List.copyOf(every);
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
        return pools = out;
    }

    /** Die Manuskript-IDs einer Fundart, oder eine leere Liste bei unbekanntem Namen. */
    public static List<String> pool(String find) {
        return pools().getOrDefault(find, List.of());
    }

    /** Alle Manuskript-IDs aus allen Pools. */
    public static List<String> all() {
        pools();
        return allIds;
    }

    /**
     * Der Pool, aus dem ein Fund dieser Fundart zieht: mit {@link #HOME_CHANCE} der eigene, sonst alle Manuskripte.
     * Ist der eigene Pool leer (unbekannte Fundart), immer alle.
     */
    public static List<String> drawPool(String find, RandomSource random) {
        List<String> home = pool(find);
        return !home.isEmpty() && random.nextDouble() < HOME_CHANCE ? home : all();
    }

    /** Ein zufaelliges Manuskript fuer einen Fund dieser Fundart (meist aus dem eigenen Pool), oder null ohne Manuskripte. */
    public static String pick(String find, RandomSource random) {
        List<String> ids = drawPool(find, random);
        return ids.isEmpty() ? null : ids.get(random.nextInt(ids.size()));
    }

    /**
     * Das Manuskript fuer den Fund eines Spielers. Mit der Regel scriberyStoryOrder meist das naechste Stueck der laufenden
     * Geschichte; sonst aus dem Pool der Fundart, bevorzugt eines, das noch fehlt (FindLuck). {@code player} darf null sein.
     */
    public static String pickFor(ServerPlayer player, Level level, String find, RandomSource random) {
        if (player == null) return pick(find, random);
        ArchiveData archive = ArchiveService.data(player);
        // Was der Spieler schon im Inventar traegt, zaehlt wie eingetragen: sonst kaeme dasselbe Stueck gleich wieder.
        Set<String> carried = new HashSet<>();
        for (ItemStack s : player.getInventory().items) {
            if (s.getItem() instanceof ManuscriptFragmentItem) carried.add(s.get(ModComponents.MANUSCRIPT.get()));
        }
        Predicate<String> owned = id -> archive.get(id).found() || carried.contains(id);
        Random pick = new Random(random.nextLong());
        if (level.getGameRules().getBoolean(ModRules.STORY_ORDER) && pick.nextDouble() < StoryOrder.STORY_CHANCE) {
            String next = StoryOrder.pick(stories(), owned, pick);
            if (next != null) return next;
        }
        return FindLuck.pick(drawPool(find, random), owned, FindLuck.MISSING_CHANCE, pick);
    }

    private static synchronized List<List<String>> stories() {
        if (stories == null) {
            var fragments = Manuscripts.load();
            stories = StoryOrder.group(fragments.stream().map(Manuscripts.Fragment::id).toList(),
                    fragments.stream().map(Manuscripts.Fragment::ref).toList());
        }
        return stories;
    }

    /** Fundart, in der dieses Manuskript liegt ("sand", "mud", ...), oder null bei unbekannter ID. */
    public static String findOf(String id) {
        pools();
        return findOfId.get(id);
    }

    /** Schwierigkeit: 1 leicht, 2 mittel, 3 schwer; 0, wenn das Manuskript nicht bekannt ist. */
    public static int tier(String id) {
        pools();
        return tiers.getOrDefault(id, 0);
    }

    /**
     * Aussehen eines Fragments aus diesem Fundort: 0 = normal, sonst eine der Zustandsvarianten. Haengt am Fundort, nicht am
     * Manuskript: Schlamm wassergeschaedigt, Asche verkohlt, Eis gefroren, Sand zu {@link #FADED_SAND_CHANCE} verblasst,
     * Scherben und Amphoren normal.
     */
    public static int variantFor(String find, RandomSource random) {
        if (find == null) return 0;
        return switch (find) {
            case "mud" -> WATER_DAMAGED;
            case "ashes" -> CHARRED;
            case "ice" -> FROZEN;
            case "sand" -> random.nextDouble() < FADED_SAND_CHANCE ? FADED : 0;
            default -> 0;
        };
    }
}
