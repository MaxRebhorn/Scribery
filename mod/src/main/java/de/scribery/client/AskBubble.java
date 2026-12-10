package de.scribery.client;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;

/** Sprechblase und kleiner Schreiber neben dem Fragefenster; der Text erscheint Buchstabe fuer Buchstabe. */
final class AskBubble {
    private static final net.minecraft.resources.ResourceLocation SCRIBE =
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(de.scribery.Scribery.MODID, "textures/gui/ask_scribe.png");
    private static final int WIDTH = 96, TEXT_WIDTH = 86, LINES = 6, LINE = 11;
    private static final int CHARS_PER_TICK = 2, PAGE_PAUSE = 70;
    private static final int FRAME_W = 56, FRAME_H = 78, FRAMES = 6;

    private final List<List<String>> pages = new ArrayList<>();
    private int page, shown, waited, ticks;

    void say(Font font, String text) {
        List<String> lines = new ArrayList<>();
        for (FormattedText line : font.getSplitter().splitLines(text, TEXT_WIDTH, Style.EMPTY)) lines.add(line.getString());
        pages.clear();
        for (int i = 0; i < lines.size(); i += LINES) pages.add(lines.subList(i, Math.min(i + LINES, lines.size())));
        page = shown = waited = 0;
    }

    private int length() {
        return pages.isEmpty() ? 0 : pages.get(page).stream().mapToInt(String::length).sum();
    }

    boolean talking() {
        return shown < length();
    }

    void tick() {
        ticks++;
        if (talking()) shown = Math.min(length(), shown + CHARS_PER_TICK);
        else if (page + 1 < pages.size() && ++waited > PAGE_PAUSE) next();
    }

    /** Fuer den Selbsttest und den Klick auf die Blase: alles zeigen, beim zweiten Mal weiterblaettern. */
    void skip() {
        if (talking()) shown = length();
        else if (page + 1 < pages.size()) next();
    }

    private void next() {
        page++;
        shown = waited = 0;
    }

    /** @param left linke Kante des Fensters; Blase und Schreiber stehen links daneben. */
    void render(GuiGraphics g, Font font, int left, int top, boolean typing) {
        int frame = talking() ? 4 + ticks / 3 % 2
                : ticks % 90 < 3 ? 2 : typing ? 3 : ticks / 20 % 2;
        g.blit(SCRIBE, left - 78, top + 92, frame * FRAME_W, 0, FRAME_W, FRAME_H, FRAME_W * FRAMES, FRAME_H);
        if (pages.isEmpty()) return;
        List<String> lines = pages.get(page);
        int h = lines.size() * LINE + 9, x = left - 98, y = top + 80 - h, cx = left - 50;
        g.fill(x + 1, y, x + WIDTH - 1, y + h, 0xFF000000);
        g.fill(x, y + 1, x + WIDTH, y + h - 1, 0xFF000000);
        g.fill(x + 1, y + 1, x + WIDTH - 1, y + h - 1, 0xFFFFFFFF);
        for (int i = 0; i < 6; i++) {
            int half = 6 - i;
            g.fill(cx - half - 1, y + h + i, cx + half + 1, y + h + i + 1, 0xFF000000);
            g.fill(cx - half, y + h - 1 + i, cx + half, y + h + i, 0xFFFFFFFF);
        }
        int rest = shown;
        for (int i = 0; i < lines.size() && rest > 0; i++) {
            String line = lines.get(i);
            g.drawString(font, line.substring(0, Math.min(rest, line.length())), x + 6, y + 6 + i * LINE, 0xFF1E1E1E, false);
            rest -= line.length();
        }
    }

    /** Ob der Klick die Blase trifft. */
    boolean contains(double mouseX, double mouseY, int left, int top) {
        return mouseX >= left - 98 && mouseX < left - 2 && mouseY >= top && mouseY < top + 80;
    }
}
