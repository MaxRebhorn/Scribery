package de.scribery.client;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.function.BooleanSupplier;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import de.scribery.DeskBlockEntity;
import de.scribery.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Zwei Spieler arbeiten am selben Uebersetzungstisch (gradlew :fabric:runCooptestServer, runCooptestA, runCooptestB,
 * gesteuert von tools/run_cooptest.py). Rolle A und B laufen in getrennten Spielen auf einem Server; jeder wartet auf das,
 * was der andere tut, und meldet [cooptest:ROLLE] OK/FEHLER. Aktiv nur mit -Dscribery.cooptest=A oder B.
 */
final class CoopTest {
    private static final Logger LOG = LogUtils.getLogger();
    private static final String ROLE = System.getProperty("scribery.cooptest", "");
    private static final boolean ENABLED = ROLE.equals("A") || ROLE.equals("B");
    private static final String OTHER = ROLE.equals("A") ? "CoopB" : "CoopA";
    private static final BlockPos DESK = new BlockPos(2, -60, 0);

    private record Step(int waitTicks, Runnable action) {}

    private static final Deque<Step> steps = new ArrayDeque<>();
    private static boolean started, done;
    private static int wait = 200, failures, checks;

    private CoopTest() {}

    static void tick() {
        if (!ENABLED || done) return;
        Minecraft mc = Minecraft.getInstance();
        if (!started) {
            if (mc.level == null || mc.player == null) return;
            if (wait-- > 0) return;
            started = true;
            mc.options.pauseOnLostFocus = false;
            try {
                script(mc);
            } catch (RuntimeException e) {
                LOG.error("[cooptest:{}] Aufbau des Ablaufs fehlgeschlagen", ROLE, e);
                failures++;
            }
            wait = steps.isEmpty() ? 0 : steps.peek().waitTicks();
            return;
        }
        if (wait-- > 0) return;
        Step step = steps.poll();
        if (step == null) {
            LOG.info("[cooptest:{}] fertig: {} Pruefungen, {} Fehler", ROLE, checks, failures);
            done = true;
            mc.stop();
            return;
        }
        try {
            step.action().run();
        } catch (RuntimeException e) {
            LOG.error("[cooptest:{}] Schritt fehlgeschlagen", ROLE, e);
            failures++;
        }
        wait = steps.isEmpty() ? 0 : steps.peek().waitTicks();
    }

    private static void then(int waitTicks, Runnable action) {
        steps.add(new Step(waitTicks, action));
    }

    private static void check(String what, boolean ok) {
        checks++;
        if (!ok) failures++;
        LOG.info("[cooptest:{}] {} {}", ROLE, ok ? "OK    " : "FEHLER", what);
    }

    /** Wartet bis zu 60 Sekunden auf die Bedingung und prueft sie dann. */
    private static void expect(String what, BooleanSupplier cond) {
        int[] left = { 120 };
        Runnable[] self = new Runnable[1];
        self[0] = () -> {
            if (cond.getAsBoolean()) {
                check(what, true);
            } else if (left[0]-- > 0) {
                steps.addFirst(new Step(10, self[0]));
            } else {
                check(what + " (Zeit abgelaufen)", false);
            }
        };
        then(5, self[0]);
    }

    private static TileScreen desk(Minecraft mc) {
        return mc.screen instanceof TileScreen t ? t : null;
    }

    private static DeskBlockEntity deskBe(Minecraft mc) {
        return mc.level.getBlockEntity(DESK) instanceof DeskBlockEntity d ? d : null;
    }

    private static void openDesk(Minecraft mc) {
        then(5, () -> ClientHooks.openDesk(DESK));
        expect("Tisch geoeffnet", () -> desk(mc) != null);
        expect("zwei Spieler am Tisch", () -> desk(mc) != null && desk(mc).debugRosterSize() == 2);
    }

    private static int inInventory(Minecraft mc, net.minecraft.world.item.Item item) {
        int n = 0;
        for (ItemStack s : mc.player.getInventory().items) if (s.is(item)) n += s.getCount();
        return n;
    }

