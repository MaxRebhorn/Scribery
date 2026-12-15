package de.scribery;

import java.util.List;

import com.mojang.serialization.Codec;

import de.scribery.Platform.PlayerData;

/** Spielerdaten, die der Mod speichert. Die Speicherung selbst macht der Lader (siehe Platform.playerData). */
public final class ModAttachments {
    /** Je Manuskript-ID, wann der Spieler das Fragment zuletzt trug, oder FindMemory.FILED (siehe FoundLog). */
    public static final PlayerData<java.util.Map<String, Long>> FOUND =
            Platform.get().playerData("found", () -> java.util.Map.<String, Long>of(),
                    Codec.unboundedMap(Codec.STRING, Codec.LONG));

    /** Wofuer der Spieler schon XP bekam: je "Text-ID:Stufe" ein Ledger der Woerter (siehe RewardLedger und ScribeXp). */
    public static final PlayerData<java.util.Map<String, String>> XP_WORDS =
            Platform.get().playerData("xp_words", () -> java.util.Map.<String, String>of(),
                    Codec.unboundedMap(Codec.STRING, Codec.STRING));

    /** Ob das alte Archiv dieses Spielers schon in einen Archiv-Block gewandert ist (siehe ArchiveService.migrate). */
    public static final PlayerData<Boolean> ARCHIVE_MIGRATED =
            Platform.get().playerData("archive_migrated", () -> false, Codec.BOOL);

    // Bis beta.53 lag das Archiv beim Spieler. Nur noch fuer die einmalige Uebernahme in einen Archiv-Block gelesen.

    /** Die Sammlung im Manuscript Archive. Bleibt nach dem Tod erhalten. */
    public static final PlayerData<ArchiveData> ARCHIVE =
            Platform.get().playerData("archive", () -> ArchiveData.EMPTY, ArchiveData.CODEC);

    /** Im Archiv abgelegte Fragmente (IDs wie "P7", in der Reihenfolge des Ablegens); man kann sie wieder herausnehmen. */
    public static final PlayerData<List<String>> STORED =
            Platform.get().playerData("stored_fragments", () -> List.<String>of(), Codec.STRING.listOf());

    /** Im Archiv abgelegte Boegen, je Manuskript, Bogen und Art hoechstens einer; man kann sie wieder herausnehmen. */
    public static final PlayerData<List<SheetData>> STORED_SHEETS =
            Platform.get().playerData("stored_sheets", () -> List.<SheetData>of(), SheetData.CODEC.listOf());

    /** Ob die vor beta.46 eingetragenen (damals verbrauchten) Boegen schon zurueckgelegt wurden. */
    public static final PlayerData<Boolean> SHEETS_RESTORED =
            Platform.get().playerData("sheets_restored", () -> false, Codec.BOOL);

    /** Ob der Spieler das Handbuch schon bekommen hat (einmal beim ersten Beitritt). Bleibt nach dem Tod erhalten. */
    public static final PlayerData<Boolean> GOT_HANDBOOK =
            Platform.get().playerData("got_handbook", () -> false, Codec.BOOL);

    /** Erzwingt das Laden der Klasse. */
    public static void init() {}

    private ModAttachments() {}
}
