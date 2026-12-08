package de.scribery;

import java.util.List;

import de.scribery.core.ArchiveProgress;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Das Eintragen ins Manuscript Archive und das Senden der Sammlung zum Client. Laeuft nur auf dem Server; der Client
 * bekommt die Sammlung beim Anmelden und nach jeder Aenderung (SyncArchive) und zeigt sie nur an.
 */
public final class ArchiveService {
    /** Ergebnis eines Eintragsversuchs. */
    public enum Result { ADDED, ALREADY_THERE, NOT_ACCEPTED }

    private ArchiveService() {}

    public static ArchiveData data(Player player) {
        return ModAttachments.ARCHIVE.get(player);
    }

    /** Das Fragment im Archiv eintragen: der griechische Urtext erscheint dann im Text. Ein Duplikat bleibt beim Spieler. */
    public static Result registerFragment(ServerPlayer player, ItemStack stack) {
        int index = ManuscriptFragmentItem.indexOf(stack);
        if (index < 0) return Result.NOT_ACCEPTED;
        String id = Manuscripts.load().get(index).id();
        ArchiveProgress now = data(player).get(id);
        if (now.found()) return Result.ALREADY_THERE;
        store(player, id, now.withFound());
        return Result.ADDED;
    }

    /**
     * Einen gedruckten oder uebersetzten Bogen eintragen. Ein uebersetzter Bogen traegt auch seine Umschrift und
     * zaehlt deshalb als gedruckt.
     */
    public static Result registerSheet(ServerPlayer player, SheetData sheet, boolean translated) {
        var all = Manuscripts.load();
        if (sheet.fragment() < 0 || sheet.fragment() >= all.size() || sheet.page() < 0
                || sheet.page() >= ArchiveProgress.MAX_PAGES) return Result.NOT_ACCEPTED;
        String id = all.get(sheet.fragment()).id();
        ArchiveProgress now = data(player).get(id);
        boolean already = translated ? now.isTranslated(sheet.page()) : now.isPrinted(sheet.page());
        if (already) return Result.ALREADY_THERE;
        ArchiveProgress next = now.withPrinted(sheet.page());
        if (translated) next = next.withTranslated(sheet.page());
        store(player, id, next);
        return Result.ADDED;
    }

    /** Ein Fragment ablegen: das Item wird im Archiv aufbewahrt (bleibt herausnehmbar). */
    public static void storeFragment(ServerPlayer player, String id) {
        var list = new java.util.ArrayList<>(ModAttachments.STORED.get(player));
        list.add(id);
        ModAttachments.STORED.set(player, java.util.List.copyOf(list));
        sync(player);
    }

    /** Liegt dieses Manuskript gerade als Item im Archiv? */
    public static boolean isStored(ServerPlayer player, String id) {
        return ModAttachments.STORED.get(player).contains(id);
    }

    /**
     * Genau dieses Fragment herausnehmen (Klick im Archiv-Screen); null, wenn es nicht eingelagert ist. Der Fortschritt im
     * Archiv bleibt.
     */
    public static ItemStack takeOutFragment(ServerPlayer player, String id) {
        var list = new java.util.ArrayList<>(ModAttachments.STORED.get(player));
        if (!list.remove(id)) return null;
        ModAttachments.STORED.set(player, java.util.List.copyOf(list));
        sync(player);
        return ManuscriptFragmentItem.of(id);
    }

    public static int storedCount(ServerPlayer player) {
        return ModAttachments.STORED.get(player).size();
    }

    private static void store(ServerPlayer player, String id, ArchiveProgress progress) {
        ModAttachments.ARCHIVE.set(player, data(player).with(id, progress));
        sync(player);
    }

    /** Die ganze Sammlung zum Client schicken (bis zu 1.540 kurze Eintraege). */
    public static void sync(ServerPlayer player) {
        Platform.get().sendToPlayer(player, new ModNetwork.SyncArchive(data(player).toEntries(), ModAttachments.STORED.get(player)));
    }

    public static void message(Player player, String text) {
        player.displayClientMessage(Component.literal(text), true);
    }

    /** Vom Lader aufgerufen, wenn ein Spieler beitritt. */
    public static void onLogin(ServerPlayer player) {
        sync(player);
    }

    /** Vom Lader aufgerufen, wenn ein Spieler wiederbelebt wird. */
    public static void onRespawn(ServerPlayer player) {
        sync(player);
    }

    /** Nur fuer Tests und Debug: die Eintraege als Liste. */
    static List<ArchiveData.Entry> entries(Player player) {
        return data(player).toEntries();
    }
}
