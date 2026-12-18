package de.scribery.client;

import java.util.ArrayList;
import java.util.List;

import org.lwjgl.glfw.GLFW;

import de.scribery.core.TileSession;
import de.scribery.core.TileSession.Hint;
import de.scribery.core.TileSession.Refusal;
import de.scribery.core.TileSession.Tile;
import de.scribery.core.TileSession.Word;
import de.scribery.core.TileSession.WriteResult;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.sounds.SoundEvents;

/**
 * Die Uebersetzungs-Station: links das Pult mit dem Manuskript und darunter der gedruckte lateinische Bogen,
 * in der Mitte das Blatt, das beschrieben wird, rechts drei Kaesten mit Plaettchen und das Federglas.
 *
 * Das Blatt ist zuerst leer. Ein Klick auf ein Wort im Manuskript oder auf dem gedruckten Bogen laesst die
 * Feder dieses Wort an seinen Platz schreiben, und darunter entsteht der Slot. In den Slot zieht man ein
 * Plaettchen; ein Klick auf das Federglas schreibt alle gelegten Woerter.
 * Koordinaten sind GUI-Pixel der Leinwand aus art/tiles-layout.json.
 */
public class TileScreen extends StationScreen {
    private static final int WRITE_TICKS_PER_WORD = 6;
    private static final int FINISH_TICKS = 30;
    private static final int PEN_TICKS = 8;
    private static final int BOXES = 3;
    private static final int LATIN_LINE = 9;

    private TileSession session;
    /** Fester Platz jedes Plaettchens im Kasten: {x, y, breite}. Bleibt, auch wenn Nachbarn fehlen. */
    private int[][] homes = new int[0][];
    private int loadedPage = -1;
    /** Was ueber jedem Slot steht: die Form, die angeklickt wurde (griechisch oder lateinisch). */
    private String[] heads = new String[0];

    private int handTile = -1;

    /** Slot, in den gerade von Hand getippt wird, oder -1. */
    private int typingSlot = -1;
    private static final int MAX_TYPED = 22;

    // Die Feder schreibt gerade ein angeklicktes Wort aufs Blatt.
    private int penSlot = -1, penTicks;

    // Schreib-Animation der Uebersetzung: Die Feder geht die Slots der Reihe nach durch.
    private int writeTick = -1;
    private List<Integer> writeOrder = List.of();
    private String[] writeFaces = new String[0];
    private int[] writeTileIds = new int[0];
    private WriteResult writeResult;
    private int finishDelay;
    /** Verbrauch, der dem Server noch nicht gemeldet ist. */
    private int pendingInk, pendingTablets;
    /** Ticks, in denen die Vorraete noch nicht vom Block uebernommen werden: die Meldung ist noch unterwegs. */
    private int syncWait;
    private String beforeWrite;
    /** Die Animation laeuft, weil dieser Spieler geschrieben hat (er schliesst das Blatt ab); sonst spielt sie nur nach, was ein anderer tat. */
    private boolean writeOwner = true;

    public TileScreen(Workbench bench) {
        super(bench);
    }

    @Override
    protected void init() {
        if (session == null) onBenchChanged();
    }

    /** Uebernimmt den Arbeitsstand. Die Blaetter sind dieselben wie die Boegen der Presse. */
    @Override
    protected void onBenchChanged() {
        boolean created = bench.tiles == null;
        if (created) {
            long seed = bench.fragment.id().hashCode();
            List<List<Integer>> sheets = bench.sheetPage >= 0
                    ? sheetRange() : bench.press.sheets();
            bench.tiles = new TileSession(bench.fragment.tileWords(), sheets,
                    wrongCounts(bench.fragment.tileWords(), sheets, seed),
                    bench.deskPos != null ? bench.deskInk : bench.startInk(), seed);
            if (bench.deskPos != null) bench.tiles.setTablets(bench.deskTablets);
        }
        session = bench.tiles;
        loadedPage = -1;
        handTile = -1;
        writeTick = -1;
        penSlot = -1;
        finishDelay = 0;
        if (created && bench.deskPos != null && !bench.deskProgress.isEmpty()) resume();
    }

    /** Die Seiten des aufgelegten Bogens als Blaetter des Tisches. */
    private List<List<Integer>> sheetRange() {
        List<List<Integer>> all = bench.press.sheets();
        int from = Math.min(bench.sheetPage, all.size());
        return all.subList(from, Math.min(all.size(), from + bench.sheetPages));
    }

    /** Macht dort weiter, wo am Tisch aufgehoert wurde. Die Vorraete zaehlt der Tisch, nicht der alte Stand. */
    private void resume() {
        if (!coopRestore(bench.deskProgress)) return;
        session.setInk(bench.deskInk);
        session.setTablets(bench.deskTablets);
        syncWait = 0;
        // Geschlossen, waehrend die Feder schon ein richtiges Blatt schrieb: jetzt abschliessen.
        if (session.pageDone() && !session.isComplete()) {
            writeOwner = true;
            finishDelay = FINISH_TICKS;
            // Liegt der Bogen noch auf dem Tisch, ist er nie angekommen (Stand von frueher): jetzt melden
            if (!bench.direct) report();
        }
    }

    /**
     * Wie viele falsche Plaettchen jedes Wort eines Blatts bekommt: so viele wie moeglich,
     * aber nur so viele, dass alle Plaettchen des Blatts in die drei Kaesten passen.
     */
    private int[] wrongCounts(List<Word> words, List<List<Integer>> sheets, long seed) {
        int[] out = new int[sheets.size()];
        for (int p = 0; p < out.length; p++) {
            int n = TileSession.WRONG_PER_WORD;
            while (n > 0 && layoutHomes(TileSession.tilesFor(words, sheets.get(p), seed, n)) == null) n--;
            out[p] = n;
        }
        return out;
    }

