package de.scribery;

import java.util.HashMap;

import de.scribery.core.FindMemory;
import net.minecraft.server.level.ServerPlayer;

/**
 * Welche Manuskripte ein Spieler schon hat, fuer die Fundauswahl (FindPools). Getragen zaehlt vorlaeufig, eingetragen fuer
 * immer; ein vorlaeufiger Eintrag verfaellt nach {@link ModRules#FIND_EXPIRY_DAYS} (siehe FindMemory).
 */
public final class FoundLog {
    private FoundLog() {}

    /** Der Spieler traegt das Fragment gerade bei sich. */
    public static void touch(ServerPlayer player, String id) {
        var log = ModAttachments.FOUND.get(player);
        long now = player.level().getGameTime();
        if (FindMemory.needsTouch(log.get(id), now)) put(player, id, now);
    }

    /** Das Fragment liegt jetzt in einem Archiv. */
    public static void file(ServerPlayer player, String id) {
        if (ModAttachments.FOUND.get(player).getOrDefault(id, 0L) != FindMemory.FILED) put(player, id, FindMemory.FILED);
    }

    public static boolean owns(ServerPlayer player, String id) {
        // Altes Archiv beim Spieler: gilt, bis es in einen Archiv-Block gewandert ist (danach steht es hier als FILED).
        if (ModAttachments.ARCHIVE.get(player).get(id).found()) return true;
        int days = player.level().getGameRules().getInt(ModRules.FIND_EXPIRY_DAYS);
        return FindMemory.owns(ModAttachments.FOUND.get(player).get(id), player.level().getGameTime(), days);
    }

    private static void put(ServerPlayer player, String id, long value) {
        var copy = new HashMap<>(ModAttachments.FOUND.get(player));
        copy.put(id, value);
        ModAttachments.FOUND.set(player, java.util.Map.copyOf(copy));
    }
}
