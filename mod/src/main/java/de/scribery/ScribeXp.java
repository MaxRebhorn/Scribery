package de.scribery;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import de.scribery.core.PageText;
import de.scribery.core.RewardLedger;
import de.scribery.core.Stitch;
import de.scribery.core.XpRules;
import de.scribery.core.XpRules.Stage;
import net.minecraft.server.level.ServerPlayer;

/**
 * XP fuer Uebersetzungsarbeit. Jedes Wort eines Textes bringt je Stufe nur einmal XP (ModAttachments.XP_WORDS); ein
 * gestitchter Bogen zaehlt fuer die Originaltexte, nie fuer den Stitch.
 */
public final class ScribeXp {
    private ScribeXp() {}

    /** Zahlt die XP fuer eine fertige Seite aus und gibt sie zurueck (0 bei Ostraka, unbekannten Texten oder nichts Neuem). */
    public static int award(ServerPlayer player, int fragment, int page, Stage stage, int typed) {
        if (!Manuscripts.has(fragment) || (fragment >= Manuscripts.OSTRAKA_BASE && !Stitch.isStitch(fragment))) return 0;
        int words = PageText.words(Translation.pageLines(fragment, page)).size();
        if (words == 0) return 0;

        List<String> ids = Stitch.isStitch(fragment) ? Manuscripts.stitchIds(fragment) : List.of(Manuscripts.at(fragment).id());
        int[] counts = new int[ids.size()];
        for (int i = 0; i < counts.length; i++) counts[i] = Manuscripts.at(Manuscripts.indexOf(ids.get(i))).words().size();
        var slices = Stitch.split(counts, Translation.firstWord(fragment, page), words);

        Map<String, String> ledger = new HashMap<>(ModAttachments.XP_WORDS.get(player));
        int fresh = 0;
        for (var s : slices) fresh += RewardLedger.fresh(ledger.get(key(ids.get(s.part()), stage)), s.firstWord(), s.words());
        int xp = XpRules.xp(player.getXpNeededForNextLevel(), XpRules.percent(stage, XpRules.clampTyped(typed, words)), fresh, words);

        // Direkt uebersetzte Woerter sind damit auch gedruckt und am Tisch erledigt
        List<Stage> done = stage == Stage.DIRECT ? List.of(Stage.DIRECT, Stage.PRESS, Stage.DESK) : List.of(stage);
        for (var s : slices) {
            for (Stage d : done) {
                String k = key(ids.get(s.part()), d);
                ledger.put(k, RewardLedger.mark(ledger.get(k), s.firstWord(), s.words()));
            }
        }
        ModAttachments.XP_WORDS.set(player, Map.copyOf(ledger));
        if (xp > 0) player.giveExperiencePoints(xp);
        return xp;
    }

    private static String key(String textId, Stage stage) {
        return textId + ":" + stage.name();
    }
}
