package de.scribery.client;

import java.util.List;

import net.minecraft.client.gui.GuiGraphics;

/**
 * Nur das Pult: Kerze, Titelleiste und in der Mitte das aufgelegte Fragment. Liegt nichts auf dem Pult,
 * bleibt die Flaeche leer. Weitere Stationen erreicht man ueber die Pfeile, wenn sie angrenzen.
 */
final class LecternScreen extends StationScreen {

    LecternScreen(Workbench bench) {
        super(bench);
    }

    @Override
    protected Stations.Kind kind() {
        return Stations.Kind.LECTERN;
    }

    @Override
    protected void onBenchChanged() {}

    @Override
    protected void stationTick() {}

    @Override
    protected boolean busy() {
        return false;
    }

    @Override
    protected void drawStation(GuiGraphics g) {
        if (bench.fragment == null) return;
        // Dieselbe Anordnung wie auf dem Pult in der Presse, nur doppelt vergroessert.
        List<String> words = bench.fragment.words().stream().map(w -> w.greek()).toList();
        g.pose().pushPose();
        int[] f = ui.rect("fragment");
        g.pose().translate((ui.canvasW - 2 * f[2]) / 2f, (ui.canvasH - 2 * f[3]) / 2f, 0);
        g.pose().scale(2f, 2f, 1f);
        drawFragmentPaper(g, words, new int[] { 0, 0, f[2], f[3] }, i -> false);
        g.pose().popPose();
        // Ein Satz, was man hier sieht und was man damit tut (sonst steht das Pergament allein auf dem Holz)
        String hint = "The original Greek text. Lay it on a Translator's Desk to translate it.";
        int hw = font.width(hint);
        int hy = (ui.canvasH + 2 * f[3]) / 2 + 8;
        g.fill((ui.canvasW - hw) / 2 - 3, hy - 2, (ui.canvasW + hw) / 2 + 3, hy + 10, 0x99000000);
        g.drawString(font, hint, (ui.canvasW - hw) / 2, hy, col("gui_light"), true);
        if (bench.lecternPos != null) drawButton(g, takeRect(), TAKE);
    }

    @Override
    protected String morphAt(int cx, int cy) {
        if (bench.fragment == null) return null;
        int[] f = ui.rect("fragment");   // wie oben gezeichnet: doppelt gross und mittig
        double x = (cx - (ui.canvasW - 2 * f[2]) / 2.0) / 2, y = (cy - (ui.canvasH - 2 * f[3]) / 2.0) / 2;
        List<String> words = bench.fragment.words().stream().map(w -> w.greek()).toList();
        int i = wordAt(FragmentLayout.fit(font, words, new int[] { 0, 0, f[2], f[3] }).words(), x, y);
        return i < 0 ? null : bench.fragment.morph().get(i);
    }

    private static final String TAKE = "Take manuscript";

    private int[] takeRect() {
        String t = TAKE;
        return buttonRect(t, (ui.canvasW - (font.width(t) + 12)) / 2, 196);
    }

    @Override
    protected void drawHand(GuiGraphics g) {}

    @Override
    public void clickCanvas(double x, double y, int button) {
        if (button == 0 && bench.lecternPos != null && bench.fragment != null && in(takeRect(), x, y, 0)) {
            de.scribery.ModNetwork.sendToServer(new de.scribery.ModNetwork.TakeItem(bench.lecternPos));
            onClose();
        }
    }

    @Override
    public void releaseCanvas(double x, double y, int button) {}
}
