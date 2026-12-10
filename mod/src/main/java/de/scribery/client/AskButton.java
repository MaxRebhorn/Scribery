package de.scribery.client;

import de.scribery.ModNetwork;
import de.scribery.ModVillagers;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.entity.npc.Villager;

/** Der Knopf "Ask" ueber der Angebotsliste, nur beim Schreiber. Der Lader haengt ihn an das Handelsfenster. */
public final class AskButton {
    private AskButton() {}

    /** Der Knopf fuer dieses Fenster, oder null. */
    public static Button forScreen(Screen screen) {
        if (!(screen instanceof MerchantScreen)) return null;
        MouseKeeper.restore();                       // zurueck aus dem Fragefenster
        if (!isScribe(screen)) return null;
        int left = (screen.width - 276) / 2, top = (screen.height - 166) / 2;
        return Button.builder(Component.literal("Ask"), b -> {
                    MouseKeeper.remember();
                    ModNetwork.sendToServer(new ModNetwork.OpenAsk());
                })
                .bounds(left + 73, top + 3, 26, 13)
                .tooltip(Tooltip.create(Component.literal("Ask the Scribe what a word means")))
                .build();
    }

    private static boolean isScribe(Screen screen) {
        if (Minecraft.getInstance().crosshairPickEntity instanceof Villager v) {
            return v.getVillagerData().getProfession() == ModVillagers.SCRIBE.get();
        }
        return screen.getTitle().getContents() instanceof TranslatableContents t && t.getKey().endsWith(".scribe");
    }
}
