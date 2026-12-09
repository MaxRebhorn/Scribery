package de.scribery;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.levelgen.Heightmap;

/** Nur zum Testen (client/CoopTest): Der Server setzt einen Uebersetzungstisch mit Manuskript und Vorraeten, an dem zwei Spieler arbeiten. */
final class CoopServerTest {
    private static final Logger LOG = LoggerFactory.getLogger("scribery-cooptest");

    private CoopServerTest() {}

    static void setup(MinecraftServer server) {
        var level = server.overworld();
        level.getChunk(0, 0);
        int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, 2, 0);
        BlockPos desk = new BlockPos(2, y, 0);
        level.setBlockAndUpdate(desk, ModBlocks.TRANSLATOR_DESK.get().defaultBlockState());
        var be = (DeskBlockEntity) level.getBlockEntity(desk);
        be.addInk(500);
        be.addPaper(20);
        be.addTablets(40);
        be.setManuscript(ManuscriptFragmentItem.of(Manuscripts.load().get(0).id()));
        LOG.info("[cooptest] Tisch bei {} bereit", desk);
    }
}
