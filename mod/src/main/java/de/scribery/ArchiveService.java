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
                || sheet.lastPage() >= ArchiveProgress.MAX_PAGES || !Translation.matchesPage(sheet)) return Result.NOT_ACCEPTED;
        String id = all.get(sheet.fragment()).id();
        restoreOldSheets(player);   // vor der Aenderung, sonst gaebe es diesen Bogen doppelt
        ArchiveProgress now = data(player).get(id);
        // Ein zusammengefuegter Bogen traegt alle seine Seiten ein; schon vorhanden ist er erst, wenn alle da sind.
        boolean already = true;
        ArchiveProgress next = now;
        for (int page = sheet.page(); page <= sheet.lastPage(); page++) {
            if (!(translated ? now.isTranslated(page) : now.isPrinted(page))) already = false;
            next = next.withPrinted(page);
            if (translated) next = next.withTranslated(page);
        }
        if (already) return Result.ALREADY_THERE;
        storeSheet(player, sheet);
        store(player, id, next);
        return Result.ADDED;
    }

    /** Kennung eines Bogens im Archiv, z. B. "P7#0t" (uebersetzt) oder "P7#0p" (gedruckt). */
    public static String sheetKey(String id, int page, boolean translated) {
        return id + "#" + page + (translated ? "t" : "p");
    }

    private static String sheetKey(SheetData s) {
        return sheetKey(Manuscripts.load().get(s.fragment()).id(), s.page(), !s.english().isEmpty());
    }

    /** Liegen alle Seiten des Bogens schon im Archiv? */
    public static boolean isSheetStored(ServerPlayer player, SheetData sheet) {
        var stored = ModAttachments.STORED_SHEETS.get(player);
        return Translation.split(sheet).stream()
                .allMatch(page -> stored.stream().anyMatch(s -> sheetKey(s).equals(sheetKey(page))));
    }

    /**
     * Den Bogen aufbewahren, Seite fuer Seite (das Archiv zeigt jede Seite fuer sich), soweit von dieser Art noch keine
     * da liegt.
     */
    public static void storeSheet(ServerPlayer player, SheetData sheet) {
        var list = new java.util.ArrayList<>(ModAttachments.STORED_SHEETS.get(player));
        boolean changed = false;
        for (SheetData page : Translation.split(sheet)) {
            if (list.stream().anyMatch(s -> sheetKey(s).equals(sheetKey(page)))) continue;
            list.add(page);
            changed = true;
        }
        if (!changed) return;
        ModAttachments.STORED_SHEETS.set(player, List.copyOf(list));
        sync(player);
    }

    /**
     * Frueher wurden Boegen beim Ablegen verbraucht. Einmal je Spieler wird fuer jeden eingetragenen Bogen wieder einer
     * ins Archiv gelegt (ein uebersetzter, wenn die Seite uebersetzt ist, sonst ein gedruckter).
     */
    private static void restoreOldSheets(ServerPlayer player) {
        if (ModAttachments.SHEETS_RESTORED.get(player)) return;
        var list = new java.util.ArrayList<>(ModAttachments.STORED_SHEETS.get(player));
        var all = Manuscripts.load();
        for (int i = 0; i < all.size(); i++) {
            var f = all.get(i);
            ArchiveProgress p = data(player).get(f.id());
            if (p.printed() == 0L && p.translated() == 0L) continue;
            int first = 0;   // Index des ersten Wortes dieser Seite
            for (int page = 0; ; page++) {
                var text = Translation.pageLines(i, page);
                if (text.isEmpty()) break;
                int words = de.scribery.core.PageText.words(text).size();
                int from = first;
                first += words;
                boolean translated = p.isTranslated(page);
                if (!translated && !p.isPrinted(page)) continue;
                var english = new java.util.ArrayList<String>();
                for (int w = from; translated && w < from + words; w++) {
                    var ok = f.tileWords().get(w).ok();
                    english.add(ok.isEmpty() ? "?" : ok.get(0));
                }
                list.add(new SheetData(i, page, text, List.copyOf(english)));
            }
        }
        ModAttachments.STORED_SHEETS.set(player, List.copyOf(list));
        ModAttachments.SHEETS_RESTORED.set(player, true);
    }

    /** Fragment oder Bogen herausnehmen (Kennung mit "#" = Bogen); null, wenn nichts davon im Archiv liegt. */
    public static ItemStack takeOut(ServerPlayer player, String key) {
        if (key.indexOf('#') < 0) return takeOutFragment(player, key);
        var list = new java.util.ArrayList<>(ModAttachments.STORED_SHEETS.get(player));
        for (int i = 0; i < list.size(); i++) {
            SheetData s = list.get(i);
            if (!sheetKey(s).equals(key)) continue;
            list.remove(i);
            ModAttachments.STORED_SHEETS.set(player, List.copyOf(list));
            sync(player);
            return SheetItem.of(s.english().isEmpty() ? ModItems.PRINTED_SHEET.get() : ModItems.TRANSLATED_SHEET.get(), s);
        }
        return null;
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
        restoreOldSheets(player);
        var stored = new java.util.ArrayList<>(ModAttachments.STORED.get(player));
        for (SheetData s : ModAttachments.STORED_SHEETS.get(player)) stored.add(sheetKey(s));
        Platform.get().sendToPlayer(player, new ModNetwork.SyncArchive(data(player).toEntries(), stored));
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
