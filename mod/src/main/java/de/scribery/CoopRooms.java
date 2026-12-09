package de.scribery;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;

/**
 * Gemeinsames Arbeiten an Presse und Uebersetzungstisch: Wer denselben Tisch offen hat, sitzt im selben Raum.
 * Der Server haelt keinen Arbeitsstand, er ordnet und verteilt nur: Positionen der Mauszeiger und den jeweils
 * letzten Stand, den ein Spieler gemeldet hat. Jede Nachricht geht an alle im Raum.
 */
final class CoopRooms {
    private static final double REACH_SQR = 16.0 * 16.0;
    /** Hoechstens so viele Spieler an einem Tisch. */
    static final int MAX_MEMBERS = 4;

    private static final Map<String, LinkedHashMap<UUID, ServerPlayer>> ROOMS = new HashMap<>();

    private CoopRooms() {}

    private static String key(ServerPlayer p, BlockPos pos) {
        return p.level().dimension().location() + "@" + pos.asLong();
    }

    private static boolean gone(ServerPlayer p, ServerPlayer from, BlockPos pos) {
        return p.isRemoved() || p.hasDisconnected() || p.level() != from.level() || p.distanceToSqr(pos.getCenter()) > REACH_SQR;
    }

    /** Wirft Spieler raus, die gegangen oder zu weit weg sind. */
    private static void prune(Map<UUID, ServerPlayer> room, ServerPlayer ref, BlockPos pos) {
        for (Iterator<ServerPlayer> it = room.values().iterator(); it.hasNext();) {
            if (gone(it.next(), ref, pos)) it.remove();
        }
    }

    static void join(ServerPlayer player, BlockPos pos, boolean join) {
        if (player.distanceToSqr(pos.getCenter()) > REACH_SQR) return;
        String k = key(player, pos);
        var room = ROOMS.computeIfAbsent(k, x -> new LinkedHashMap<>());
        prune(room, player, pos);
        if (join) {
            if (room.size() >= MAX_MEMBERS && !room.containsKey(player.getUUID())) return;
            room.put(player.getUUID(), player);
        } else {
            room.remove(player.getUUID());
        }
        broadcastRoster(room, pos);
        if (room.isEmpty()) ROOMS.remove(k);
    }

    private static void broadcastRoster(Map<UUID, ServerPlayer> room, BlockPos pos) {
        List<String> ids = new ArrayList<>(), names = new ArrayList<>();
        for (ServerPlayer m : room.values()) {
            ids.add(m.getUUID().toString());
            names.add(m.getGameProfile().getName());
        }
        var msg = new ModNetwork.CoopRoster(pos, ids, names);
        for (ServerPlayer m : room.values()) Platform.get().sendToPlayer(m, msg);
    }

    /** Der letzte Stand eines Spielers geht an alle im Raum, ihn selbst eingeschlossen (so ist die Reihenfolge fuer alle gleich). */
    static void state(ServerPlayer player, BlockPos pos, int seq, String payload) {
        var room = ROOMS.get(key(player, pos));
        if (room == null || !room.containsKey(player.getUUID())) return;
        prune(room, player, pos);
        var msg = new ModNetwork.CoopState(pos, player.getUUID().toString(), seq, payload);
        for (ServerPlayer m : room.values()) Platform.get().sendToPlayer(m, msg);
    }

    /** Ein Ereignis (Animation) geht an alle anderen im Raum. */
    static void event(ServerPlayer player, BlockPos pos, String text) {
        var room = ROOMS.get(key(player, pos));
        if (room == null || !room.containsKey(player.getUUID())) return;
        var msg = new ModNetwork.CoopEvent(pos, player.getUUID().toString(), text);
        for (ServerPlayer m : room.values()) if (m != player) Platform.get().sendToPlayer(m, msg);
    }

    /** Position und Hand eines Spielers gehen an alle anderen im Raum. */
    static void cursor(ServerPlayer player, BlockPos pos, int x, int y, String hold) {
        var room = ROOMS.get(key(player, pos));
        if (room == null || !room.containsKey(player.getUUID())) return;
        var msg = new ModNetwork.CoopCursor(pos, player.getUUID().toString(), x, y, hold);
        for (ServerPlayer m : room.values()) if (m != player) Platform.get().sendToPlayer(m, msg);
    }
}
