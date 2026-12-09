package de.scribery.client;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.Deque;
import java.util.stream.Stream;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import de.scribery.ArchiveService;
import de.scribery.CabinetBlockEntity;
import de.scribery.DeskBlockEntity;
import de.scribery.ManuscriptFragmentItem;
import de.scribery.Manuscripts;
import de.scribery.ModBlocks;
import de.scribery.ModItems;
import de.scribery.ModVillagers;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Der ganze Ablauf an den Stationen in einer echten Welt (gradlew :mod:runPlaytest): Tisch bestuecken, aus dem Manuskript
 * uebersetzen, den Bogen im Archiv ablegen, an der Presse setzen und drucken, schliessen und wieder oeffnen. Alles laeuft
 * ueber die echten Bildschirme und Pakete mit dem eingebauten Server; jedes Ergebnis steht als [playtest] OK/FEHLER im Log.
 * Aktiv nur mit -Dscribery.playtest=true.
 */
final class PlayTest {
    private static final Logger LOG = LogUtils.getLogger();
    private static final boolean ENABLED = Boolean.getBoolean("scribery.playtest");
    private static final String NAME = "Scribery Playtest";

    private record Step(int waitTicks, Runnable action) {}

    private static final Deque<Step> steps = new ArrayDeque<>();
    private static int stage, wait = 80;
    private static boolean built, ready;
    private static int failures, checks;
    private static BlockPos desk, archive, cabinet, press;
    private static int ground;
    private static String fragmentId;

    private PlayTest() {}

    static void tick() {
        if (!ENABLED) return;
        Minecraft mc = Minecraft.getInstance();
        if (wait-- > 0) return;
        try {
            switch (stage) {
                case 0 -> {
                    if (mc.getOverlay() != null || mc.screen == null || mc.level != null) { wait = 20; return; }
                    deleteOldWorlds(mc);
                    GameRules rules = new GameRules();
                    rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
                    LevelSettings settings = new LevelSettings(NAME, GameType.CREATIVE, false, Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT);
                    mc.createWorldOpenFlows().createFreshLevel(NAME, settings, new WorldOptions(20261127L, false, false),
                            access -> access.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(),
                            mc.screen);
                    stage = 1;
                    wait = 200;
                }
                case 1 -> {
                    var server = mc.getSingleplayerServer();
                    if (server == null || mc.level == null || mc.player == null || server.getPlayerList().getPlayers().isEmpty()) { wait = 20; return; }
                    mc.options.pauseOnLostFocus = false;
                    if (!ready) {   // die Chunks um den Spieler muessen fertig sein, sonst fehlt die Oberflaeche
                        ready = true;
                        wait = 300;
                        return;
                    }
                    server.execute(PlayTest::build);
                    stage = 2;
                    wait = 100;
                }
                case 2 -> {
                    if (!built) { wait = 20; return; }
                    script(mc);
                    stage = 3;
                    wait = steps.peek().waitTicks();
                }
                case 3 -> {
                    Step step = steps.poll();
                    if (step == null) {
                        LOG.info("[playtest] fertig: {} Pruefungen, {} Fehler", checks, failures);
                        mc.setScreen(null);
                        stage = 4;
                        wait = 40;
                        return;
                    }
                    step.action().run();
                    wait = steps.isEmpty() ? 0 : steps.peek().waitTicks();
                }
                case 4 -> {
                    var server = mc.getSingleplayerServer();
                    if (server != null) server.execute(() -> server.saveEverything(false, false, true));
                    stage = 5;
                    wait = 60;
                }
                case 5 -> {
                    stage = 6;
                    wait = 0;
                }
                case 6 -> {
                    mc.stop();
                    stage = 7;
                }
                default -> { }
            }
        } catch (RuntimeException | IOException e) {
            LOG.error("[playtest] Schritt {} fehlgeschlagen", stage, e);
            failures++;
            mc.stop();
            stage = 7;
        }
    }

