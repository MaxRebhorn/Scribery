package de.scribery;

import de.scribery.core.WordLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.inventory.MerchantMenu;

/** Server-Teil von "Wort erfragen": das Fenster oeffnen, das Wort nachschlagen, den Smaragd nehmen. */
public final class AskService {
    /** Laengstes Wort, das nachgeschlagen wird. */
    public static final int MAX_WORD = 40;

    private static WordLookup words;

    private AskService() {}

    /** Alle Woerter der Manuskripte und Ostraka mit den Bedeutungen, die auch der Translator's Desk annimmt. */
    public static synchronized WordLookup words() {
        if (words == null) {
            WordLookup w = new WordLookup();
            for (var list : java.util.List.of(Manuscripts.loadReal(), Manuscripts.ostraka())) {
                for (var fragment : list) for (var word : fragment.tileWords()) w.addText(word.greek(), word.ok());
            }
            headwords(w);
            words = w;
        }
        return words;
    }

    /** Die Hauptbedeutungen aus dem Lexikon (tools/gen_ask_words.py), damit er dasselbe sagt wie die Buecher. */
    private static void headwords(WordLookup w) {
        var in = AskService.class.getResourceAsStream("/assets/scribery/data/ask_headwords.json");
        if (in == null) throw new IllegalStateException("ask_headwords.json fehlt im Mod");
        try (var r = new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8)) {
            for (var row : com.google.gson.JsonParser.parseReader(r).getAsJsonArray()) {
                var meanings = new java.util.ArrayList<String>();
                row.getAsJsonArray().get(1).getAsJsonArray().forEach(m -> meanings.add(m.getAsString()));
                w.addHeadword(row.getAsJsonArray().get(0).getAsString(), meanings);
            }
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Nur wer gerade mit einem Schreiber handelt, bekommt das Fragefenster. */
    static void open(ServerPlayer player) {
        if (!(player.containerMenu instanceof MerchantMenu)) return;
        Villager scribe = player.level().getEntitiesOfClass(Villager.class, player.getBoundingBox().inflate(8),
                        v -> v.getTradingPlayer() == player && v.getVillagerData().getProfession() == ModVillagers.SCRIBE.get())
                .stream().findFirst().orElse(null);
        if (scribe == null) return;
        player.openMenu(new SimpleMenuProvider((id, inv, p) -> new ScribeAskMenu(id, inv, scribe),
                Component.literal("Ask the Scribe")));
        scribe.setTradingPlayer(player);      // er bleibt stehen, solange man ihn fragt
    }

    static void ask(ModNetwork.AskWord p, ServerPlayer player) {
        if (!(player.containerMenu instanceof ScribeAskMenu menu) || menu.containerId != p.containerId()) return;
        if (p.word().isBlank() || p.word().length() > MAX_WORD || !menu.stillValid(player) || !menu.hasEmerald()) return;
        var found = words().find(p.word());
        String text;
        if (found.isEmpty()) {
            text = "Hrmm. I never heard that one. Keep your emerald.";
        } else {
            menu.pay();
            text = WordLookup.say(found);
        }
        menu.sound(player, found.isEmpty() ? SoundEvents.VILLAGER_NO : SoundEvents.VILLAGER_YES);
        Platform.get().sendToPlayer(player, new ModNetwork.AskAnswer(menu.containerId, text));
    }
}