    private int tileWidth(Tile t) {
        return Math.min(ui.tileMaxW, font.width(t.face()) + 2 * ui.tilePad);
    }

    /** Reiht die Plaettchen in ihren Kaesten auf. Liefert null, wenn ein Kasten ueberlaeuft. */
    private int[][] layoutHomes(List<Tile> tiles) {
        int[][] out = new int[tiles.size()][];
        int[] cx = new int[BOXES], row = new int[BOXES];
        for (Tile t : tiles) {
            int[] box = ui.rect("t_box_" + t.box());
            int inner = box[2] - 2 * ui.boxInset;
            int w = tileWidth(t);
            if (cx[t.box()] > 0 && cx[t.box()] + w > inner) {
                cx[t.box()] = 0;
                row[t.box()]++;
            }
            if (row[t.box()] >= ui.boxRows) return null;
            out[t.id()] = new int[] { box[0] + ui.boxInset + cx[t.box()],
                    box[1] + ui.boxInset + row[t.box()] * ui.tileRowPitch, w };
            cx[t.box()] += w + ui.tileGap;
        }
        return out;
    }

    /** Nach einem Blattwechsel: Plaetze der Plaettchen neu bestimmen, das Blatt ist wieder leer. */
    private void syncPage() {
        if (loadedPage == session.pageIndex()) return;
        loadedPage = session.pageIndex();
        int[][] h = layoutHomes(session.tiles());
        homes = h != null ? h : new int[0][];
        heads = new String[session.slotCount()];
    }

    // ------------------------------------------------------------------ Station

    @Override
    protected Stations.Kind kind() {
        return Stations.Kind.DESK;
    }

    @Override
    protected boolean busy() {
        return writeTick >= 0 || finishDelay > 0;
    }