    // ------------------------------------------------------------------ Aufbau

    private static void build() {
        var mc = Minecraft.getInstance();
        var server = mc.getSingleplayerServer();
        ServerLevel level = server.overworld();
        level.getChunk(0, 0);
        ground = level.getHeight(Heightmap.Types.WORLD_SURFACE, 0, 0);
        desk = new BlockPos(2, ground, 0);
        archive = new BlockPos(5, ground, 0);
        cabinet = new BlockPos(8, ground, 0);
        press = new BlockPos(9, ground, 0);
        var south = ModBlocks.TRANSLATOR_DESK.get().defaultBlockState();
        level.setBlockAndUpdate(desk, south);
        level.setBlockAndUpdate(archive, ModBlocks.MANUSCRIPT_ARCHIVE.get().defaultBlockState());
        level.setBlockAndUpdate(cabinet, ModBlocks.LETTER_CABINET.get().defaultBlockState());
        level.setBlockAndUpdate(press, ModBlocks.PRINTING_PRESS.get().defaultBlockState());
        fragmentId = Manuscripts.load().get(0).id();
        var d = (DeskBlockEntity) level.getBlockEntity(desk);
        d.addInk(500);
        d.addPaper(20);
        d.addTablets(60);
        d.setManuscript(ManuscriptFragmentItem.of(fragmentId));
        var c = (CabinetBlockEntity) level.getBlockEntity(cabinet);
        for (int i = 0; i < CabinetBlockEntity.LETTERS; i++) c.addLetters(i, 20);
        c.addInk(200);
        c.addPaper(30);
        ServerPlayer p = server.getPlayerList().getPlayers().get(0);
        p.setGameMode(GameType.SURVIVAL);
        p.teleportTo(level, 5.5, ground, 3.5, 0f, 0f);
        built = true;
        LOG.info("[playtest] Aufbau fertig, Boden bei y={}", ground);
    }

    // ------------------------------------------------------------------ Hilfen

    private static void then(int waitTicks, Runnable action) {
        steps.add(new Step(waitTicks, action));
    }

    /** Wartet (bis zu 30 Sekunden), bis die Bedingung gilt. */
    private static void waitFor(java.util.function.BooleanSupplier cond) {
        int[] left = { 60 };
        Runnable[] self = new Runnable[1];
        self[0] = () -> {
            if (!cond.getAsBoolean() && left[0]-- > 0) steps.addFirst(new Step(10, self[0]));
        };
        then(10, self[0]);
    }

    /** Screenshot nach run/screenshots/playtest-NAME.png, nach ein paar Ticks, damit der Bildschirm fertig gezeichnet ist. */
    private static void shot(Minecraft mc, String name) {
        then(8, () -> {
            net.minecraft.client.Screenshot.grab(mc.gameDirectory, "playtest-" + name + ".png", mc.getMainRenderTarget(), msg -> { });
            LOG.info("[playtest] Screenshot {}", name);
        });
    }

    private static void check(String what, boolean ok) {
        checks++;
        if (!ok) failures++;
        LOG.info("[playtest] {} {}", ok ? "OK    " : "FEHLER", what);
    }

    /** Etwas auf dem Server lesen (dessen Thread), das Ergebnis steht im naechsten Schritt bereit. */
    private static <T> java.util.concurrent.CompletableFuture<T> onServer(java.util.function.Supplier<T> s) {
        var f = new java.util.concurrent.CompletableFuture<T>();
        var server = Minecraft.getInstance().getSingleplayerServer();
        server.execute(() -> {
            try {
                f.complete(s.get());
            } catch (RuntimeException e) {
                f.completeExceptionally(e);
            }
        });
        return f;
    }