    private static void script(Minecraft mc) {
        boolean a = ROLE.equals("A");
        expect("Tisch mit Manuskript und Vorraeten ist beim Client", () -> deskBe(mc) != null && deskBe(mc).manuscriptIndex() >= 0 && deskBe(mc).tablets() > 0);
        // Beide Spieler haben die Welt und den Tisch; A faengt an, B hat Zeit zu oeffnen
        if (!a) then(100, () -> { });
        // an den Tisch stellen: der Server nimmt Meldungen nur aus der Naehe an
        then(5, () -> mc.player.connection.sendCommand("tp " + (a ? "3.5" : "1.5") + " -60 2.5"));
        then(40, () -> check("steht am Tisch (" + (int) mc.player.distanceToSqr(Vec3.atCenterOf(DESK)) + ")", mc.player.distanceToSqr(Vec3.atCenterOf(DESK)) < 25));
        openDesk(mc);

        // ---- 1. Worte anklicken, Plaettchen legen, Zeiger sehen
        if (a) {
            then(10, () -> { desk(mc).debugPick(0, true); desk(mc).debugPick(1, true); });
            expect("B hat ein Plaettchen auf Wort 0 gelegt (A sieht es)", () -> slotFilled(mc, 0));
            then(5, () -> desk(mc).debugMouse(123, 77));
            expect("A sieht den Zeiger von B", () -> {
                int[] c = desk(mc).debugRemoteCursor("CoopB");
                return c != null && c[0] == 50 && c[1] == 60;
            });
        } else {
            expect("B sieht die Worte, die A angeklickt hat", () -> desk(mc).bench.tiles.isRevealed(0) && desk(mc).bench.tiles.isRevealed(1));
            then(5, () -> {
                String ok = desk(mc).bench.tiles.word(0).ok().get(0);
                desk(mc).debugPlace(ok, 0);
            });
            expect("B sieht den Zeiger von A", () -> {
                int[] c = desk(mc).debugRemoteCursor("CoopA");
                return c != null && c[0] == 123 && c[1] == 77;
            });
            then(5, () -> desk(mc).debugMouse(50, 60));
        }

        // ---- 2. Vorraete: A legt Taefelchen nach, waehrend B den Tisch noch offen hat (veralteter Stand)
        if (a) {
            then(60, () -> mc.setScreen(null));
            then(20, () -> mc.player.connection.sendCommand("give CoopA scribery:wooden_word_tablet 20"));
            expect("A hat Taefelchen im Inventar", () -> inInventory(mc, ModItems.WOODEN_WORD_TABLET.get()) >= 20);
            then(5, () -> {
                int idx = -1;
                for (int i = 0; i < 9; i++) if (mc.player.getInventory().items.get(i).is(ModItems.WOODEN_WORD_TABLET.get())) idx = i;
                if (idx >= 0) {
                    mc.player.getInventory().selected = idx;
                    mc.player.connection.send(new net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket(idx));
                }
            });
            then(10, () -> mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(DESK), Direction.UP, DESK, false)));
            expect("Tisch hat jetzt mehr als 40 Taefelchen", () -> deskBe(mc).tablets() > 40);
            then(5, () -> ClientHooks.openDesk(DESK));
            expect("A: wieder am Tisch mit B", () -> desk(mc) != null && desk(mc).debugRosterSize() == 2);
            then(40, () -> check("A: Taefelchen im Bildschirm = Tisch (" + desk(mc).bench.tiles.tablets() + " / " + deskBe(mc).tablets() + ")",
                    desk(mc).bench.tiles.tablets() == deskBe(mc).tablets()));
        } else {
            expect("B: sieht die nachgelegten Taefelchen (nicht den alten Stand)", () -> deskBe(mc).tablets() > 40
                    && desk(mc) != null && desk(mc).bench.tiles.tablets() == deskBe(mc).tablets());
            then(60, () -> mc.setScreen(null));   // B geht raus: sein Schliessen darf den Vorrat nicht zuruecksetzen
            then(60, () -> check("B: Tisch hat nach B's Schliessen noch alle Taefelchen (" + deskBe(mc).tablets() + ")", deskBe(mc).tablets() > 40));
        }

        // ---- 3. A schreibt allein fertig, nachdem B gegangen ist
        if (a) {
            expect("A: B ist gegangen, A sitzt allein", () -> desk(mc) != null && desk(mc).debugRosterSize() == 1);
            then(5, () -> {
                TileScreen t = desk(mc);
                int n = t.bench.tiles.slotCount();
                check("A: Bildschirm nach B's Weggang nicht leer (" + n + " Woerter)", n > 0);
                for (int i = 0; i < n; i++) t.debugPick(i, true);
                for (int i = 0; i < n; i++) {
                    String ok = t.bench.tiles.word(i).ok().get(0);
                    if (t.bench.tiles.isDone(i)) continue;
                    t.debugType(i, ok);
                }
            });
            then(5, () -> desk(mc).debugClickQuill());
            expect("A: Uebersetzung fertig", () -> desk(mc).bench.tiles.isComplete());
            expect("A: Uebersetzter Bogen im Inventar", () -> inInventory(mc, ModItems.TRANSLATED_SHEET.get()) == 1);
            then(5, () -> mc.setScreen(null));
        }
    }

    private static boolean slotFilled(Minecraft mc, int slot) {
        return desk(mc) != null && desk(mc).bench.tiles.isDone(slot) || (desk(mc) != null && slotHasTile(desk(mc), slot));
    }

    private static boolean slotHasTile(TileScreen t, int slot) {
        for (var tile : t.bench.tiles.tiles()) if (tile.slot() == slot) return true;
        return false;
    }
}
