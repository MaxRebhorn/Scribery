package de.scribery.client;

import de.scribery.DeskBlockEntity;
import de.scribery.LecternBlockEntity;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;

/** Renderer und Screens des Mods; der Lader meldet sie an. */
public final class ClientModEvents {
    private ClientModEvents() {}

    public static BlockEntityRendererProvider<LecternBlockEntity> lecternRenderer() {
        return ctx -> new LecternRenderer<>(LecternBlockEntity::fragment, 13 / 16.0 + 0.01, 1 / 16.0);
    }

    public static BlockEntityRendererProvider<DeskBlockEntity> deskRenderer() {
        return ctx -> new LecternRenderer<>(be -> be.sheet().isEmpty() ? be.manuscript() : be.sheet(), 12 / 16.0 + 0.01, 1 / 16.0);
    }
}