    /** Wie onServer, wartet aber auf das Ergebnis (der Server laeuft in eigenem Thread, wartet nie auf uns). */
    private static <T> T call(java.util.function.Supplier<T> s) {
        try {
            return onServer(s).get(10, java.util.concurrent.TimeUnit.SECONDS);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static DeskBlockEntity deskBe() {
        return (DeskBlockEntity) Minecraft.getInstance().getSingleplayerServer().overworld().getBlockEntity(desk);
    }

    private static CabinetBlockEntity cabinetBe() {
        return (CabinetBlockEntity) Minecraft.getInstance().getSingleplayerServer().overworld().getBlockEntity(cabinet);
    }

    private static int countInInventory(net.minecraft.world.item.Item item) {
        ServerPlayer p = Minecraft.getInstance().getSingleplayerServer().getPlayerList().getPlayers().get(0);
        int n = 0;
        for (ItemStack s : p.getInventory().items) if (s.is(item)) n += s.getCount();
        return n;
    }

    private static int[] stock = new int[4];

    private static void script(Minecraft mc) {
        // ---- 0. Vergleichsbilder: so sehen die Minecraft-Oberflaechen aus
        waitFor(() -> mc.level.getBlockEntity(desk) instanceof DeskBlockEntity b && b.manuscriptIndex() >= 0);
        then(5, () -> mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player)));
        shot(mc, "ref-1-inventory");
        then(5, () -> mc.setScreen(null));
        then(5, () -> onServer(() -> {
            ServerPlayer p = mc.getSingleplayerServer().getPlayerList().getPlayers().get(0);
            var lvl = mc.getSingleplayerServer().overworld();
            p.openMenu(new net.minecraft.world.SimpleMenuProvider((id, inv, pl) -> new net.minecraft.world.inventory.CraftingMenu(id, inv,
                    net.minecraft.world.inventory.ContainerLevelAccess.create(lvl, desk)), net.minecraft.network.chat.Component.translatable("container.crafting")));
            return 0;
        }));
        shot(mc, "ref-2-crafting-table");
        then(5, () -> mc.setScreen(null));
        then(5, () -> onServer(() -> {
            ServerPlayer p = mc.getSingleplayerServer().getPlayerList().getPlayers().get(0);
            var lvl = mc.getSingleplayerServer().overworld();
            p.openMenu(new net.minecraft.world.SimpleMenuProvider((id, inv, pl) -> new net.minecraft.world.inventory.AnvilMenu(id, inv,
                    net.minecraft.world.inventory.ContainerLevelAccess.create(lvl, desk)), net.minecraft.network.chat.Component.translatable("container.repair")));
            return 0;
        }));
        shot(mc, "ref-3-anvil");
        then(5, () -> mc.setScreen(null));
        then(5, () -> onServer(() -> {
            ServerPlayer p = mc.getSingleplayerServer().getPlayerList().getPlayers().get(0);
            p.openMenu(new net.minecraft.world.SimpleMenuProvider((id, inv, pl) -> net.minecraft.world.inventory.ChestMenu.threeRows(id, inv),
                    net.minecraft.network.chat.Component.translatable("container.chest")));
            return 0;
        }));
        shot(mc, "ref-4-chest");
        then(5, () -> mc.setScreen(null));
        then(5, () -> onServer(() -> {
            ServerPlayer p = mc.getSingleplayerServer().getPlayerList().getPlayers().get(0);
            var lvl = mc.getSingleplayerServer().overworld();
            var v = net.minecraft.world.entity.EntityType.VILLAGER.create(lvl);
            v.moveTo(6.5, ground, 3.5);
            v.setVillagerData(v.getVillagerData().setProfession(ModVillagers.SCRIBE.get()).setLevel(2));
            lvl.addFreshEntity(v);
            v.setTradingPlayer(p);
            v.openTradingScreen(p, v.getDisplayName(), 2);
            return 0;
        }));
        shot(mc, "ref-5-scribe-trade");
        then(5, () -> mc.setScreen(null));

        // ---- 1. Uebersetzungstisch mit dem Manuskript darauf
        then(0, () -> stock = call(() -> new int[] { deskBe().ink(), deskBe().paper(), deskBe().tablets(), 0 }));
        waitFor(() -> mc.level.getBlockEntity(desk) instanceof DeskBlockEntity b && b.manuscriptIndex() >= 0 && b.tablets() > 0
                && mc.level.getBlockEntity(cabinet) != null && mc.level.getBlockEntity(press) != null);
        then(5, () -> {
            LOG.info("[playtest] Tisch beim Client: {}", mc.level.getBlockEntity(desk));
            ClientHooks.openDesk(desk);
        });
        then(10, () -> {
            check("Tisch oeffnet sich mit dem Manuskript darauf", mc.screen instanceof TileScreen);
            TileScreen t = (TileScreen) mc.screen;
            int n = t.bench.tiles.slotCount();
            for (int i = 0; i < n; i++) t.debugPick(i, true);
            // erste Haelfte mit Plaettchen, Rest getippt: beides ist ein gueltiger Weg
            for (int i = 0; i < n; i++) {
                String ok = t.bench.tiles.word(i).ok().get(0);
                try {
                    if (i % 2 == 0) t.debugPlace(ok, i); else t.debugType(i, ok);
                } catch (IllegalArgumentException e) {
                    t.debugType(i, ok);
                }
            }
            LOG.info("[playtest] {} Woerter am Tisch gesetzt, Taefelchen im Bildschirm {}", n, t.bench.tiles.tablets());
        });
        shot(mc, "desk-1-words-placed");
        then(5, () -> ((TileScreen) mc.screen).debugClickQuill());
        then(60, () -> { });
        shot(mc, "desk-2-writing");
        then(340, () -> {
            TileScreen t = (TileScreen) mc.screen;
            check("Uebersetzung ist fertig geschrieben", t.bench.tiles.isComplete());
        });
        shot(mc, "desk-3-finished");
        then(30, () -> {
            check("Uebersetzter Bogen liegt im Inventar", call(() -> countInInventory(ModItems.TRANSLATED_SHEET.get())) == 1);
            int[] now = call(() -> new int[] { deskBe().ink(), deskBe().paper(), deskBe().tablets() });
            check("Tisch hat Tinte, Papier und Taefelchen verbraucht (" + stock[0] + "/" + stock[1] + "/" + stock[2] + " -> "
                    + now[0] + "/" + now[1] + "/" + now[2] + ")", now[0] < stock[0] && now[1] == stock[1] - 1 && now[2] < stock[2]);
        });

        // ---- 2. Im Archiv ablegen (echter Rechtsklick mit dem Bogen in der Hand)
        then(0, () -> mc.setScreen(null));
        then(5, () -> onServer(() -> {
            ServerPlayer p = mc.getSingleplayerServer().getPlayerList().getPlayers().get(0);
            for (int i = 0; i < p.getInventory().items.size(); i++) {
                if (p.getInventory().items.get(i).is(ModItems.TRANSLATED_SHEET.get())) p.getInventory().selected = i < 9 ? i : p.getInventory().selected;
            }
            // in die Hand legen, wenn er nicht in der Schnellleiste liegt
            ItemStack found = ItemStack.EMPTY;
            for (ItemStack s : p.getInventory().items) if (s.is(ModItems.TRANSLATED_SHEET.get())) { found = s; break; }
            if (!found.isEmpty()) {
                p.getInventory().removeItem(found);
                p.setItemInHand(InteractionHand.MAIN_HAND, found);
            }
            return 0;
        }));
        then(10, () -> {
            var hit = new BlockHitResult(Vec3.atCenterOf(archive), Direction.UP, archive, false);
            mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, hit);
        });
        then(20, () -> {
            var prog = ClientArchive.get(fragmentId);
            check("Archiv: Uebersetzung steht beim Spieler (Client)", prog.isTranslated(0) || prog.translated() != 0L);
            String hand = call(() -> mc.getSingleplayerServer().getPlayerList().getPlayers().get(0).getMainHandItem().toString());
            check("Archiv: der Bogen ist aus der Hand verschwunden (Server: " + hand + ", Inventar "
                    + call(() -> countInInventory(ModItems.TRANSLATED_SHEET.get())) + ")", hand.startsWith("0 ") );
            ClientHooks.openArchive(archive);
        });
        shot(mc, "archive-1-all");
        then(10, () -> {
            ArchiveScreen a = (ArchiveScreen) mc.screen;
            a.debugFoundOnly(false);
            int all = a.debugRowCount();
            a.debugFoundOnly(true);
            int found = a.debugRowCount();
            a.debugFoundOnly(true);
            check("Archiv 'found' zeigt das Manuskript mit der Uebersetzung (alle " + all + " Zeilen, found " + found + ")", found > 0 && found < all);
        });
        shot(mc, "archive-2-found-only");

