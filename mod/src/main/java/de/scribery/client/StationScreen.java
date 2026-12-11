package de.scribery.client;

import de.scribery.Manuscripts;
import java.util.List;

import com.mojang.blaze3d.platform.Window;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.FormattedCharSequence;

/**
 * Gemeinsame Basis aller Stationen: Leinwand von 384 x 216 GUI-Pixeln, Tisch, Titelleiste, Kerze,
 * Hotbar und die Umrechnung der Maus auf Leinwand-Koordinaten.
 *
 * Die Pfeile in der Titelleiste wechseln die Station. Das ist eine Abkuerzung fuer /scribery debug;
 * im Spiel werden die Stationen spaeter eigene Bloecke.
 */
public abstract class StationScreen extends Screen {
    protected static final int FLASH_TICKS = 50;

    protected final UiLayout ui = UiLayout.get();
    protected final List<Manuscripts.Fragment> fragments = Manuscripts.load();
    protected int fragmentIndex;

    protected int ticks;
    protected int flashTicks;
    protected String flash = "";

    // Leinwand -> Bildschirm
    private float scale = 1f, originX, originY;
    protected int mouseCX, mouseCY;

    /** Der Arbeitsstand am Fragment, geteilt mit den Nachbarstationen. */
    protected Workbench bench;

    protected StationScreen(Workbench bench) {
        super(Component.literal("Scribery & Crafts"));
        this.bench = bench;
        this.fragmentIndex = bench.fragmentIndex;
    }

    /** Beginnt mit einem Fragment von vorn. */
    protected void restart(int index) {
        Workbench old = bench;
        bench = new Workbench(index, old.stations);
        bench.inherit(old);
        bench.coopPos = old.coopPos;
        fragmentIndex = bench.fragmentIndex;
        flashTicks = 0;
        onBenchChanged();
    }

    /** Die Station uebernimmt den neuen Arbeitsstand. */
    protected abstract void onBenchChanged();

    // ------------------------------------------------------------------ von der Station zu liefern

    protected abstract void stationTick();

    /** Eine Animation laeuft, Klicks werden ignoriert. */
    protected abstract boolean busy();

    /** Welche Station das ist. */
    protected abstract Stations.Kind kind();

