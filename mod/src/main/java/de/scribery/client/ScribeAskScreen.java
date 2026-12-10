package de.scribery.client;

import java.util.List;
import java.util.Random;

import de.scribery.AskService;
import de.scribery.ModNetwork;
import de.scribery.ScribeAskMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Den Schreiber nach einem Wort fragen. Das Fenster sitzt rechts in der Breite des Handelsfensters, links daneben
 * steht der Schreiber mit seiner Sprechblase.
 */
public final class ScribeAskScreen extends AbstractContainerScreen<ScribeAskMenu> {
    private static final ResourceLocation SLOT = ResourceLocation.withDefaultNamespace("container/slot");
    /** Breite des Handelsfensters; das Fragefenster liegt an dessen rechter Kante. */
    private static final int MERCHANT_WIDTH = 276;
    private static final List<String> GREETINGS = List.of(
            "Sure, what do you want to know?",
            "Which word would you like translated?",
            "You know I don't translate for free, right?",
            "Ah, a student! One emerald, please.",
            "Hrmm. Ink is not cheap, you know.");

    private final AskBubble bubble = new AskBubble();
    private EditBox input;
    private Button ask;
    private boolean greeted;

    public ScribeAskScreen(ScribeAskMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
    }

    @Override
    protected void init() {
        super.init();
        leftPos = (width - MERCHANT_WIDTH) / 2 + MERCHANT_WIDTH - imageWidth;
        String typed = input == null ? "" : input.getValue();
        input = new EditBox(font, leftPos + 29, topPos + 30, 102, 18, Component.literal("Word"));
        input.setMaxLength(AskService.MAX_WORD);
        input.setHint(Component.literal("e.g. pothen").withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
        input.setValue(typed);
        addRenderableWidget(input);
        setInitialFocus(input);
        ask = addRenderableWidget(Button.builder(Component.literal("Ask"), b -> send()).bounds(leftPos + 135, topPos + 30, 34, 18).build());
        addRenderableWidget(Button.builder(Component.literal("Trades"), b ->
                        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, ScribeAskMenu.BUTTON_TRADES))
                .bounds(leftPos + 125, topPos + 4, 44, 14).build());
        if (!greeted) {
            greeted = true;
            bubble.say(font, GREETINGS.get(new Random().nextInt(GREETINGS.size())));
        }
        update();
    }

    private boolean ready() {
        return menu.hasEmerald() && !input.getValue().isBlank();
    }

    private void update() {
        ask.active = ready();
    }

    private void send() {
        if (ready()) ModNetwork.sendToServer(new ModNetwork.AskWord(menu.containerId, input.getValue().strip()));
    }

    /** Antwort vom Server. */
    public static void answer(int containerId, String text) {
        if (Minecraft.getInstance().screen instanceof ScribeAskScreen s && s.menu.containerId == containerId) {
            s.bubble.say(s.font, text);
        }
    }

    @Override
    protected void containerTick() {
        bubble.tick();
        update();
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (input.isFocused() && key != 256) {                    // nicht mit "e" schliessen, waehrend man tippt
            if (key == 257 || key == 335) {
                send();
                return true;
            }
            if (key != 258) {
                input.keyPressed(key, scan, modifiers);
                return true;
            }
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (bubble.contains(mouseX, mouseY, leftPos, topPos)) {
            bubble.skip();
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        if (!menu.hasEmerald()) ghostEmerald(g, leftPos + 8, topPos + 31);
        bubble.render(g, font, leftPos, topPos, !input.getValue().isEmpty());
        renderTooltip(g, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        panel(g, leftPos, topPos, imageWidth, imageHeight);
        for (var slot : menu.slots) g.blitSprite(SLOT, leftPos + slot.x - 1, topPos + slot.y - 1, 18, 18);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        labels(g, font, title, playerInventoryTitle);
    }

    static void labels(GuiGraphics g, net.minecraft.client.gui.Font font, Component title, Component inventory) {
        g.drawString(font, title, 8, 7, 0x404040, false);
        g.drawString(font, "Latin letters, 1 emerald each", 8, 54, 0x606060, false);
        g.drawString(font, inventory, 8, 72, 0x404040, false);
    }

    /** Ein blasser Smaragd zeigt, was in den leeren Platz gehoert. */
    static void ghostEmerald(GuiGraphics g, int x, int y) {
        g.renderFakeItem(new ItemStack(Items.EMERALD), x, y);
        g.fill(net.minecraft.client.renderer.RenderType.guiGhostRecipeOverlay(), x, y, x + 16, y + 16, 0xA08B8B8B);
    }

    /** Ein Fenster im Stil der Inventare. */
    static void panel(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x + 2, y, x + w - 2, y + h, 0xFF000000);
        g.fill(x, y + 2, x + w, y + h - 2, 0xFF000000);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFF000000);
        g.fill(x + 1, y + 2, x + w - 1, y + h - 2, 0xFF555555);
        g.fill(x + 2, y + 1, x + w - 2, y + h - 1, 0xFF555555);
        g.fill(x + 1, y + 1, x + w - 3, y + h - 3, 0xFFFFFFFF);
        g.fill(x + 3, y + 3, x + w - 3, y + h - 3, 0xFFC6C6C6);
    }
}
