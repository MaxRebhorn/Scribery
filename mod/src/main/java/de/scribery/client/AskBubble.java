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

    private static final net.minecraft.resources.ResourceLocation BALD = gui("ask_scribe_bald");
    private static final net.minecraft.resources.ResourceLocation HAT = gui("ask_scribe_hat");
    private static final net.minecraft.resources.ResourceLocation RAYS = gui("ask_rays");
    private static final net.minecraft.resources.ResourceLocation SPARKLE = gui("ask_sparkle");

    /** So oft muss man auf die Muetze klicken. */
    private static final int POKES = 10;
    private static final int FALL_TICKS = 14, SHINE_TICKS = 100, EGG_TICKS = FALL_TICKS * 2 + SHINE_TICKS;
    /** Flug der Muetze: Mitte (relativ zur Figur) und Drehung in Grad. */
    private static final float[][] HAT_PATH = {
            {28, 8, 0}, {22, 3, -12}, {14, 12, -30}, {6, 28, -55}, {2, 46, -85}, {-4, 62, -120}, {-6, 74, -165}, {-6, 76, -180}};

    private int pokes, squish;
    /** Ticks seit dem zehnten Klick, oder -1. */
    private int egg = -1;

    private static net.minecraft.resources.ResourceLocation gui(String name) {
        return net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(de.scribery.Scribery.MODID, "textures/gui/" + name + ".png");
    }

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

    /** Liegt die Maus auf der Muetze? */
    boolean onHat(double mouseX, double mouseY, int left, int top) {
        return egg < 0 && mouseX >= left - 76 && mouseX < left - 22 && mouseY >= top + 92 && mouseY < top + 106;
    }

    /** Ein Klick auf die Muetze; beim zehnten faellt sie herunter. */
    void pokeHat(Font font) {
        if (egg >= 0) return;
        squish = 3;
        if (++pokes < POKES) return;
        pokes = 0;
        egg = 0;
        var lines = de.scribery.core.ScribeLines.HAT_OFF;
        say(font, lines.get(new java.util.Random().nextInt(lines.size())));
    }

    private void eggTick() {
        egg++;
        var sounds = net.minecraft.client.Minecraft.getInstance().getSoundManager();
        if (egg == FALL_TICKS) {
            sounds.play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
                    net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME, 1.4f, 1f));
            sounds.play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
                    net.minecraft.sounds.SoundEvents.VILLAGER_NO, 1.2f, 1f));
        }
        if (egg >= EGG_TICKS) egg = -1;
    }

    void tick() {
        ticks++;
        if (squish > 0) squish--;
        if (egg >= 0) eggTick();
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
        if (egg < 0) {
            g.blit(SCRIBE, left - 78, top + 92 + (squish > 0 ? 1 : 0), frame * FRAME_W, 0, FRAME_W, FRAME_H, FRAME_W * FRAMES, FRAME_H);
        } else {
            renderEgg(g, left - 78, top + 92);
        }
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

    /** Muetze faellt, Glatze glaenzt, am Ende setzt er die Muetze wieder auf. */
    private void renderEgg(GuiGraphics g, int x, int y) {
        int back = EGG_TICKS - egg;
        float flight = Math.min(1f, Math.min(egg, back) / (float) FALL_TICKS);
        float glow = Math.max(0f, Math.min(1f, Math.min(egg - FALL_TICKS / 2, back - FALL_TICKS) / 8f));
        var pose = g.pose();
        if (glow > 0) {
            pose.pushPose();
            pose.translate(x + 28, y + 4, 0);
            pose.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(egg * 2.5f));
            com.mojang.blaze3d.systems.RenderSystem.enableBlend();
            g.setColor(1f, 1f, 1f, glow);
            g.blit(RAYS, -110, -110, 220, 220, 0, 0, 256, 256, 256, 256);
            g.setColor(1f, 1f, 1f, 1f);
            pose.popPose();
        }
        int shake = egg > FALL_TICKS && egg < FALL_TICKS + 16 ? (egg % 2 == 0 ? 1 : -1) : 0;
        g.blit(BALD, x + shake, y - 14, (talking() ? egg / 3 % 2 : 0) * FRAME_W, 0, FRAME_W, 92, FRAME_W * 2, 92);

        float at = flight * (HAT_PATH.length - 1);
        int i = Math.min((int) at, HAT_PATH.length - 2);
        float f = at - i;
        float[] a = HAT_PATH[i], b = HAT_PATH[i + 1];
        pose.pushPose();
        pose.translate(x + a[0] + (b[0] - a[0]) * f, y + a[1] + (b[1] - a[1]) * f, 10);
        pose.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(a[2] + (b[2] - a[2]) * f));
        g.blit(HAT, -28, -8, 0, 0, 56, 16, 56, 16);
        pose.popPose();

        if (glow <= 0) return;
        int[][] stars = {{46, -4}, {8, 2}, {58, 22}};
        for (int s = 0; s < stars.length; s++) {
            int phase = (egg / 2 + s * 3) % 8;
            int size = Math.min(phase, 8 - phase) * 5;
            if (size > 0) {
                pose.pushPose();
                pose.translate(0, 0, 20);
                g.blit(SPARKLE, x + stars[s][0] - size / 2, y + stars[s][1] - size / 2, size, size, 0, 0, 16, 16, 16, 16);
                pose.popPose();
            }
        }
    }

    /** Ob der Klick die Blase trifft. */
    boolean contains(double mouseX, double mouseY, int left, int top) {
        return mouseX >= left - 98 && mouseX < left - 2 && mouseY >= top && mouseY < top + 80;
    }
}