    @Override
    protected void stationTick() {
        // Tinte und Taefelchen gehoeren dem Tisch: Was jemand einlegt oder verbraucht, steht sofort auch hier
        if (syncWait > 0) syncWait--;
        else if (writeTick < 0 && finishDelay == 0) takeSuppliesFromDesk();
        if (penTicks > 0 && --penTicks == 0) penSlot = -1;
        if (writeTick >= 0) {
            writeTick++;
            if (writeTick % WRITE_TICKS_PER_WORD == 0) {
                int n = writeTick / WRITE_TICKS_PER_WORD;
                if (n <= writeOrder.size()) {
                    boolean wrong = writeResult.wrong()[writeOrder.get(n - 1)];
                    sound(SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, wrong ? 0.7f : 1.3f, 0.6f);
                }
                if (n >= writeOrder.size()) {
                    writeTick = -1;
                    sound(writeResult.allCorrect() ? SoundEvents.EXPERIENCE_ORB_PICKUP : SoundEvents.VILLAGER_NO, 1f, 0.5f);
                    if (writeResult.allCorrect() && writeOwner) finishDelay = FINISH_TICKS;
                }
            }
        } else if (finishDelay > 0 && --finishDelay == 0) {
            session.finishPage();
            // Gemeldet wurde schon beim Schreiben; hier nur noch den neuen Stand merken
            if (bench.deskPos != null) commit(java.util.List.of(), java.util.List.of(), 0);
            sound(SoundEvents.BOOK_PAGE_TURN, 1f, 0.6f);
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (typingSlot >= 0 && !busy()) {
            if (keyCode == GLFW.GLFW_KEY_BACKSPACE) {
                String cur = session.typed(typingSlot);
                if (cur != null) session.setTyped(typingSlot, cur.substring(0, cur.length() - 1));
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                typingSlot = -1;
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_TAB) {
                for (int k = 1; k <= session.slotCount(); k++) {
                    int next = (typingSlot + k) % session.slotCount();
                    if (session.isRevealed(next) && !session.isDone(next)) { typingSlot = next; break; }
                }
                return true;
            }
        }
        if (bench.deskPos != null) return super.keyPressed(keyCode, scanCode, modifiers);
        if (keyCode == GLFW.GLFW_KEY_N && session.isComplete()) {
            restart(fragmentIndex + 1);
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_R && session.isComplete()) {
            restart(fragmentIndex);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private void takeSuppliesFromDesk() {
        if (bench.deskPos == null || minecraft == null || minecraft.level == null
                || !(minecraft.level.getBlockEntity(bench.deskPos) instanceof de.scribery.DeskBlockEntity be)) return;
        if (session.ink() != be.ink()) session.setInk(be.ink());
        if (session.tablets() != be.tablets()) session.setTablets(be.tablets());
    }

    /** Das fertige Blatt an den Server: er legt es in die Ablage des Tisches. */
    private void report() {
        java.util.List<String> english = new java.util.ArrayList<>();
        java.util.List<String> lines = new java.util.ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (int i = 0; i < session.slotCount(); i++) {
            english.add(session.written(i));
            String w = session.word(i).latin();
            if (line.length() > 0 && line.length() + 1 + w.length() > 60) {
                lines.add(line.toString());
                line.setLength(0);
            }
            if (line.length() > 0) line.append(' ');
            line.append(w);
        }
        if (line.length() > 0) lines.add(line.toString());
        // Seite im Fragment: beim gedruckten Bogen ab seiner ersten Seite gezaehlt
        int page = bench.sheetPage >= 0 ? bench.sheetPage + session.pageIndex() : session.pageIndex();
        commit(english, bench.direct ? lines : java.util.List.of(), page);
    }

    net.minecraft.core.BlockPos deskPos() {
        return bench.deskPos;
    }

    /** Der Server hat das Blatt nicht angenommen: zurueck auf den Stand vor dem Schreiben. */
    void rejected(String reason) {
        writeTick = -1;
        finishDelay = 0;
        if (beforeWrite != null) coopRestore(beforeWrite);
        beforeWrite = null;
        pendingInk = pendingTablets = 0;
        syncWait = 0;
        takeSuppliesFromDesk();
        commit(java.util.List.of(), java.util.List.of(), 0);
        flash(reason);
    }

    /** Meldet dem Server Tinte und Taefelchen, bei fertiger Uebersetzung auch den Text. Ohne Tisch (Debug) passiert nichts. */
    private void commit(java.util.List<String> english, java.util.List<String> lines, int page) {
        if (bench.deskPos == null) return;
        de.scribery.ModNetwork.sendToServer(
                new de.scribery.ModNetwork.CommitDesk(bench.deskPos, pendingInk, pendingTablets, english, lines, page));
        if (pendingInk > 0 || pendingTablets > 0) syncWait = 20;
        pendingInk = pendingTablets = 0;
        de.scribery.ModNetwork.sendToServer(new de.scribery.ModNetwork.SaveDesk(bench.deskPos,
                session.isComplete() ? "" : coopSnapshot()));
        bench.deskInk = session.ink();
        bench.deskTablets = session.tablets();
    }

    // ------------------------------------------------------------------ gemeinsames Arbeiten

    private static final char PART = (char) 28, ITEM = (char) 30;

    /** Gleicher Tisch, gleiches Manuskript, gleiche Seitenaufteilung: nur dann passt der Stand des anderen. */
    private String coopHeader() {
        return fragmentIndex + "#" + bench.sheetPage + "+" + bench.sheetPages + "#" + (bench.direct ? 1 : 0);
    }

    @Override
    protected String coopSnapshot() {
        if (session == null) return null;
        StringBuilder h = new StringBuilder();
        for (int i = 0; i < heads.length; i++) {
            if (i > 0) h.append(ITEM);
            if (heads[i] != null) h.append(heads[i]);
        }
        return coopHeader() + PART + h + PART + session.save();
    }

    @Override
    protected boolean coopRestore(String snapshot) {
        String[] p = snapshot.split(String.valueOf(PART), -1);
        if (session == null || p.length != 3 || !p[0].equals(coopHeader())) return false;
        // Wer frisch dazukommt, kennt die Vorraete vom Tisch besser (z.B. gerade Taefelchen nachgelegt) als der alte Stand der anderen.
        int ink = session.ink(), tablets = session.tablets();
        if (!session.load(p[2])) return false;
        if (coopFreshJoin) {
            session.setInk(Math.max(ink, session.ink()));
            session.setTablets(Math.max(tablets, session.tablets()));
        }
        takeSuppliesFromDesk();   // Tinte und Taefelchen im Stand des anderen sind nur Momentaufnahmen
        loadedPage = -1;
        syncPage();
        String[] h = p[1].split(String.valueOf(ITEM), -1);
        if (h.length == heads.length) for (int i = 0; i < h.length; i++) heads[i] = h[i].isEmpty() ? null : h[i];
        return true;
    }

    private static String csv(List<Integer> l) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < l.size(); i++) sb.append(i > 0 ? "," : "").append(l.get(i));
        return sb.toString();
    }

    private static String bits(boolean[] b) {
        StringBuilder sb = new StringBuilder();
        for (boolean x : b) sb.append(x ? '1' : '0');
        return sb.toString();
    }

    private static boolean[] unbits(String s) {
        boolean[] b = new boolean[s.length()];
        for (int i = 0; i < b.length; i++) b[i] = s.charAt(i) == '1';
        return b;
    }

    private static int[] uncsv(String s) {
        if (s.isEmpty()) return new int[0];
        return java.util.Arrays.stream(s.split(",")).mapToInt(Integer::parseInt).toArray();
    }

    /** Die Feder eines anderen Spielers schreibt: Sie laeuft hier genauso ueber das Blatt. Abgeschlossen wird es von ihm. */
    @Override
    protected void coopPlay(String event) {
        String[] p = event.split(String.valueOf(PART), -1);
        if (p.length != 7 || !p[0].equals("W") || session == null || writeTick >= 0) return;
        try {
            int[] order = uncsv(p[1]), ids = uncsv(p[5]);
            boolean[] attempted = unbits(p[2]), wrong = unbits(p[3]);
            String[] faces = p[6].split(String.valueOf(ITEM), -1);
            int n = session.slotCount();
            if (attempted.length != n || wrong.length != n || ids.length != n || faces.length != n) return;
            for (int s : order) if (s < 0 || s >= n) return;
            writeResult = new WriteResult(null, attempted, wrong, p[4].equals("1"));
            writeFaces = faces;
            writeTileIds = ids;
            List<Integer> o = new ArrayList<>();
            for (int s : order) o.add(s);
            writeOrder = o;
            writeOwner = false;
            writeTick = 0;
        } catch (RuntimeException ignored) {
            // ein unlesbares Ereignis wird nicht gespielt
        }
    }

    @Override
    protected void coopRestored() {
        if (handTile >= 0 && (handTile >= session.tiles().size() || session.tiles().get(handTile).used()
                || session.tiles().get(handTile).slot() >= 0)) handTile = -1;
        if (typingSlot >= session.slotCount() || (typingSlot >= 0 && session.isDone(typingSlot))) typingSlot = -1;
    }

    @Override
    protected String coopHold() {
        return handTile >= 0 ? "tile:" + handTile : typingSlot >= 0 ? "type:" + typingSlot : "";
    }

    private boolean heldByOther(int tileId) {
        return remoteHolds().contains("tile:" + tileId);
    }

    @Override
    protected void drawRemoteHold(GuiGraphics g, String hold, int x, int y, int color) {
        try {
            if (hold.startsWith("tile:")) {
                int id = Integer.parseInt(hold.substring(5));
                if (id < 0 || id >= homes.length || id >= session.tiles().size()) return;
                int w = homes[id][2];
                drawTile(g, x - w / 2, y - ui.tileH / 2, w, session.tiles().get(id).face());
                outline(g, x - w / 2, y - ui.tileH / 2, w, ui.tileH, color);
            } else if (hold.startsWith("type:")) {
                int slot = Integer.parseInt(hold.substring(5));
                if (slot >= 0 && slot < session.slotCount()) outline(g, cellX(slot), cellY(slot) + ui.slotDy, ui.slotW, ui.tileH, color);
            }
        } catch (NumberFormatException ignored) {
            // eine kaputte Hand-Angabe wird nicht gezeichnet
        }
    }

    private static void outline(GuiGraphics g, int x, int y, int w, int h, int color) {
        fill(g, x - 1, y - 1, w + 2, 1, color);
        fill(g, x - 1, y + h, w + 2, 1, color);
        fill(g, x - 1, y, 1, h, color);
        fill(g, x + w, y, 1, h, color);
    }

    @Override
    public void removed() {
        if (bench.deskPos != null && !session.isComplete()) {
            // Das Blatt ist schon gemeldet: den Stand danach merken. Wer nur zugesehen hat, meldet nichts.
            if (!session.pageDone() || writeOwner) {
                if (session.pageDone()) session.finishPage();
                commit(java.util.List.of(), java.util.List.of(), 0);
            }
        }
        super.removed();
    }

    // ------------------------------------------------------------------ Geometrie

    /** Der Bogen dieses Blatts ist an der Presse schon gedruckt. */
    private boolean printed() {
        // Mit einem verbundenen Pult braucht der Tisch kein gedrucktes Blatt: Der Text kommt vom Pult.
        return !session.isComplete() && (bench.direct || bench.stations.lectern() || bench.sheetPage >= 0
                || bench.press.printedCount() > session.pageIndex());
    }

    private List<String> pageWords(boolean greek) {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < session.slotCount(); i++) {
            out.add(greek ? session.word(i).greek() : session.word(i).latin());
        }
        return out;
    }

