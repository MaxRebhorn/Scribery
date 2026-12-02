package de.scribery;

import java.util.List;

import com.mojang.serialization.Codec;

import de.scribery.Platform.PlayerData;

/** Spielerdaten, die der Mod speichert. Die Speicherung selbst macht der Lader (siehe Platform.playerData). */
public final class ModAttachments {
    /** Die Sammlung im Manuscript Archive. Bleibt nach dem Tod erhalten. */
    public static final PlayerData<ArchiveData> ARCHIVE =
            Platform.get().playerData("archive", () -> ArchiveData.EMPTY, ArchiveData.CODEC);

    /** Im Archiv abgelegte Fragmente (IDs wie "P7", in der Reihenfolge des Ablegens); man kann sie wieder herausnehmen. */
    public static final PlayerData<List<String>> STORED =
            Platform.get().playerData("stored_fragments", () -> List.<String>of(), Codec.STRING.listOf());

    /** Ob der Spieler das Handbuch schon bekommen hat (einmal beim ersten Beitritt). Bleibt nach dem Tod erhalten. */
    public static final PlayerData<Boolean> GOT_HANDBOOK =
            Platform.get().playerData("got_handbook", () -> false, Codec.BOOL);

    /** Erzwingt das Laden der Klasse. */
    public static void init() {}

    private ModAttachments() {}
}
