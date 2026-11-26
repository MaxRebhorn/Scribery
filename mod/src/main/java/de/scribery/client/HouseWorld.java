package de.scribery.client;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.stream.Stream;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import de.scribery.VillageHouseDesigns;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

/**
 * Entwicklungshilfe (gradlew :mod:runHouseworld): legt eine flache Welt an, setzt alle Entwuerfe fuer Schreiberhaeuser in den
 * Doerfern nebeneinander (VillageHouseDesigns), macht von jedem Haus zwei Screenshots und speichert die Welt. Aktiv nur mit
 * -Dscribery.houseworld=true. Die Welt heisst "Scribery Village Houses" und liegt unter run/saves.
 */
final class HouseWorld {
    private static final Logger LOG = LogUtils.getLogger();
    private static final boolean ENABLED = Boolean.getBoolean("scribery.houseworld");
    private static final String NAME = "Scribery Village Houses";
    private static final String[] NAMES = { "plains", "taiga", "snowy", "desert", "savanna", "stall", "scriptorium" };
    private static final int[] WIDTH = { 9, 9, 9, 9, 9, 7, 11 };
    private static final int[] DEPTH = { 11, 11, 11, 11, 11, 6, 13 };

    private static int stage, wait = 80, shot, ticks;
    private static BlockPos start;
    private static int ground;

    private HouseWorld() {}

    static void tick() {
        if (!ENABLED) return;
        Minecraft mc = Minecraft.getInstance();
        if (wait-- > 0) return;
        try {
            switch (stage) {
                case 0 -> { // Titelbildschirm erreicht: alte Testwelt loeschen und eine neue anlegen
                    if (mc.getOverlay() != null || mc.screen == null || mc.level != null) { wait = 20; return; }
                    deleteOldWorlds(mc);
                    GameRules rules = new GameRules();
                    rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
                    rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
                    rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
                    LevelSettings settings = new LevelSettings(NAME, GameType.CREATIVE, false, Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT);
                    mc.createWorldOpenFlows().createFreshLevel(NAME, settings, new WorldOptions(20261126L, false, false),
                            access -> access.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(),
                            mc.screen);
                    stage = 1;
                    wait = 200;
                }
                case 1 -> { // in der Welt: Haeuser setzen
                    var server = mc.getSingleplayerServer();
                    if (server == null || mc.level == null || mc.player == null || server.getPlayerList().getPlayers().isEmpty()) { wait = 20; return; }
                    server.execute(() -> {
                        ServerLevel level = server.overworld();
                        int x = 0, z = 0;
                        ground = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z) - 1;
                        start = new BlockPos(x, ground, z);
                        int n = VillageHouseDesigns.placeAll(level, start);
                        server.setDifficulty(Difficulty.PEACEFUL, true);
                        level.setDayTime(6000);
                        LOG.info("[houseworld] {} Entwuerfe gesetzt, Boden bei y={}", n, ground);
                    });
                    mc.options.hideGui = true;
                    stage = 2;
                    wait = 120;
                }
                case 2 -> { // Kamera vor jedes Haus (vorn) und schraeg von Nordosten, Screenshot
                    if (shot >= NAMES.length * 2) { stage = 3; wait = 20; return; }
                    int i = shot / 2;
                    boolean front = shot % 2 == 0;
                    int x0 = start.getX() + i * 18, z0 = start.getZ();
                    double cx = x0 + WIDTH[i] / 2.0 + 0.5, cz = z0 + DEPTH[i] / 2.0, ty = ground + 5;
                    double px = front ? cx : x0 + WIDTH[i] + 9, py = ground + (front ? 8 : 11), pz = front ? z0 - 17 : z0 - 11;
                    double dx = cx - px, dz = cz - pz, dy = ty - py;
                    float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
                    float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
                    var server = mc.getSingleplayerServer();
                    final int idx = i;
                    final boolean f = front;
                    server.execute(() -> {
                        ServerPlayer p = server.getPlayerList().getPlayers().get(0);
                        p.setGameMode(GameType.SPECTATOR);
                        p.teleportTo(server.overworld(), px, py, pz, yaw, pitch);
                    });
                    stage = 21;
                    wait = 140;
                    LOG.info("[houseworld] Kamera {} {}", NAMES[idx], f ? "vorn" : "schraeg");
                }
                case 21 -> {
                    int i = shot / 2;
                    String file = "houseworld-" + NAMES[i] + (shot % 2 == 0 ? "-front" : "-angle") + ".png";
                    Screenshot.grab(mc.gameDirectory, file, mc.getMainRenderTarget(), msg -> { });
                    shot++;
                    stage = 2;
                    wait = 6;
                }
                case 3 -> { // Welt speichern und beenden
                    mc.options.hideGui = false;
                    var server = mc.getSingleplayerServer();
                    if (server != null) server.execute(() -> server.saveEverything(false, false, true));
                    stage = 4;
                    wait = 60;
                }
                case 4 -> {
                    mc.disconnect();
                    stage = 5;
                    wait = 100;
                }
                case 5 -> {
                    LOG.info("[houseworld] fertig");
                    mc.stop();
                    stage = 6;
                }
                default -> { }
            }
        } catch (RuntimeException | IOException e) {
            LOG.error("[houseworld] Schritt {} fehlgeschlagen", stage, e);
            mc.stop();
            stage = 6;
        }
    }

    /** Frueheren Lauf entfernen, damit der Weltname stabil bleibt. */
    private static void deleteOldWorlds(Minecraft mc) throws IOException {
        Path saves = mc.gameDirectory.toPath().resolve("saves");
        if (!Files.isDirectory(saves)) return;
        try (Stream<Path> dirs = Files.list(saves)) {
            for (Path d : (Iterable<Path>) dirs.filter(p -> p.getFileName().toString().startsWith(NAME))::iterator) {
                try (Stream<Path> all = Files.walk(d)) {
                    all.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
                }
            }
        }
    }
}