    /** Wo die Woerter auf dem gedruckten Bogen stehen. */
    private int[][] latinWordRects() {
        int[] r = ui.rect("t_latin");
        return flowWords(pageWords(false), r[0] + 6, r[1] + 6, r[2] - 12, LATIN_LINE);
    }

    private int cellX(int slot) {
        return ui.cellsX + (slot % ui.cellCols) * ui.sheetCellW;
    }

    private int cellY(int slot) {
        return ui.cellsY + (slot / ui.cellCols) * ui.cellRowH;
    }

    /** Slot, in dessen Zelle (Wort und Slot darunter) der Punkt liegt. */
    private int slotAt(double x, double y) {
        if (x < ui.cellsX || y < ui.cellsY) return -1;
        int col = (int) ((x - ui.cellsX) / ui.sheetCellW);
        int row = (int) ((y - ui.cellsY) / ui.cellRowH);
        if (col >= ui.cellCols || row >= ui.cellRows) return -1;
        int slot = row * ui.cellCols + col;
        return slot < session.slotCount() ? slot : -1;
    }

    /** Wo ein Plaettchen gerade liegt: im Slot zentriert oder an seinem festen Platz im Kasten. */
    private int[] tileRect(Tile t) {
        int[] home = homes[t.id()];
        if (t.slot() >= 0) {
            return new int[] { cellX(t.slot()) + (ui.slotW - home[2]) / 2, cellY(t.slot()) + ui.slotDy, home[2], ui.tileH };
        }
        return new int[] { home[0], home[1], home[2], ui.tileH };
    }

    private Tile tileAt(double x, double y) {
        for (Tile t : session.tiles()) {
            if (t.used() || t.id() == handTile || heldByOther(t.id())) continue;
            if (in(tileRect(t), x, y, 0)) return t;
        }
        return null;
    }

    // ------------------------------------------------------------------ Eingabe

    @Override
    public void clickCanvas(double x, double y, int button) {
        if (busy() || session.isComplete() || button != 0) return;
        syncPage();

        if (bench.deskPos != null && in(takeRect(), x, y, 0)) {
            de.scribery.ModNetwork.sendToServer(new de.scribery.ModNetwork.TakeItem(bench.deskPos));
            onClose();
            return;
        }

        if (in(ui.rect("t_quill"), x, y, 2)) {
            typingSlot = -1;
            startWriting();
            return;
        }

        // Taste fuer ein Sonderzeichen beim Tippen
        if (typingSlot >= 0) {
            for (int i = 0; i < SPECIAL.length; i++) {
                if (in(specialRect(i), x, y, 0)) {
                    type(SPECIAL[i]);
                    return;
                }
            }
        }

        // Ein Wort im Manuskript oder auf dem gedruckten Bogen anklicken
        int word = bench.manuscript ? wordAt(lecternWordRects(pageWords(true)), x, y) : -1;
        if (word >= 0) {
            pick(word, session.word(word).greek());
            return;
        }
        if (printed() && !bench.direct) {
            word = wordAt(latinWordRects(), x, y);
            if (word >= 0) {
                pick(word, session.word(word).latin());
                return;
            }
        }

        Tile t = tileAt(x, y);
        if (t != null) {
            typingSlot = -1;
            session.unplace(t.id());
            handTile = t.id();
            sound(SoundEvents.ITEM_PICKUP, 1.2f, 0.4f);
            return;
        }

        // In eine leere Luecke klicken: dort das Wort von Hand tippen
        int slot = slotAt(x, y);
        typingSlot = -1;
        if (slot >= 0 && session.isRevealed(slot) && !session.isDone(slot)
                && y >= cellY(slot) + ui.slotDy && y < cellY(slot) + ui.slotDy + ui.tileH + 2) {
            typingSlot = slot;
            if (session.smudged(slot) != null) session.setTyped(slot, ""); // Klick wischt das Verschmierte weg
        }
    }