        // ---- 3. Presse mit Schrank: setzen, drucken, schliessen, wieder oeffnen
        then(0, () -> mc.setScreen(null));
        then(5, () -> stock = call(() -> new int[] { cabinetBe().ink(), cabinetBe().paper(), 0, 0 }));
        then(5, () -> ClientHooks.openPress(press));
        then(10, () -> {
            check("Presse oeffnet sich", mc.screen instanceof PressScreen);
            PressScreen s = (PressScreen) mc.screen;
            for (int i = 0; i < "ARCHĒ".length(); i++) {
                s.debugClickLetter("ARCHĒ".charAt(i));
                s.debugReleaseOnSlot(3 + i);
            }
        });
        shot(mc, "press-1-set");
        then(5, () -> {
            PressScreen s = (PressScreen) mc.screen;
            s.debugClick("barrel");
            s.debugRollAcross(true);
            s.debugRollAcross(false);
            s.debugClick("barrel");
            s.debugClick("paper_stock");
            s.debugClick("paper_tray");
        });
        shot(mc, "press-2-inked-paper");
        then(5, () -> {
            PressScreen s = (PressScreen) mc.screen;
            s.debugClick("crank");
        });
        then(20, () -> ((PressScreen) mc.screen).debugClick("lever"));
        then(60, () -> { });
        shot(mc, "press-3-printed");
        then(0, () -> mc.setScreen(null));   // schliessen: meldet an den Schrank
        then(20, () -> {
            Object[] r = call(() -> new Object[] { cabinetBe().forme().strip(), cabinetBe().ink(), cabinetBe().paper() });
            check("Schrank behaelt die gesetzten Lettern nach dem Schliessen ('" + r[0] + "')", ((String) r[0]).contains("ARCH"));
            check("Schrank: Tinte " + stock[0] + " -> " + r[1] + ", Papier " + stock[1] + " -> " + r[2], (int) r[1] <= stock[0]);
        });
        then(30, () -> ClientHooks.openPress(press));
        then(10, () -> {
            PressScreen s = (PressScreen) mc.screen;
            check("Wieder geoeffnet: die Lettern stehen noch in der Setzform", s.debugForme().contains("ARCH"));
            LOG.info("[playtest] gedruckte Bogen im Inventar: {}", call(() -> countInInventory(ModItems.PRINTED_SHEET.get())));
        });
        then(0, () -> mc.setScreen(null));
    }

    private static void deleteOldWorlds(Minecraft mc) throws IOException {
        Path saves = mc.gameDirectory.toPath().resolve("saves");
        if (!Files.isDirectory(saves)) return;
        try (Stream<Path> dirs = Files.list(saves)) {
            for (Path d : (Iterable<Path>) dirs.filter(p -> p.getFileName().toString().equals(NAME))::iterator) {
                try (Stream<Path> all = Files.walk(d)) {
                    all.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
                }
            }
        }
    }
}
