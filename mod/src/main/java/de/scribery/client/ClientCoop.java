package de.scribery.client;

import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

/** Reicht Nachrichten vom Server zum gerade offenen Tisch-Screen weiter (siehe StationScreen, CoopRooms). */
public final class ClientCoop {
    private ClientCoop() {}

    private static StationScreen screenAt(BlockPos pos) {
        if (Minecraft.getInstance().screen instanceof StationScreen s && pos.equals(s.coopPos())) return s;
        return null;
    }

    public static void onRoster(BlockPos pos, List<String> ids, List<String> names) {
        StationScreen s = screenAt(pos);
        if (s != null) s.coopRoster(ids, names);
    }

    public static void onState(BlockPos pos, String sender, int seq, String payload) {
        StationScreen s = screenAt(pos);
        if (s != null) s.coopState(sender, seq, payload);
    }

    public static void onEvent(BlockPos pos, String sender, String text) {
        StationScreen s = screenAt(pos);
        if (s != null) s.coopPlay(text);
    }

    public static void onCursor(BlockPos pos, String sender, int x, int y, String hold) {
        StationScreen s = screenAt(pos);
        if (s != null) s.coopCursor(sender, x, y, hold);
    }
}