    // ------------------------------------------------------------------ Tippen

    private static final String TAKE = "Take printed sheet";
    private static final String TAKE_MANUSCRIPT = "Take manuscript";

    private int[] takeRect() {
        return buttonRect(bench.direct ? TAKE_MANUSCRIPT : TAKE, 8, 196);
    }

    private static final char[] SPECIAL = { '\u0112', '\u014C' }; // Ē Ō

    private int[] specialRect(int i) {
        int[] q = ui.rect("t_quill");
        return new int[] { q[0] - 74 + i * 16, 195, 14, 12 };   // links neben den Vorratsfaechern
    }

    private void type(char c) {
        if (typingSlot < 0 || busy() || session.isComplete()) return;
        String cur = session.typed(typingSlot) == null ? "" : session.typed(typingSlot);
        if (cur.length() >= MAX_TYPED) return;
        session.setTyped(typingSlot, cur + c);
        sound(SoundEvents.STONE_BUTTON_CLICK_ON, 1.4f, 0.3f);
    }

    @Override
    public boolean charTyped(char c, int modifiers) {
        if (typingSlot >= 0 && (Character.isLetter(c) || c == ' ' || c == '\'' || c == '-')) {
            type(c);
            return true;
        }
        return super.charTyped(c, modifiers);
    }

    /** Die Feder schreibt das angeklickte Wort an seinen Platz, darunter entsteht der Slot. */
    private void pick(int slot, String form) {
        if (!printed()) {
            flash("Print this sheet at the press first");
            return;
        }
        boolean fresh = session.reveal(slot);
        if (!fresh && form.equals(heads[slot])) return;
        heads[slot] = form; // ein zweiter Klick auf die andere Schrift schreibt das Wort in dieser neu
        penSlot = slot;
        penTicks = PEN_TICKS;
        sound(SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, 1.3f, 0.7f);
    }

    /** Losgelassen ueber einer Zelle des Blatts: Das Plaettchen liegt dort. Sonst faellt es in den Kasten. */
    @Override
    public void releaseCanvas(double x, double y, int button) {
        if (handTile < 0) return;
        int slot = slotAt(x, y);
        boolean placed = slot >= 0 && session.place(handTile, slot);
        handTile = -1;
        sound(placed ? SoundEvents.STONE_BUTTON_CLICK_ON : SoundEvents.ITEM_PICKUP, placed ? 1.1f : 0.9f, 0.5f);
    }

    /** Papier im Vorrat des Tisches, live vom Block. Ohne Tisch (Debug) fehlt nie etwas. */
    private int deskPaper() {
        if (debugPaper >= 0) return debugPaper;
        if (bench.deskPos == null || minecraft == null || minecraft.level == null) return 1;
        return minecraft.level.getBlockEntity(bench.deskPos) instanceof de.scribery.DeskBlockEntity be ? be.paper() : 0;
    }

