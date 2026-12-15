package de.scribery;

import java.util.ArrayList;
import java.util.List;

import de.scribery.core.ArchiveProgress;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Das Eintragen ins Manuscript Archive und das Senden der Sammlung zum Client. Die Sammlung gehoert dem Block
 * (ArchiveBlockEntity); der Client bekommt sie beim Oeffnen und nach jeder Aenderung (SyncArchive) und zeigt sie nur an.
 */
public final class ArchiveService {
    /** Ergebnis eines Eintragsversuchs. */
    public enum Result { ADDED, ALREADY_THERE, NOT_ACCEPTED }

    private ArchiveService() {}

    /** Das Fragment im Archiv eintragen: der griechische Urtext erscheint dann im Text. Ein Duplikat bleibt beim Spieler. */
    public static Result registerFragment(ArchiveBlockEntity archive, ItemStack stack) {
        int index = ManuscriptFragmentItem.indexOf(stack);
        if (index < 0) return Result.NOT_ACCEPTED;
        String id = Manuscripts.load().get(index).id();
        ArchiveProgress now = archive.progress().get(id);
        if (now.found()) return Result.ALREADY_THERE;
        archive.setProgress(archive.progress().with(id, now.withFound()));
        return Result.ADDED;
    }

    /**
     * Einen gedruckten oder uebersetzten Bogen eintragen und aufbewahren. Ein uebersetzter Bogen traegt auch seine
     * Umschrift und zaehlt deshalb als gedruckt.
     */
    public static Result registerSheet(ArchiveBlockEntity archive, SheetData sheet, boolean translated) {
        var all = Manuscripts.load();
        if (sheet.fragment() < 0 || sheet.fragment() >= all.size() || sheet.page() < 0
                || sheet.page() >= ArchiveProgress.MAX_PAGES || !Translation.matchesPage(sheet)) return Result.NOT_ACCEPTED;
        String id = all.get(sheet.fragment()).id();
        ArchiveProgress now = archive.progress().get(id);
        boolean already = translated ? now.isTranslated(sheet.page()) : now.isPrinted(sheet.page());
        if (already) return Result.ALREADY_THERE;
        ArchiveProgress next = now.withPrinted(sheet.page());
        if (translated) next = next.withTranslated(sheet.page());
        String key = sheetKey(id, sheet.page(), translated);
        if (!archive.isStored(key)) archive.store(key);
        archive.setProgress(archive.progress().with(id, next));
        return Result.ADDED;
    }

    /** Kennung eines Bogens im Archiv, z. B. "P7#0t" (uebersetzt) oder "P7#0p" (gedruckt). */
    public static String sheetKey(String id, int page, boolean translated) {
        return id + "#" + page + (translated ? "t" : "p");
    }

    /** Kennung eines Bogen-Items; null, wenn sein Manuskript unbekannt ist. */
    public static String sheetKey(SheetData s) {
        var all = Manuscripts.load();
        if (s.fragment() < 0 || s.fragment() >= all.size()) return null;
        return sheetKey(all.get(s.fragment()).id(), s.page(), !s.english().isEmpty());
    }

    /** Fragment ablegen: es gilt fuer den Spieler dann als gefunden (FoundLog), und das Item bleibt im Archiv. */
    public static void storeFragment(ArchiveBlockEntity archive, ServerPlayer player, String id) {
        archive.store(id);
        FoundLog.file(player, id);
    }

    /**
     * Mehrere im Archiv liegende, aufeinanderfolgende Fragmente zu einem Text zusammenstitchen. Die Teile verlassen das
     * Archiv und stecken im Ergebnis; null (und nichts geaendert), wenn die IDs keinen Stitch ergeben oder ein Teil fehlt.
     */
    public static ItemStack stitch(ArchiveBlockEntity archive, List<String> ids) {
        if (ids.size() > de.scribery.core.Stitch.MAX_PARTS || Manuscripts.stitchIndex(ids) < 0) return null;
        for (String id : ids) if (!archive.isStored(id)) return null;
        for (String id : ids) archive.take(id);
        return ManuscriptFragmentItem.of(String.join("+", ids));
    }

    /** Einen gestitchten Text zurueck ins Archiv: jeder Teil liegt danach wieder einzeln darin. Liegt ein Teil schon dort, bleibt es bei einem. */
    public static void unstitch(ArchiveBlockEntity archive, ServerPlayer player, List<String> ids) {
        for (String id : ids) {
            // Auch eintragen: Eine Zeile im Archiv-Screen ist nur anklickbar, wenn das Fragment als gefunden gilt
            archive.setProgress(archive.progress().with(id, archive.progress().get(id).withFound()));
            if (!archive.isStored(id)) storeFragment(archive, player, id);
        }
    }

