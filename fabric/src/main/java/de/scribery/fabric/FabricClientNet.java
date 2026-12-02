package de.scribery.fabric;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Eigene Klasse fuer alles, was nur auf dem Client existiert; auf einem Server wird sie nie geladen. */
final class FabricClientNet {
    private FabricClientNet() {}

    static void send(CustomPacketPayload payload) {
        ClientPlayNetworking.send(payload);
    }

    static <T extends CustomPacketPayload> void receive(CustomPacketPayload.Type<T> type, java.util.function.Consumer<T> handler) {
        ClientPlayNetworking.registerGlobalReceiver(type, (payload, ctx) -> handler.accept(payload));
    }
}