    /** Nur fuer /scribery debug: Tab wechselt zwischen Presse und Uebersetzung. */
    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_TAB && bench.stations.equals(Stations.DEBUG) && minecraft != null) {
            minecraft.setScreen(kind() == Stations.Kind.PRESS ? new TileScreen(bench) : new PressScreen(bench));
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    // ------------------------------------------------------------------ gemeinsames Arbeiten

    /** Was ein anderer Spieler am selben Tisch gerade tut: Zeigerposition (Leinwand-Pixel) und Inhalt seiner Hand. */
    private static final class RemoteCursor {
        final int tx, ty;
        final String hold;
        float dx, dy;   // gezeichnete Position: gleitet zum Ziel, damit es trotz 20 Paketen pro Sekunde nicht ruckelt
        final boolean sight;   // hat den Form-Finder-Trank getrunken

        RemoteCursor(int x, int y, String held, RemoteCursor old) {
            tx = x; ty = y;
            sight = held.endsWith(SIGHT);
            this.hold = sight ? held.substring(0, held.length() - SIGHT.length()) : held;
            dx = old != null ? old.dx : x;
            dy = old != null ? old.dy : y;
        }
        String hold() { return hold; }
        int x() { return Math.round(dx); }
        int y() { return Math.round(dy); }
    }

    /** Haengt am Inhalt der Hand im Zeiger-Paket: dieser Spieler sieht Wortformen, also sehen sie alle am Tisch. */
    private static final String SIGHT = "|sight";

    private static final int[] COOP_COLORS = { 0xFF55FFFF, 0xFFFFAA00, 0xFFFF55FF, 0xFF55FF55 };

    private String coopMe;
    private final java.util.LinkedHashMap<String, String> coopRoster = new java.util.LinkedHashMap<>();
    private final java.util.Map<String, RemoteCursor> remotes = new java.util.HashMap<>();
    private int debugMouseX = Integer.MIN_VALUE, debugMouseY;

    /** Nur fuer Tests: setzt den Zeiger fest auf diese Leinwand-Position. */
    public void debugMouse(int x, int y) {
        debugMouseX = x;
        debugMouseY = y;
    }

    /** Wo die anderen gerade das halten, was {@code hold} nennt (Leinwand-Pixel, wie gezeichnet). */
    protected java.util.List<int[]> remoteHolding(String hold) {
        var out = new java.util.ArrayList<int[]>();
        for (var e : remotes.entrySet()) {
            if (!e.getKey().equals(coopMe) && coopRoster.containsKey(e.getKey()) && e.getValue().hold().equals(hold)) {
                out.add(new int[] { e.getValue().x(), e.getValue().y() });
            }
        }
        return out;
    }

    /** Nur fuer den Selbsttest: ein erfundener Mitspieler. */
    void debugRemote(String name, int x, int y, String hold) {
        coopRoster.put(name, name);
        remotes.put(name, new RemoteCursor(x, y, hold, null));
    }

    /** Nur fuer Tests: wie viele Spieler sitzen am Tisch. */
    public int debugRosterSize() { return coopRoster.size(); }

    /** Nur fuer Tests: Zeigerziel eines anderen Spielers, oder null. */
    public int[] debugRemoteCursor(String name) {
        for (var e : coopRoster.entrySet()) {
            if (!e.getValue().equals(name)) continue;
            RemoteCursor c = remotes.get(e.getKey());
            return c == null ? null : new int[] { c.tx, c.ty };
        }
        return null;
    }

    private boolean coopJoined;
    /** Wahr, bis der erste Stand der anderen uebernommen ist: Wer einem laufenden Tisch beitritt, hat frischere Vorraete als dessen Stand. */
    protected boolean coopFreshJoin;
    private String coopLast;
    private int coopSeq, coopSentX = Integer.MIN_VALUE, coopSentY;
    private String coopSentHold = "";

    /** Der Raum, in dem dieser Screen mit anderen Spielern arbeitet; null, wenn er das nicht tut (Pult, Debug). */
    protected net.minecraft.core.BlockPos coopPos() {
        Stations.Kind k = kind();
        return k == Stations.Kind.PRESS || k == Stations.Kind.DESK ? bench.coopPos : null;
    }

    /** Der gemeinsame Arbeitsstand als Text, oder null, wenn es keinen gibt. */
    protected String coopSnapshot() { return null; }

    /** Uebernimmt einen Stand der anderen. false, wenn er nicht zu diesem Tisch passt. */
    protected boolean coopRestore(String snapshot) { return false; }

    /** Ein Ereignis eines anderen Spielers (Animation) nachspielen. */
    protected void coopPlay(String event) {}

    /** Schickt den anderen am Tisch ein Ereignis, das sie nachspielen. */
    protected void coopEmit(String event) {
        net.minecraft.core.BlockPos pos = coopPos();
        if (pos != null && coopJoined && !coopAlone()) {
            de.scribery.ModNetwork.sendToServer(new de.scribery.ModNetwork.CoopEventIn(pos, event));
        }
    }

    /** Nach einem uebernommenen Stand: Eigenes (Hand, Eingabefeld) wieder zurechtruecken. */
    protected void coopRestored() {}

    /** Was dieser Spieler in der Hand haelt, kurz; leer = nichts. */
    protected String coopHold() { return ""; }

    /** Zeichnet, was ein anderer in der Hand haelt, am Zeiger. */
    protected void drawRemoteHold(GuiGraphics g, String hold, int x, int y, int color) {}

    /** Was gerade ein anderer in der Hand haelt (zum Verbergen und Sperren). */
    protected java.util.List<String> remoteHolds() {
        java.util.List<String> out = new java.util.ArrayList<>();
        for (RemoteCursor c : remotes.values()) if (!c.hold().isEmpty()) out.add(c.hold());
        return out;
    }

    private boolean coopAlone() {
        return coopRoster.size() < 2;
    }

    private void coopSend(String state) {
        coopSeq++;
        de.scribery.ModNetwork.sendToServer(new de.scribery.ModNetwork.CoopStateIn(coopPos(), coopSeq, state));
    }

    private void coopTick() {
        net.minecraft.core.BlockPos pos = coopPos();
        if (pos == null || minecraft == null || minecraft.player == null) return;
        if (!coopJoined) {
            coopJoined = true;
            coopMe = minecraft.player.getUUID().toString();
            de.scribery.ModNetwork.sendToServer(new de.scribery.ModNetwork.CoopJoin(pos, true));
        }
        if (coopAlone()) return;
        String s = coopSnapshot();
        if (s != null && !s.equals(coopLast)) {
            coopLast = s;
            coopSend(s);
        }
        {
            String hold = coopHold() + (ownSight() ? SIGHT : "");
            if (mouseCX != coopSentX || mouseCY != coopSentY || !hold.equals(coopSentHold)) {
                coopSentX = mouseCX;
                coopSentY = mouseCY;
                coopSentHold = hold;
                de.scribery.ModNetwork.sendToServer(new de.scribery.ModNetwork.CoopCursorIn(pos,
                        Math.max(-16, Math.min(ui.canvasW + 16, mouseCX)), Math.max(-16, Math.min(ui.canvasH + 16, mouseCY)), hold));
            }
        }
    }

    /** Wer am Tisch sitzt hat sich geaendert. Wer der Aelteste ist, schickt Neuen seinen Stand. */
    void coopRoster(java.util.List<String> ids, java.util.List<String> names) {
        boolean first = coopRoster.isEmpty();
        boolean newcomer = false;
        for (String id : ids) if (!id.equals(coopMe) && !coopRoster.containsKey(id)) newcomer = true;
        coopRoster.clear();
        for (int i = 0; i < ids.size(); i++) coopRoster.put(ids.get(i), names.get(i));
        remotes.keySet().removeIf(id -> !coopRoster.containsKey(id));
        if (newcomer && !ids.isEmpty() && ids.get(0).equals(coopMe)) coopLast = null;   // naechster Tick sendet
        // Wer neu dazukommt, wartet erst auf den Stand des Aeltesten, statt ihn mit einem leeren zu ueberschreiben.
        else if (first && ids.size() > 1) {
            coopLast = coopSnapshot();
            coopFreshJoin = true;
        }
        if (coopAlone()) coopSentX = Integer.MIN_VALUE;
    }

    void coopState(String sender, int seq, String payload) {
        boolean own = sender.equals(coopMe);
        // Der eigene Stand kommt zurueck, damit alle dieselbe Reihenfolge sehen. Ein aelterer eigener Stand zaehlt nicht mehr.
        if (own && (seq != coopSeq || payload.equals(coopLast))) return;
        if (!own && payload.equals(coopLast)) return;
        boolean fresh = coopFreshJoin;
        if (coopRestore(payload)) {
            String now = coopSnapshot();
            coopLast = now == null ? payload : fresh && !payload.equals(now) ? null : now;   // bei frischem Beitritt: eigene Vorraete an die anderen melden
            coopFreshJoin = false;
            coopRestored();
        }
    }

    void coopCursor(String sender, int x, int y, String hold) {
        // Ein Zeiger ausserhalb der Leinwand (z. B. nach Alt-Tab) wird an den Rand gelegt
        x = Math.max(-16, Math.min(ui.canvasW + 16, x));
        y = Math.max(-16, Math.min(ui.canvasH + 16, y));
        if (!sender.equals(coopMe)) remotes.put(sender, new RemoteCursor(x, y, hold, remotes.get(sender)));
    }

    /** Nur fuer den Selbsttest: ein zweiter Spieler mit Zeiger und Hand, ohne Netz. */
    public void debugRemote(String id, String name, int x, int y, String hold) {
        coopRoster.putIfAbsent("self", "Me");
        coopRoster.put(id, name);
        remotes.put(id, new RemoteCursor(x, y, hold, null));
    }

    private void coopLeave() {
        net.minecraft.core.BlockPos pos = coopPos();
        if (!coopJoined || pos == null) return;
        coopJoined = false;
        String s = coopAlone() ? null : coopSnapshot();
        if (s != null && !s.equals(coopLast)) coopSend(s);   // der Rest sieht, wie ich aufgeraeumt habe
        de.scribery.ModNetwork.sendToServer(new de.scribery.ModNetwork.CoopJoin(pos, false));
    }

    /** Der Zeiger eines anderen Spielers: kleiner Pfeil in seiner Farbe, sein Name und, was er in der Hand haelt. */
    private void drawRemoteCursors(GuiGraphics g) {
        int idx = 0;
        float dt = minecraft != null ? minecraft.getTimer().getRealtimeDeltaTicks() : 1f;
        float f = 1f - (float) Math.pow(0.35, Math.max(dt, 0.05f));   // pro Tick ein gutes Stueck naeher ans Ziel
        for (var e : coopRoster.entrySet()) {
            int color = COOP_COLORS[idx++ % COOP_COLORS.length];
            RemoteCursor c = remotes.get(e.getKey());
            if (c == null || e.getKey().equals(coopMe)) continue;
            c.dx += (c.tx - c.dx) * f;
            c.dy += (c.ty - c.dy) * f;
            if (!c.hold().isEmpty()) drawRemoteHold(g, c.hold(), c.x(), c.y(), color);
            for (int i = 0; i < 10; i++) fill(g, c.x() - 1, c.y() + i - 1, i / 2 + 3, 3, 0xFF000000);
            for (int i = 0; i < 10; i++) fill(g, c.x(), c.y() + i, i / 2 + 1, 1, color);
            g.drawString(font, e.getValue(), c.x() + 7, c.y() + 9, color, true);
        }
    }

    @Override
    public void removed() {
        coopLeave();
        super.removed();
    }

    protected abstract void drawStation(GuiGraphics g);

    /** Was am Cursor haengt. */
    protected abstract void drawHand(GuiGraphics g);

    /** Maustaste gedrueckt, in Leinwand-Koordinaten. Oeffentlich fuer den Selbsttest. */
    public abstract void clickCanvas(double x, double y, int button);

    /** Maustaste losgelassen, in Leinwand-Koordinaten. Oeffentlich fuer den Selbsttest. */
    public abstract void releaseCanvas(double x, double y, int button);

    /** Maus bewegt, in Leinwand-Koordinaten. Oeffentlich fuer den Selbsttest. */
    public void moveCanvas(double x, double y) {}

    // ------------------------------------------------------------------ Ablauf und Eingabe

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public final void tick() {
        ticks++;
        if (flashTicks > 0) flashTicks--;
        stationTick();
        coopTick();
    }

    protected void flash(String text) {
        flash = text;
        flashTicks = FLASH_TICKS;
    }

    protected void sound(SoundEvent event, float pitch, float volume) {
        if (minecraft != null) minecraft.getSoundManager().play(SimpleSoundInstance.forUI(event, pitch, volume));
    }

    private void updateTransform() {
        Window w = minecraft.getWindow();
        double gs = w.getGuiScale();
        int fit = Math.min(w.getWidth() / ui.canvasW, w.getHeight() / ui.canvasH);
        int k = (int) Math.max(1, Math.min(Math.floor(gs), fit));
        scale = (float) (k / gs);
        originX = (float) (((w.getWidth() - ui.canvasW * k) / 2) / gs);
        originY = (float) (((w.getHeight() - ui.canvasH * k) / 2) / gs);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        updateTransform();
        double x = (mouseX - originX) / scale, y = (mouseY - originY) / scale;
        if (button == 0 && clickTray(x, y)) return true;
        clickCanvas(x, y, button);
        return true;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        updateTransform();
        releaseCanvas((mouseX - originX) / scale, (mouseY - originY) / scale, button);
        return true;
    }

    @Override
    public void mouseMoved(double mouseX, double mouseY) {
        updateTransform();
        moveCanvas((mouseX - originX) / scale, (mouseY - originY) / scale);
    }

    // ------------------------------------------------------------------ Zeichnen

    protected static boolean in(int[] r, double x, double y, int pad) {
        return x >= r[0] - pad && x < r[0] + r[2] + pad && y >= r[1] - pad && y < r[1] + r[3] + pad;
    }

    protected int col(String name) {
        return ui.color(name);
    }

    protected static void fill(GuiGraphics g, int x, int y, int w, int h, int color) {
        g.fill(x, y, x + w, y + h, color);
    }

    /** Flaeche mit hellem Rand oben/links und dunklem unten/rechts. */
    protected static void panel(GuiGraphics g, int[] r, int face, int light, int dark) {
        panel(g, r[0], r[1], r[2], r[3], face, light, dark);
    }

    protected static void panel(GuiGraphics g, int x, int y, int w, int h, int face, int light, int dark) {
        fill(g, x, y, w, h, face);
        fill(g, x, y, w, 1, light);
        fill(g, x, y, 1, h, light);
        fill(g, x, y + h - 1, w, 1, dark);
        fill(g, x + w - 1, y, 1, h, dark);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        updateTransform();
        mouseCX = (int) Math.floor((mouseX - originX) / scale);
        mouseCY = (int) Math.floor((mouseY - originY) / scale);
        if (debugMouseX != Integer.MIN_VALUE) {   // nur fuer Tests: ein festgelegter Zeiger
            mouseCX = debugMouseX;
            mouseCY = debugMouseY;
            mouseX = (int) (originX + mouseCX * scale);   // der Tooltip erscheint an derselben Stelle
            mouseY = (int) (originY + mouseCY * scale);
        }

        g.pose().pushPose();
        g.pose().translate(originX, originY, 0);
        g.pose().scale(scale, scale, 1);

        drawBackdrop(g);
        drawCandle(g);
        drawStation(g);
        drawTray(g);
        g.pose().translate(0, 0, 200);   // das Gehaltene liegt ueber den Gegenstands-Bildern
        drawHand(g);
        drawRemoteCursors(g);

        g.pose().popPose();
        if (!busy()) {
            String code = formSight() ? morphAt(mouseCX, mouseCY) : null;
            if (code != null) {
                g.renderComponentTooltip(font, formLines(code), mouseX, mouseY);
                return;
            }
            net.minecraft.network.chat.Component tip = tooltipAt(mouseCX, mouseCY);
            if (tip != null) g.renderTooltip(font, font.split(tip, 160), mouseX, mouseY);   // umbrechen wie bei Gegenstaenden
        }
    }

    private boolean ownSight() {
        return minecraft != null && minecraft.player != null && minecraft.player.hasEffect(de.scribery.ModPotions.formSight());
    }

    /** Hat jemand an diesem Tisch den Form-Finder-Trank getrunken? */
    private boolean formSight() {
        return ownSight() || remotes.entrySet().stream().anyMatch(e -> coopRoster.containsKey(e.getKey()) && e.getValue().sight);
    }

    // ------------------------------------------------------------------ Ablage fuer fertige Blaetter

    /** Block, dessen Ablage diese Oberflaeche zeigt (Tisch oder Presse), oder null. */
    protected net.minecraft.core.BlockPos trayPos() { return null; }

    /** Nur fuer den Selbsttest: so viele Blaetter liegen in der Ablage. */
    static int debugTray = -1;

    private int trayCount() {
        if (debugTray >= 0) return debugTray;
        var pos = trayPos();
        if (pos == null || minecraft == null || minecraft.level == null) return 0;
        return minecraft.level.getBlockEntity(pos) instanceof de.scribery.TrayBlockEntity be ? be.tray().size() : 0;
    }

    private net.minecraft.world.item.ItemStack trayIcon() {
        var pos = trayPos();
        if (debugTray < 0 && pos != null && minecraft.level.getBlockEntity(pos) instanceof de.scribery.TrayBlockEntity be) {
            return be.tray().get(be.tray().size() - 1);
        }
        return new net.minecraft.world.item.ItemStack(de.scribery.ModItems.TRANSLATED_SHEET.get());
    }

    private static final String TRAY_LABEL = "Take";

    /** Die Ablage: ein Inventarfach mit dem Blatt, links unten. Nur da, wenn etwas drin liegt. */
    protected int[] trayRect() {
        return new int[] { 176, 193, 20 + font.width(TRAY_LABEL) + 8, 18 };
    }

    private void drawTray(GuiGraphics g) {
        int n = trayCount();
        if (n <= 0) return;
        int[] r = trayRect();
        boolean hover = in(r, mouseCX, mouseCY, 0);
        panel(g, r, hover ? 0xFFD8D8D8 : col("gui_face"), col("gui_light"), col("gui_shadow"));
        var icon = trayIcon();
        g.renderItem(icon, r[0] + 2, r[1] + 1);
        g.renderItemDecorations(font, icon.copyWithCount(1), r[0] + 2, r[1] + 1, n > 1 ? String.valueOf(n) : null);
        g.drawString(font, TRAY_LABEL, r[0] + 22, r[1] + 5, col("gui_shadow"), false);
    }

    private boolean clickTray(double x, double y) {
        if (trayCount() <= 0 || trayPos() == null || !in(trayRect(), x, y, 0)) return false;
        de.scribery.ModNetwork.sendToServer(new de.scribery.ModNetwork.TakeOutput(trayPos()));
        return true;
    }

    /** Formcode des griechischen oder umschriebenen Wortes unter dem Zeiger (Leinwand-Pixel), sonst null. */
    protected String morphAt(int cx, int cy) { return null; }

    /** Wort, in dessen Rechteck der Punkt liegt, oder -1. */
    protected static int wordAt(int[][] rects, double x, double y) {
        for (int i = 0; i < rects.length; i++) {
            int[] r = rects[i];
            if (x >= r[0] - 1 && x < r[0] + r[2] + 1 && y >= r[1] - 1 && y < r[1] + 9) return i;
        }
        return -1;
    }

    private static java.util.List<net.minecraft.network.chat.Component> formLines(String code) {
        var out = new java.util.ArrayList<net.minecraft.network.chat.Component>();
        for (String line : de.scribery.core.MorphText.describe(code)) {
            var style = out.isEmpty() ? net.minecraft.ChatFormatting.WHITE
                    : out.size() == 1 ? net.minecraft.ChatFormatting.AQUA : net.minecraft.ChatFormatting.GRAY;
            out.add(net.minecraft.network.chat.Component.literal(line).withStyle(style));
        }
        return out;
    }

    /** Erklaert, was unter dem Zeiger (Leinwand-Pixel) ist; null, wenn nichts. Wird nur gezeigt, solange nichts laeuft. */
    protected net.minecraft.network.chat.Component tooltipAt(int cx, int cy) { return null; }

    /** Ist der Punkt (Leinwand-Pixel) in dieser Flaeche? */
    protected static boolean over(int[] r, int cx, int cy) {
        return cx >= r[0] && cx < r[0] + r[2] && cy >= r[1] && cy < r[1] + r[3];
    }

    private static int hash(int n) {
        n = (n ^ 61) ^ (n >>> 16);
        n *= 9;
        n ^= n >>> 4;
        n *= 0x27d4eb2d;
        n ^= n >>> 15;
        return n & 0x7fffffff;
    }

    /** Grosse, nicht kachelnde Bretterwand mit Rahmen (tools/gen_ui_textures.py). */
    private void drawBackdrop(GuiGraphics g) {
        tex(g, "backdrop", 0, 0, ui.canvasW, ui.canvasH);
    }

    private static final java.util.Map<String, ResourceLocation> TEXTURES = new java.util.HashMap<>();

    /** Zeichnet eine statische GUI-Textur aus assets/scribery/textures/gui in Originalgroesse. */
    protected static void tex(GuiGraphics g, String name, int x, int y, int w, int h) {
        ResourceLocation rl = TEXTURES.computeIfAbsent(name,
                n -> ResourceLocation.fromNamespaceAndPath(de.scribery.Scribery.MODID, "textures/gui/" + n + ".png"));
        g.blit(rl, x, y, 0f, 0f, w, h, w, h);
    }

    protected static void tex(GuiGraphics g, String name, int[] r) {
        tex(g, name, r[0], r[1], r[2], r[3]);
    }

    private static final java.util.Map<String, ResourceLocation> VANILLA = new java.util.HashMap<>();

    /** Eine Minecraft-Blocktextur (16 x 16), direkt aus dem Spiel geladen, nicht kopiert. */
    protected static ResourceLocation block(String name) {
        return VANILLA.computeIfAbsent("block/" + name,
                n -> ResourceLocation.withDefaultNamespace("textures/" + n + ".png"));
    }

    protected static ResourceLocation item(String name) {
        return VANILLA.computeIfAbsent("item/" + name,
                n -> ResourceLocation.withDefaultNamespace("textures/" + n + ".png"));
    }

    /** Fuellt eine Flaeche mit einer 16 x 16 grossen Textur, nebeneinander gelegt. */
    protected static void tile(GuiGraphics g, ResourceLocation rl, int x, int y, int w, int h) {
        for (int yy = 0; yy < h; yy += 16) {
            for (int xx = 0; xx < w; xx += 16) {
                g.blit(rl, x + xx, y + yy, 0f, 0f, Math.min(16, w - xx), Math.min(16, h - yy), 16, 16);
            }
        }
    }

    /** Rahmen der Staerke t aus einer Blocktextur um eine vertiefte Flaeche. */
    protected static void frame(GuiGraphics g, int x, int y, int w, int h, int t, String material, int interior) {
        fill(g, x, y, w, h, 0xFF0E0E12);
        tile(g, block(material), x + 1, y + 1, w - 2, h - 2);
        fill(g, x + 1, y + 1, w - 2, 1, 0x55FFFFFF);
        fill(g, x + 1, y + 1, 1, h - 2, 0x55FFFFFF);
        fill(g, x + 1, y + h - 2, w - 2, 1, 0x66000000);
        fill(g, x + w - 2, y + 1, 1, h - 2, 0x66000000);
        fill(g, x + t, y + t, w - 2 * t, h - 2 * t, interior);
        fill(g, x + t, y + t, w - 2 * t, 1, 0xAA000000);
        fill(g, x + t, y + t, 1, h - 2 * t, 0xAA000000);
        fill(g, x + t, y + h - t - 1, w - 2 * t, 1, 0x33FFFFFF);
        fill(g, x + w - t - 1, y + t, 1, h - 2 * t, 0x33FFFFFF);
    }

    protected static void frame(GuiGraphics g, int[] r, int t, String material, int interior) {
        frame(g, r[0], r[1], r[2], r[3], t, material, interior);
    }

    /** Ein einfacher Knopf im Stil der Minecraft-Oberflaeche. Die Breite richtet sich nach dem Text. */
    protected int[] buttonRect(String text, int x, int y) {
        return new int[] { x, y, font.width(text) + 12, 14 };
    }

    protected void drawButton(GuiGraphics g, int[] r, String text) {
        boolean hover = in(r, mouseCX, mouseCY, 0);
        panel(g, r, hover ? 0xFFD8D8D8 : col("gui_face"), col("gui_light"), col("gui_shadow"));
        g.drawString(font, text, r[0] + (r[2] - font.width(text)) / 2, r[1] + 3, col("gui_shadow"), false);
    }

    protected void nail(GuiGraphics g, int x, int y) {
        fill(g, x, y, 3, 3, 0xFF4A4D54);
        fill(g, x, y, 2, 2, 0xFF9A9EA6);
        fill(g, x + 2, y + 2, 1, 1, 0xFF2B2D31);
    }

    /** Die Kerze aus dem Minecraft-Item, doppelt so gross, mit eigener Flamme. */
    private void drawCandle(GuiGraphics g) {
        int x = 8, y = 32;
        g.blit(item("candle"), x, y, 14, 20, 5f, 6f, 7, 10, 16, 16);
        fill(g, x + 6, y - 3, 2, 3, col("ink_0"));
        int frame = (ticks / 4) % 4;
        int fh = new int[] { 5, 5, 4, 5 }[frame];
        int dx = new int[] { 0, 0, 1, -1 }[frame];
        int top = y - 3 - fh;
        fill(g, x + 5 + dx, top, 4, fh, col("flame_2"));
        fill(g, x + 6 + dx, top + 1, 2, fh - 1, col("flame_1"));
        fill(g, x + 6, y - 5, 2, 2, col("flame_0"));
    }

    /**
     * Reiht Woerter zeilenweise auf, wie fortlaufender Text. Liefert pro Wort {x, y, breite},
     * damit man jedes einzeln zeichnen und anklicken kann.
     */
    protected int[][] flowWords(List<String> words, int x, int y, int width, int lineHeight) {
        int[][] out = new int[words.size()][];
        int cx = 0, cy = 0, space = font.width(" ");
        for (int i = 0; i < words.size(); i++) {
            int w = font.width(words.get(i));
            if (cx > 0 && cx + w > width) {
                cx = 0;
                cy += lineHeight;
            }
            out[i] = new int[] { x + cx, y + cy, w };
            cx += w + space;
        }
        return out;
    }

    /** Wo die Woerter des Fragments auf dem Pult stehen. */
    protected int[][] lecternWordRects(List<String> words) {
        return FragmentLayout.fit(font, words, ui.rect("fragment")).words();
    }

    /** Ein sauberes kleines Lesepult aus glattem Holz: Lesebrett mit Ablageleiste, ohne Naegel. */
    protected void drawLecternBoard(GuiGraphics g, int[] r) {
        int x = r[0], y = r[1], w = r[2], h = r[3];
        int ledge = 8;
        fill(g, x + 2, y, w - 4, h, col("wood_0"));
        fill(g, x, y + 2, w, h - 4, col("wood_0"));
        fill(g, x + 2, y + 1, w - 4, h - ledge - 2, col("wood_3"));
        fill(g, x + 1, y + 2, w - 2, h - ledge - 3, col("wood_3"));
        fill(g, x + 2, y + 1, w - 4, 1, col("wood_4"));
        fill(g, x + 1, y + 2, 1, h - ledge - 3, col("wood_4"));
        fill(g, x + w - 2, y + 2, 1, h - ledge - 3, col("wood_2"));
        fill(g, x + 1, y + h - ledge - 1, w - 2, 1, col("wood_1"));
        fill(g, x + 1, y + h - ledge, w - 2, ledge - 3, col("wood_2"));
        fill(g, x + 2, y + h - ledge, w - 4, 1, col("wood_3"));
        fill(g, x + 2, y + h - 3, w - 4, 2, col("wood_1"));
    }

    /**
     * Das Pult mit dem gefundenen Fragment, links in jeder Station. Das Papier ist nur so gross wie sein Text.
     *
     * @param dimmed Woerter, die blasser gezeichnet werden (z. B. schon uebertragene)
     */
    protected void drawLectern(GuiGraphics g, List<String> words, java.util.function.IntPredicate dimmed) {
        drawLecternBoard(g, ui.rect("lectern"));
        drawFragmentPaper(g, words, ui.rect("fragment"), dimmed);
    }

    /** Das Fragment als ausgefranster Zettel in der Flaeche. Pult und Vollansicht benutzen dieselbe Anordnung. */
    protected void drawFragmentPaper(GuiGraphics g, List<String> words, int[] area, java.util.function.IntPredicate dimmed) {
        FragmentLayout.Result fit = FragmentLayout.fit(font, words, area);
        // Papier und Tinte passen zum Zustand des Fragments (verkohlt, wassergeschaedigt, verblasst, gefroren)
        int look = RaggedPaper.look(bench.variant);
        RaggedPaper.draw(g, ui, fit.paper()[0], fit.paper()[1], fit.paper()[2], fit.paper()[3], 2, look);
        int[][] rects = fit.words();
        for (int i = 0; i < rects.length; i++) {
            g.drawString(font, words.get(i), rects[i][0], rects[i][1],
                    dimmed.test(i) ? RaggedPaper.color(ui, look, "parchment_0") : RaggedPaper.ink(ui, look), false);
        }
    }

    /** Hinweiszeile: links der Zaehler, rechts der naechste Schritt oder eine kurze Meldung. */
    protected void drawHintLine(GuiGraphics g, int[] r, String left, String hint) {
        boolean flashing = flashTicks > 0 && !flash.isEmpty();
        String text = flashing ? flash : (busy() ? "" : hint);
        // Ein dunkler Streifen hinter dem Text, damit er auf dem Holz lesbar bleibt
        int tw = font.width(text);
        if (tw > 0) g.fill(r[0] + r[2] - tw - 4, r[1] - 2, r[0] + r[2] + 2, r[1] + 10, 0x99000000);
        // Der Zaehler weicht, wenn der Text rechts die ganze Zeile braucht.
        if (font.width(left) + font.width(text) + 6 <= r[2]) {
            g.drawString(font, left, r[0] + 1, r[1], col("parchment_3"), true);
        }
        g.drawString(font, text, r[0] + r[2] - font.width(text) - 1, r[1],
                flashing ? col("flame_1") : col("gui_light"), true);
    }
}