    /** Fragment oder Bogen herausnehmen (Kennung mit "#" = Bogen); null, wenn nichts davon im Archiv liegt. */
    public static ItemStack takeOut(ArchiveBlockEntity archive, String key) {
        ItemStack out = key.indexOf('#') < 0 ? ManuscriptFragmentItem.of(key) : sheetItem(key);
        if (out == null || !archive.take(key)) return null;
        return out;
    }

    /**
     * Baut einen Bogen aus seiner Kennung neu: die Umschrift der Seite und, wenn uebersetzt, die erste richtige Bedeutung
     * jedes Wortes. Null, wenn Manuskript oder Seite unbekannt sind.
     */
    private static ItemStack sheetItem(String key) {
        int hash = key.indexOf('#');
        if (hash < 0 || key.length() < hash + 3) return null;
        int index = Manuscripts.indexOf(key.substring(0, hash));
        boolean translated = key.endsWith("t");
        int page;
        try {
            page = Integer.parseInt(key.substring(hash + 1, key.length() - 1));
        } catch (NumberFormatException e) {
            return null;
        }
        if (index < 0 || page < 0) return null;
        var text = Translation.pageLines(index, page);
        if (text.isEmpty()) return null;
        int first = Translation.firstWord(index, page);   // Index des ersten Wortes dieser Seite
        var english = new ArrayList<String>();
        var words = Manuscripts.load().get(index).tileWords();
        int count = de.scribery.core.PageText.words(text).size();
        for (int w = first; translated && w < first + count && w < words.size(); w++) {
            var ok = words.get(w).ok();
            english.add(ok.isEmpty() ? "?" : ok.get(0));
        }
        SheetData sheet = new SheetData(index, page, text, List.copyOf(english));
        return SheetItem.of(translated ? ModItems.TRANSLATED_SHEET.get() : ModItems.PRINTED_SHEET.get(), sheet);
    }

    /**
     * Bis beta.53 lag das Archiv beim Spieler. Beim ersten Benutzen eines Archiv-Blocks wandert es einmalig hierher: der
     * Fortschritt wird zusammengefuehrt, die eingelagerten Fragmente und Boegen kommen dazu, Gefundenes gilt im FoundLog als
     * eingetragen.
     */
    public static void migrate(ArchiveBlockEntity archive, ServerPlayer player) {
        if (ModAttachments.ARCHIVE_MIGRATED.get(player)) return;
        ArchiveData old = ModAttachments.ARCHIVE.get(player);
        archive.setProgress(archive.progress().merge(old));
        old.entries().forEach((id, p) -> {
            if (p.found()) FoundLog.file(player, id);
        });
        for (String id : ModAttachments.STORED.get(player)) archive.store(id);
        List<String> sheets = new ArrayList<>();
        if (ModAttachments.SHEETS_RESTORED.get(player)) {
            for (SheetData s : ModAttachments.STORED_SHEETS.get(player)) {
                String key = sheetKey(s);
                if (key != null) sheets.add(key);
            }
        } else {
            // Noch frueher wurden Boegen beim Ablegen verbraucht: fuer jeden eingetragenen Bogen einen zuruecklegen.
            old.entries().forEach((id, p) -> {
                for (int page = 0; page < ArchiveProgress.MAX_PAGES; page++) {
                    if (p.isTranslated(page)) sheets.add(sheetKey(id, page, true));
                    else if (p.isPrinted(page)) sheets.add(sheetKey(id, page, false));
                }
            });
        }
        for (String key : sheets) if (!archive.isStored(key)) archive.store(key);
        ModAttachments.ARCHIVE.set(player, ArchiveData.EMPTY);
        ModAttachments.STORED.set(player, List.of());
        ModAttachments.STORED_SHEETS.set(player, List.of());
        ModAttachments.ARCHIVE_MIGRATED.set(player, true);
    }

    /** Die Sammlung dieses Archivs zum Client schicken (bis zu 1.540 kurze Eintraege). */
    public static void sync(ServerPlayer player, ArchiveBlockEntity archive) {
        Platform.get().sendToPlayer(player, new ModNetwork.SyncArchive(archive.progress().toEntries(), archive.stored()));
    }

    public static void message(Player player, String text) {
        player.displayClientMessage(Component.literal(text), true);
    }
}
