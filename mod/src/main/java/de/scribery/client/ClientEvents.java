package de.scribery.client;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;

import net.minecraft.client.Minecraft;

/** Client-Teil, den der Lader anmeldet: der Befehl /scribery debug und der Tick (Selbsttest, Testwelt). */
public final class ClientEvents {
    private ClientEvents() {}

    /** /scribery debug oeffnet die Presse ohne Vorbereitung in der Welt. {@code S} ist die Befehlsquelle des Laders. */
    public static <S> LiteralArgumentBuilder<S> debugCommand() {
        return LiteralArgumentBuilder.<S>literal("scribery")
                .then(LiteralArgumentBuilder.<S>literal("debug").executes(ctx -> {
                    Minecraft mc = Minecraft.getInstance();
                    // Erst nach dem Schliessen des Chats oeffnen, sonst schliesst der Chat den Screen wieder.
                    mc.tell(() -> mc.setScreen(new PressScreen()));
                    return 1;
                }));
    }

    public static void onClientTick() {
        SelfTest.tick();
        HouseWorld.tick();
        PlayTest.tick();
        CoopTest.tick();
    }
}