    private void startWriting() {
        if (deskPaper() <= 0) {   // vor dem Schreiben: sonst waeren Tinte und Uebersetzung verloren
            flash(NO_PAPER);
            return;
        }
        if (!printed()) {
            flash("Print this sheet at the press first");
            return;
        }
        // Merken, was auf dem Blatt lag: Waehrend die Feder schreibt, bleiben die Plaettchen sichtbar.
        int n = session.slotCount();
        String[] faces = new String[n];
        int[] ids = new int[n];
        for (int i = 0; i < n; i++) {
            Tile t = session.tileInSlot(i);
            faces[i] = t == null ? session.typed(i) : t.face();
            ids[i] = t == null ? -1 : t.id();
        }
        String before = coopSnapshot();   // fuer den Fall, dass der Server das Schreiben nicht annimmt
        int ink0 = session.ink(), tablets0 = session.tablets();
        WriteResult r = session.write();
        if (r.refusal() != null) {
            flash(refusalText(r.refusal()));
            return;
        }
        writeResult = r;
        writeFaces = faces;
        writeTileIds = ids;
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < n; i++) if (r.attempted()[i]) order.add(i);
        writeOrder = order;
        writeTick = 0;
        writeOwner = true;
        if (bench.deskPos != null) {
            // Sofort melden, nicht erst nach der Animation: Schliessen verliert so nichts
            beforeWrite = before;
            pendingInk += ink0 - session.ink();
            pendingTablets += tablets0 - session.tablets();
            if (r.allCorrect()) report();
            else commit(java.util.List.of(), java.util.List.of(), 0);
        }
        coopEmit("W" + PART + csv(order) + PART + bits(r.attempted()) + PART + bits(r.wrong()) + PART + (r.allCorrect() ? 1 : 0)
                + PART + csv(java.util.Arrays.stream(ids).boxed().toList()) + PART + String.join(String.valueOf(ITEM),
                        java.util.Arrays.stream(faces).map(f -> f == null ? "" : f).toList()));
    }

    /** Dieser Slot wird in der laufenden Animation erst noch geschrieben. */
    private boolean pendingWrite(int slot) {
        if (writeTick < 0) return false;
        int pos = writeOrder.indexOf(slot);
        return pos >= 0 && pos >= writeTick / WRITE_TICKS_PER_WORD;
    }

    private static String refusalText(Refusal r) {
        return switch (r) {
            case EMPTY_SLOTS -> "Every word needs a tile or a typed word first";
            case NO_INK -> "The inkwell is empty";
            case NO_TABLETS -> "Not enough wooden word tablets";
            case BUSY -> "";
        };
    }

    private static final String NO_PAPER = "No paper: right-click the desk with it";
    private static final String NO_INK = "No ink: right-click the desk with it";

    private static final String[] STOCK_NAMES = { "Paper", "Ink", "Word tablets" };

    /** Platz des i-ten Vorratsfachs rechts unten, unter dem Federglas (18 x 18 wie ein Inventarfach). */
    private int[] stockRect(int i) {
        int[] box = ui.rect("t_box_2");
        return new int[] { box[0] + box[2] - 58 + i * 20, 192, 18, 18 };   // buendig mit den Kaesten
    }

    private int stockCount(int i) {
        return i == 0 ? deskPaper() : i == 1 ? session.ink() : session.tablets();
    }

    /** Die Vorraete des Tisches als Inventarfaecher mit Gegenstand und Anzahl; ein leeres Fach ist rot. */
    private void drawStock(GuiGraphics g) {
        net.minecraft.world.item.Item[] items = { net.minecraft.world.item.Items.PAPER, net.minecraft.world.item.Items.INK_SAC,
                de.scribery.ModItems.WOODEN_WORD_TABLET.get() };
        for (int i = 0; i < items.length; i++) {
            int[] r = stockRect(i);
            int count = stockCount(i);
            fill(g, r[0], r[1], r[2], r[3], count > 0 ? 0xFF8B8B8B : 0xFFA85A52);
            fill(g, r[0], r[1], r[2] - 1, 1, 0xFF373737);
            fill(g, r[0], r[1], 1, r[3] - 1, 0xFF373737);
            fill(g, r[0] + 1, r[1] + r[3] - 1, r[2] - 1, 1, 0xFFFFFFFF);
            fill(g, r[0] + r[2] - 1, r[1] + 1, 1, r[3] - 1, 0xFFFFFFFF);
            var stack = new net.minecraft.world.item.ItemStack(items[i]);
            g.renderItem(stack, r[0] + 1, r[1] + 1);
            g.renderItemDecorations(font, stack, r[0] + 1, r[1] + 1, (count > 0 ? "" : "§c") + count);
            if (in(r, mouseCX, mouseCY, 0)) g.fill(net.minecraft.client.renderer.RenderType.guiOverlay(), r[0] + 1, r[1] + 1, r[0] + 17, r[1] + 17, 0x80FFFFFF);
        }
    }

    private static String hintText(Hint h) {
        return switch (h) {
            case PICK_WORDS -> "Click a word on the manuscript";
            case PLACE_TILES -> "Drag tiles or click a gap and type";
            case WRITE -> "Click the inkwell";
            case DONE -> "Done. N: next, R: again";
        };
    }

    // ------------------------------------------------------------------ Zeichnen

    @Override
    protected void drawStation(GuiGraphics g) {
        syncPage();
        if (bench.manuscript) {
            if (session.isComplete()) drawLecternBoard(g, ui.rect("lectern"));
            else drawLectern(g, pageWords(true), session::isRevealed);
        }
        drawPrintedSheet(g);
        drawSheet(g);
        drawBoxes(g);
        if (bench.deskPos != null) drawButton(g, takeRect(), bench.direct ? TAKE_MANUSCRIPT : TAKE);
        drawQuill(g);
        if (typingSlot >= 0) {
            for (int i = 0; i < SPECIAL.length; i++) {
                int[] r = specialRect(i);
                frame(g, r, 1, "iron_block", 0xFF23232B);
                String s = String.valueOf(SPECIAL[i]);
                g.drawString(font, s, r[0] + (r[2] - font.width(s)) / 2, r[1] + 2, 0xFFC9CCD1, false);
            }
        }
        String sheet = session.isComplete() ? "" : "Sheet " + (session.pageIndex() + 1) + "/" + session.pageCount();
        boolean waiting = !session.isComplete() && !printed();
        String missing = session.isComplete() ? null : deskPaper() <= 0 ? NO_PAPER : session.ink() <= 0 ? NO_INK : null;
        drawHintLine(g, ui.rect("t_hint"), sheet, waiting ? "Print this sheet at the press first"
                : missing != null ? missing
                : session.isComplete() && bench.deskPos != null ? "Done" : hintText(session.hint()));
        if (bench.deskPos != null) drawStock(g);
    }

    private void drawCentered(GuiGraphics g, String text, int x, int y, int width, int color) {
        drawFit(g, text, x, y, width, color);
    }

    /** Zentrierter Text; ist er breiter als der Platz, wird er verkleinert, statt ueber den Rand zu laufen. */
    private void drawFit(GuiGraphics g, String text, int x, int y, int width, int color) {
        int w = font.width(text);
        if (w <= width) {
            g.drawString(font, text, x + (width - w) / 2, y, color, false);
            return;
        }
        float k = (float) width / w;
        g.pose().pushPose();
        g.pose().translate(x, y + (1 - k) * 4, 0);   // die Zeile bleibt mittig, auch verkleinert
        g.pose().scale(k, k, 1f);
        g.drawString(font, text, 0, 0, color, false);
        g.pose().popPose();
    }

    /** Form des Wortes unter dem Zeiger: auf dem Manuskript, auf dem Druck oder ueber einem Feld des Blattes. */
    @Override
    protected net.minecraft.core.BlockPos trayPos() {
        return bench.deskPos;
    }

    @Override
    protected String morphAt(int cx, int cy) {
        if (session.isComplete()) return null;
        int slot = bench.manuscript ? wordAt(lecternWordRects(pageWords(true)), cx, cy) : -1;
        if (slot < 0 && printed() && !bench.direct) slot = wordAt(latinWordRects(), cx, cy);
        if (slot < 0) {
            int cell = slotAt(cx, cy);
            if (cell >= 0 && cell < session.slotCount() && session.isRevealed(cell)) slot = cell;
        }
        if (slot < 0) return null;
        var words = bench.fragment.tileWords();
        for (int i = 0; i < words.size(); i++) if (words.get(i) == session.word(slot)) return bench.fragment.morph().get(i);
        return null;
    }

    @Override
    protected net.minecraft.network.chat.Component tooltipAt(int cx, int cy) {
        String t = null;
        if (bench.deskPos != null) {
            for (int i = 0; i < STOCK_NAMES.length; i++) {
                if (over(stockRect(i), cx, cy)) return net.minecraft.network.chat.Component.literal(STOCK_NAMES[i] + ": " + stockCount(i));
            }
        }
        if (over(ui.rect("t_quill"), cx, cy)) t = "Write the sheet (costs ink)";
        else if (bench.deskPos != null && over(takeRect(), cx, cy)) t = bench.direct ? "Take the manuscript back" : "Take the sheet back";
        else if (!session.isComplete()) {
            for (int b = 0; b < BOXES; b++) {
                if (over(ui.rect("t_box_" + b), cx, cy)) {
                    t = "Drag into a gap (costs a tablet) or type it";
                    break;
                }
            }
        }
        return t == null ? null : net.minecraft.network.chat.Component.literal(t);
    }

    /** Der gedruckte lateinische Bogen unter dem Pult. Leer, solange an der Presse nichts gedruckt ist. */
    private void drawPrintedSheet(GuiGraphics g) {
        int[] r = ui.rect("t_latin");
        if (!printed() || bench.direct) return;
        // Ein ganzer gedruckter Bogen, nicht nur ein Stueck davon
        RaggedPaper.drawClean(g, ui, r[0], r[1], r[2], r[3]);
        List<String> words = pageWords(false);
        int[][] rects = latinWordRects();
        for (int i = 0; i < rects.length; i++) {
            g.drawString(font, words.get(i), rects[i][0], rects[i][1],
                    session.isRevealed(i) ? col("parchment_1") : col("ink_0"), false);
        }
    }

    /** Das Blatt, das beschrieben wird. Ein Wort erscheint erst, wenn es angeklickt wurde. */
    private void drawSheet(GuiGraphics g) {
        if (session.isComplete()) return;   // fertig: das Blatt ist weg, der Tisch sichtbar leer
        int[] sh = ui.rect("t_sheet");
        RaggedPaper.drawClean(g, ui, sh[0], sh[1], sh[2], sh[3]);

        for (int i = 0; i < session.slotCount(); i++) {
            if (!session.isRevealed(i)) continue;
            int x = cellX(i), y = cellY(i), sy = y + ui.slotDy;
            drawCentered(g, heads[i] == null ? (bench.direct ? session.word(i).greek() : session.word(i).latin()) : heads[i], x, y + ui.headDy, ui.slotW, col("rubric"));

            if (pendingWrite(i)) {
                // die Feder ist noch nicht hier: das gelegte Plaettchen liegt noch
                if (writeTileIds[i] >= 0) {
                    int tw = homes[writeTileIds[i]][2];
                    drawTile(g, x + (ui.slotW - tw) / 2, sy, tw, writeFaces[i]);
                } else {
                    fill(g, x, sy, ui.slotW, ui.tileH, col("parchment_2"));
                    drawCentered(g, writeFaces[i], x, sy + 1, ui.slotW, col("ink_1"));
                }
            } else if (session.isDone(i)) {
                drawCentered(g, session.written(i), x, sy + 1, ui.slotW, col("ink_0"));
                fill(g, x, sy + ui.tileH - 1, ui.slotW, 1, col("parchment_1"));
            } else {
                fill(g, x, sy, ui.slotW, ui.tileH, col("parchment_2"));
                fill(g, x, sy + ui.tileH - 1, ui.slotW, 1, col("parchment_0"));
                if (typingSlot == i) {
                    fill(g, x, sy, ui.slotW, 1, col("parchment_0"));
                    fill(g, x, sy, 1, ui.tileH, col("parchment_0"));
                }
                String typedText = session.typed(i);
                if (typedText != null || typingSlot == i) {
                    String shown = typedText == null ? "" : typedText;
                    drawCentered(g, shown, x, sy + 1, ui.slotW, col("ink_1"));
                    if (typingSlot == i && (ticks / 10) % 2 == 0) {
                        int cx = x + (ui.slotW + font.width(shown)) / 2 + 1;
                        fill(g, cx, sy + 1, 1, ui.tileH - 3, col("ink_0"));
                    }
                }
                String smudged = session.smudged(i);
                if (smudged != null) {
                    drawCentered(g, smudged, x, sy + 1, ui.slotW, col("ink_0"));
                    int tw = font.width(smudged), x0 = x + (ui.slotW - tw) / 2 - 2;
                    for (int row = 0; row < ui.tileH - 2; row++) {
                        if (row % 3 == 2) continue;
                        g.fill(x0 + (row * 5) % 3, sy + 1 + row, x0 + tw + 4 - (row * 7) % 4, sy + 2 + row, col("smear"));
                    }
                }
            }
        }
        for (Tile t : session.tiles()) {
            if (t.slot() < 0 || t.id() == handTile) continue;
            int[] r = tileRect(t);
            drawTile(g, r[0], r[1], r[2], t.face());
        }
    }

    private void drawBoxes(GuiGraphics g) {
        for (int b = 0; b < BOXES; b++) {
            int[] r = ui.rect("t_box_" + b);
            frame(g, r, 3, "spruce_planks", 0xFF2A1A10);
            for (int row = 1; row < 4; row++) fill(g, r[0] + 4, r[1] + 3 + row * 10, r[2] - 8, 1, 0xFF3B2618);
        }
        for (Tile t : session.tiles()) {
            if (t.used() || t.slot() >= 0 || t.id() == handTile) continue;
            if (hiddenWhileWriting(t.id()) || heldByOther(t.id())) continue;
            int[] h = homes[t.id()];
            drawTile(g, h[0], h[1], h[2], t.face());
        }
    }

    /** Ein falsches Plaettchen kehrt erst in den Kasten zurueck, wenn die Feder an seinem Slot war. */
    private boolean hiddenWhileWriting(int tileId) {
        if (writeTick < 0) return false;
        for (int i = 0; i < writeTileIds.length; i++) {
            if (writeTileIds[i] == tileId) return pendingWrite(i);
        }
        return false;
    }

    private void drawTile(GuiGraphics g, int x, int y, int w, String text) {
        fill(g, x, y, w, ui.tileH, col("wood_4"));
        fill(g, x, y, w, 1, col("parchment_1"));
        fill(g, x, y, 1, ui.tileH, col("parchment_1"));
        fill(g, x, y + ui.tileH - 1, w, 1, col("wood_1"));
        fill(g, x + w - 1, y, 1, ui.tileH, col("wood_1"));
        drawFit(g, text, x + 2, y + 1, w - 3, col("ink_0"));
    }

    /** Das Federglas. Die Feder steckt darin, ausser sie schreibt gerade auf dem Blatt. */
    private void drawQuill(GuiGraphics g) {
        int[] q = ui.rect("t_quill");
        fill(g, q[0], q[1] + 10, 12, 10, col("lead_1"));
        fill(g, q[0] + 2, q[1] + 8, 8, 2, col("lead_2"));
        fill(g, q[0] + 3, q[1] + 10, 6, 2, session.ink() > 0 ? col("ink_0") : col("barrel_empty"));
        if (writeTick >= 0) {
            int n = Math.min(writeOrder.size() - 1, writeTick / WRITE_TICKS_PER_WORD);
            int slot = writeOrder.get(n);
            drawFeather(g, cellX(slot) + ui.slotW - 12 + (writeTick % 2), cellY(slot) + ui.slotDy - 8);
        } else if (penSlot >= 0) {
            drawFeather(g, cellX(penSlot) + ui.slotW / 2 + (penTicks % 2) * 2, cellY(penSlot) + ui.headDy - 10);
        } else {
            drawFeather(g, q[0] + 5, q[1] - 4);
        }
    }

    /** Feder, schraeg nach rechts oben, die Spitze links unten. */
    private void drawFeather(GuiGraphics g, int x, int y) {
        for (int i = 0; i < 9; i++) {
            fill(g, x + i * 2, y + 14 - i * 2, 3, 3, i < 2 ? col("ink_0") : col("gui_light"));
            if (i >= 3) fill(g, x + i * 2 + 3, y + 15 - i * 2, 2, 2, col("lead_4"));
        }
    }

    @Override
    protected void drawHand(GuiGraphics g) {
        if (handTile < 0) return;
        Tile t = session.tiles().get(handTile);
        int w = homes[handTile][2];
        drawTile(g, mouseCX - w / 2, mouseCY - ui.tileH / 2, w, t.face());
    }

    // ------------------------------------------------------------------ Hilfen fuer den Selbsttest

    /** Klickt ein Wort an: im Manuskript ({@code greek}) oder auf dem gedruckten Bogen. */
    public void debugPick(int slot, boolean greek) {
        syncPage();
        int[] r = (greek ? lecternWordRects(pageWords(true)) : latinWordRects())[slot];
        clickCanvas(r[0] + r[2] / 2.0, r[1] + 4, 0);
    }

    private int debugPaper = -1;

    /** Nur fuer den Selbsttest (ohne Welt): so viel Papier liegt im Vorrat. */
    public void debugPaper(int n) {
        debugPaper = n;
    }

    /** Zeigt auf ein Vorratsfach. */
    public void debugHoverStock(int i) {
        int[] r = stockRect(i);
        debugMouse(r[0] + 9, r[1] + 9);
    }

    /** Zeigt auf ein Teil der Oberflaeche, damit dessen Tooltip erscheint. */
    public void debugHover(String element) {
        int[] r = ui.rect(element);
        debugMouse(r[0] + r[2] / 2, r[1] + r[3] / 2);
    }

    /** Zieht ein freies Plaettchen mit diesem Wort in den Slot. */
    public void debugPlace(String face, int slot) {
        syncPage();
        for (Tile t : session.tiles()) {
            if (t.used() || t.slot() >= 0 || !t.face().equals(face)) continue;
            int[] r = tileRect(t);
            clickCanvas(r[0] + r[2] / 2.0, r[1] + r[3] / 2.0, 0);
            releaseCanvas(cellX(slot) + ui.slotW / 2.0, cellY(slot) + ui.slotDy + ui.tileH / 2.0, 0);
            return;
        }
        throw new IllegalArgumentException("Kein freies Plaettchen mit: " + face);
    }

    /** Tippt ein Wort in einen Slot, wie es der Spieler mit der Tastatur taete. */
    public void debugType(int slot, String text) {
        typingSlot = slot;
        session.setTyped(slot, text);
    }

    public void debugClickQuill() {
        int[] q = ui.rect("t_quill");
        clickCanvas(q[0] + q[2] / 2.0, q[1] + q[3] / 2.0, 0);
    }
}
