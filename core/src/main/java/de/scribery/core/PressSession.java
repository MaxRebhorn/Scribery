package de.scribery.core;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Zustand und Regeln der Presse fuer ein Fragment. Kennt weder Maus noch Minecraft.
 *
 * Die Setzform hat eine feste Zahl von Zeilen, und alle Slots sind immer da. Ein Bogen fuellt so viele,
 * wie der Text braucht. Gesperrt sind nur die Leerstellen zwischen den Woertern einer Zeile; in alle
 * anderen freien Slots kann man setzen, aber eine Letter, die dort nicht hingehoert, verwischt im Abzug. Hat ein Fragment mehr Zeilen als die Setzform, folgen weitere Boegen.
 *
 * Ablauf pro Bogen: Lettern setzen, einfaerben, Papier auflegen, kurbeln, Hebel ziehen.
 * Ist der Abzug fehlerfrei, schliesst {@link #finishPage()} den Bogen ab.
 * Slots sind durchnummeriert: Zeile * lineSlots + Spalte.
 */
public final class PressSession {
    /** So oft muss die Walze ueber eine Letter laufen. */
    public static final int INK_PASSES = 2;
    /** Eine gesetzte Letter nutzt sich beim Ablegen mit Wahrscheinlichkeit 1/WEAR_ODDS ab. */
    public static final int WEAR_ODDS = 25;

    /**
     * Ein fertig gedruckter Bogen.
     *
     * @param page  Index des Bogens im Fragment, -1 beim freien Druck
     * @param lines die gedruckten Zeilen (lateinische Umschrift bzw. das Gesetzte)
     */
    public record PrintedSheet(int page, List<String> lines) {}

    public enum Paper { NONE, ON_TRAY, FED }

    public enum Refusal { NOT_INKED, NO_PAPER, NOT_FED, BUSY }

    public enum Hint { SET_TYPE, DIP_ROLLER, ROLL_INK, LAY_PAPER, TURN_CRANK, PULL_LEVER, DONE }

    /**
     * Ergebnis eines Hebelzugs.
     *
     * @param refusal  Grund, warum nicht gedruckt wurde, sonst null
     * @param printed  gedrucktes Zeichen pro Slot, 0 = nichts
     * @param smudged  pro Slot: gehoert zu einem falschen Wort
     * @param allCorrect alle Woerter des Bogens stimmen
     */
    public record PullResult(Refusal refusal, char[] printed, boolean[] smudged, boolean allCorrect) {
        static PullResult refused(Refusal r) {
            return new PullResult(r, null, null, false);
        }
    }

    private final List<PressWord> words;
    /** Freier Druck ohne Vorlage: jeder Slot ist offen, jeder Abzug gelingt. */
    private final boolean free;
    /** Bogen -> Zeilen -> Wortindizes. */
    private final List<List<List<Integer>>> pages = new ArrayList<>();
    private final int lineSlots;
    private final int rows;
    private final int slotCount;
    private final Map<Character, Integer> stock = new LinkedHashMap<>();
    private final Random rng;
    private final List<String> finishedLines = new ArrayList<>();
    private final List<char[]> printedSheets = new ArrayList<>();
    private final List<PrintedSheet> sheetLog = new ArrayList<>();

    /** So viele Bogen Papier liegen im Vorrat. */
    public static final int START_PAPER = 16;

    private int ink;
    private int paperStock = START_PAPER;
    private int iron;
    private int pageIndex;

    // Zustand des aktuellen Bogens
    private char[] slots;
    private boolean[] fixed;
    private int[] slotWord;
    private int[] inkLevel;
    private boolean rollerCharged;
    private Paper paper = Paper.NONE;
    private boolean awaitingFinish;
    private int lastWorn;

    /** @param maxWordsPerLine hoechstens so viele Woerter in einer Zeile */
    public PressSession(List<PressWord> words, int lineSlots, int rows, int maxWordsPerLine, int stockPerLetter,
            int ink, int iron, Random rng) {
        this(words, false, lineSlots, rows, maxWordsPerLine, stockPerLetter, ink, iron, rng);
    }

    /** Presse ohne Fragment: der Spieler setzt und druckt beliebige Lettern. */
    public static PressSession free(int lineSlots, int rows, int stockPerLetter, int ink, int iron, Random rng) {
        return new PressSession(List.of(), true, lineSlots, rows, 1, stockPerLetter, ink, iron, rng);
    }

    private PressSession(List<PressWord> words, boolean free, int lineSlots, int rows, int maxWordsPerLine,
            int stockPerLetter, int ink, int iron, Random rng) {
        this.free = free;
        this.words = List.copyOf(words);
        this.lineSlots = lineSlots;
        this.rows = rows;
        this.slotCount = rows * lineSlots;
        this.ink = ink;
        this.iron = iron;
        this.rng = rng;
        for (char c : Translit.ALPHABET.toCharArray()) stock.put(c, stockPerLetter);
        List<List<Integer>> lines = LineBreaker.breakLines(
                this.words.stream().map(w -> w.latin().length()).toList(), lineSlots, maxWordsPerLine);
        for (int i = 0; i < lines.size(); i += rows) {
            pages.add(lines.subList(i, Math.min(lines.size(), i + rows)));
        }
        loadPage();
    }

    private void loadPage() {
        slots = new char[slotCount];
        fixed = new boolean[slotCount];
        slotWord = new int[slotCount];
        inkLevel = new int[slotCount];
        java.util.Arrays.fill(slotWord, -1);
        paper = Paper.NONE;
        awaitingFinish = false;
        if (isComplete() || free) return;
        List<List<Integer>> page = pages.get(pageIndex);
        for (int row = 0; row < page.size(); row++) {
            int pos = row * lineSlots;
            for (int wi : page.get(row)) {
                PressWord w = words.get(wi);
                for (int k = 0; k < w.latin().length(); k++) {
                    slotWord[pos] = wi;
                    if (w.preset()) {
                        slots[pos] = w.latin().charAt(k);
                        fixed[pos] = true;
                    }
                    pos++;
                }
                pos++;
            }
        }
    }

    // ---- Abfragen ----

    public int lineSlots() { return lineSlots; }
    public int rows() { return rows; }
    public int slotCount() { return slotCount; }
    public int pageCount() { return pages.size(); }
    public int pageIndex() { return pageIndex; }
    public boolean isComplete() { return !free && pageIndex >= pages.size(); }
    /** Freier Druck ohne Fragment. */
    public boolean isFree() { return free; }
    public int ink() { return ink; }
    public int iron() { return iron; }
    public int paperStock() { return paperStock; }
    public void setPaperStock(int n) { paperStock = Math.max(0, n); }
    public void setInk(int n) { ink = Math.max(0, n); }
    public void setStock(char letter, int n) { if (stock.containsKey(letter)) stock.put(letter, Math.max(0, n)); }
    public int stock(char letter) { return stock.getOrDefault(letter, 0); }
    public Paper paper() { return paper; }
    public boolean rollerCharged() { return rollerCharged; }
    public boolean awaitingFinish() { return awaitingFinish; }
    public List<String> finishedLines() { return List.copyOf(finishedLines); }
    /** Anzahl der Lettern, die beim letzten Abschluss eines Bogens verschlissen sind. */
    public int lastWorn() { return lastWorn; }

    /** Pro Bogen die Indizes seiner Woerter, in Textreihenfolge. */
    public List<List<Integer>> sheets() {
        List<List<Integer>> out = new ArrayList<>();
        for (List<List<Integer>> page : pages) {
            List<Integer> flat = new ArrayList<>();
            page.forEach(flat::addAll);
            out.add(flat);
        }
        return out;
    }

    /** Alle bisher fertigen Boegen in der Reihenfolge, in der sie fertig wurden. */
    public List<PrintedSheet> sheetLog() { return List.copyOf(sheetLog); }

    /** Anzahl der fertig gedruckten Boegen. */
    public int printedCount() { return printedSheets.size(); }

    /** Das Druckbild eines fertigen Bogens: ein Zeichen pro Slot, 0 = nichts. */
    public char[] printedSheet(int page) { return printedSheets.get(page).clone(); }

    public char slot(int i) { return slots[i]; }
    public boolean isFixed(int i) { return fixed[i]; }
    /** Slot gehoert zu einem Wort des Bogens. */
    public boolean isWordSlot(int i) { return slotWord[i] >= 0; }
    /** Gesperrte Leerstelle zwischen zwei Woertern einer Zeile. */
    public int inkLevel(int i) { return inkLevel[i]; }

    /** Griechischer Text des aktuellen Bogens, eine Zeile pro Eintrag. */
    public List<String> currentGreekLines() {
        List<String> out = new ArrayList<>();
        if (isComplete()) return out;
        for (List<Integer> line : pages.get(pageIndex)) {
            StringBuilder sb = new StringBuilder();
            for (int wi : line) {
                if (sb.length() > 0) sb.append(' ');
                sb.append(words.get(wi).greek());
            }
            out.add(sb.toString());
        }
        return out;
    }

    /** Alle belegten Slots sind fertig eingefaerbt, und es gibt mindestens einen. */
    public boolean isInked() {
        boolean any = false;
        for (int i = 0; i < slotCount; i++) {
            if (slots[i] == 0) continue;
            any = true;
            if (inkLevel[i] < INK_PASSES) return false;
        }
        return any;
    }

    private boolean anyLetter() {
        for (char c : slots) if (c != 0) return true;
        return false;
    }

    private boolean hasEmptyGap() {
        // Wo die Lettern liegen, ist egal: es zaehlt, ob schon so viele gesetzt sind, wie der Text braucht
        int missing = 0;
        for (int i = 0; i < slotCount; i++) {
            if (slotWord[i] >= 0 && !fixed[i]) missing++;
            if (slots[i] != 0 && !fixed[i]) missing--;
        }
        return missing > 0;
    }

    /** Der naechste sinnvolle Schritt, fuer die Hinweiszeile. */
    public Hint hint() {
        if (isComplete()) return Hint.DONE;
        if (paper == Paper.FED) return Hint.PULL_LEVER;
        if (hasEmptyGap() || (free && !anyLetter())) return Hint.SET_TYPE;
        if (!isInked()) return rollerCharged ? Hint.ROLL_INK : Hint.DIP_ROLLER;
        if (paper == Paper.NONE) return Hint.LAY_PAPER;
        return Hint.TURN_CRANK;
    }

    /** Die Setzform ist frei zugaenglich (nicht von Papier bedeckt, kein Abschluss offen). */
    private boolean formeOpen() {
        return !isComplete() && paper != Paper.FED && !awaitingFinish;
    }

    /**
     * Raeumt die Presse auf, wenn der Spieler geht: ein offener Abzug wird abgeschlossen, unbedrucktes Papier
     * geht zurueck in den Vorrat, die Walze wird abgelegt. Die gesetzten Lettern bleiben liegen.
     */
    public void closeOut() {
        if (awaitingFinish) finishPage();
        if (paper != Paper.NONE) {
            paperStock++;
            paper = Paper.NONE;
        }
        rollerCharged = false;
    }

    /** Die vom Spieler gesetzten Lettern, ein Zeichen pro Slot, Leerzeichen = nichts oder vorgesetzt. */
    public String formeString() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < slotCount; i++) sb.append(slots[i] == 0 || fixed[i] ? ' ' : slots[i]);
        return sb.toString();
    }

    /**
     * Ersetzt die gesetzten Lettern durch den gespeicherten Stand der Presse. Was nicht mehr passt (Slot
     * gesperrt, vorgesetzt oder belegt), geht in die Box.
     */
    public void replaceForme(String chars) {
        for (int i = 0; i < slotCount; i++) {
            if (!fixed[i] && slots[i] != 0) {
                slots[i] = 0;
                inkLevel[i] = 0;
            }
        }
        for (int i = 0; i < Math.min(slotCount, chars.length()); i++) {
            char c = chars.charAt(i);
            if (c == ' ' || !stock.containsKey(c)) continue;
            if (!fixed[i] && slots[i] == 0) slots[i] = c;
            else returnToCase(c);
        }
    }

    // ---- Buchstabenbox ----

    public boolean takeFromCase(char letter) {
        int n = stock(letter);
        if (n <= 0) return false;
        stock.put(letter, n - 1);
        return true;
    }

    public void returnToCase(char letter) {
        stock.merge(letter, 1, Integer::sum);
    }

    /** Giesst eine neue Letter aus einem Eisen-Nugget. */
    public boolean cast(char letter) {
        if (iron <= 0 || !stock.containsKey(letter)) return false;
        iron--;
        returnToCase(letter);
        return true;
    }

    // ---- Setzform ----

    /** Setzt eine Letter in einen leeren Slot. Nur die vorgedruckten Woerter sind fest. */
    public boolean place(int slot, char letter) {
        if (!formeOpen() || fixed[slot] || slots[slot] != 0) return false;
        slots[slot] = letter;
        inkLevel[slot] = 0;
        return true;
    }

    /** Nimmt eine gesetzte Letter wieder heraus. Liefert 0, wenn dort keine vom Spieler gesetzte liegt. */
    public char pickUp(int slot) {
        if (!formeOpen() || fixed[slot] || slots[slot] == 0) return 0;
        char c = slots[slot];
        slots[slot] = 0;
        inkLevel[slot] = 0;
        return c;
    }

    // ---- Einfaerben ----

    /** Taucht die Walze ein. Verbraucht eine Einheit Tinte. */
    public boolean dipRoller() {
        if (rollerCharged || ink <= 0) return false;
        ink--;
        rollerCharged = true;
        return true;
    }

    public void returnRoller() {
        rollerCharged = false;
    }

    /** Die Walze laeuft einmal ueber einen Slot. */
    public boolean inkSlot(int slot) {
        if (!formeOpen() || !rollerCharged || slots[slot] == 0 || inkLevel[slot] >= INK_PASSES) return false;
        inkLevel[slot]++;
        return true;
    }

    // ---- Papier, Kurbel, Hebel ----

    public boolean layPaper() {
        if (isComplete() || awaitingFinish || paper != Paper.NONE || paperStock <= 0) return false;
        paperStock--;
        paper = Paper.ON_TRAY;
        return true;
    }

    /** Zieht das Papier in die Presse. Liefert null bei Erfolg. */
    public Refusal crank() {
        if (isComplete() || awaitingFinish) return Refusal.BUSY;
        if (paper == Paper.NONE) return Refusal.NO_PAPER;
        if (paper == Paper.FED) return Refusal.BUSY;
        if (!isInked()) return Refusal.NOT_INKED;
        paper = Paper.FED;
        return null;
    }

    /** Zieht den Hebel. Gedruckt wird nur, wenn Papier in der Presse liegt. */
    public PullResult pull() {
        if (isComplete() || awaitingFinish) return PullResult.refused(Refusal.BUSY);
        if (paper == Paper.NONE) return PullResult.refused(Refusal.NO_PAPER);
        if (paper == Paper.ON_TRAY) return PullResult.refused(Refusal.NOT_FED);

        char[] printed = slots.clone();
        boolean[] smudged = new boolean[slotCount];
        if (free) {
            paper = Paper.NONE;
            java.util.Arrays.fill(inkLevel, 0);
            awaitingFinish = true;
            return new PullResult(null, printed, smudged, true);
        }
        boolean allCorrect = check(smudged);
        paper = Paper.NONE;
        java.util.Arrays.fill(inkLevel, 0);
        awaitingFinish = allCorrect;
        return new PullResult(null, printed, smudged, allCorrect);
    }

    /**
     * Prueft den gesetzten Bogen. Es zaehlen nur die Woerter und ihre Reihenfolge: in welcher Zeile und an welcher Stelle
     * sie stehen, ist egal. Leere Felder und ein Zeilenende trennen die Woerter. Falsche oder ueberzaehlige Woerter werden
     * in {@code smudged} markiert; fehlt ein Wort ganz, werden seine vorgesehenen leeren Felder markiert.
     */
    private boolean check(boolean[] smudged) {
        List<int[]> set = new ArrayList<>(); // {erstes Feld, Laenge}
        List<String> texts = new ArrayList<>();
        for (int i = 0; i < slotCount; i++) {
            if (slots[i] == 0) continue;
            int from = i;
            StringBuilder text = new StringBuilder().append(slots[i]);
            while ((i + 1) % lineSlots != 0 && slots[i + 1] != 0) text.append(slots[++i]);
            set.add(new int[] { from, text.length() });
            texts.add(text.toString());
        }
        List<Integer> targets = pages.get(pageIndex).stream().flatMap(List::stream).toList();
        int n = texts.size(), m = targets.size();
        // Laengste gemeinsame Folge: ein vergessenes Wort macht nicht alle folgenden falsch
        int[][] lcs = new int[n + 1][m + 1];
        for (int i = n - 1; i >= 0; i--) {
            for (int j = m - 1; j >= 0; j--) {
                lcs[i][j] = texts.get(i).equals(words.get(targets.get(j)).latin()) ? lcs[i + 1][j + 1] + 1
                        : Math.max(lcs[i + 1][j], lcs[i][j + 1]);
            }
        }
        boolean[] found = new boolean[n], placed = new boolean[m];
        for (int i = 0, j = 0; i < n && j < m;) {
            if (texts.get(i).equals(words.get(targets.get(j)).latin())) {
                found[i++] = true;
                placed[j++] = true;
            } else if (lcs[i + 1][j] >= lcs[i][j + 1]) {
                i++;
            } else {
                j++;
            }
        }
        for (int i = 0; i < n; i++) {
            if (!found[i]) java.util.Arrays.fill(smudged, set.get(i)[0], set.get(i)[0] + set.get(i)[1], true);
        }
        for (int j = 0; j < m; j++) {
            if (placed[j]) continue;
            for (int i = 0; i < slotCount; i++) {
                if (slotWord[i] == targets.get(j) && slots[i] == 0) smudged[i] = true;
            }
        }
        return lcs[0][0] == n && n == m;
    }

    /**
     * Schliesst einen fehlerfrei gedruckten Bogen ab: Lettern gehen zurueck in die Box
     * (abzueglich Verschleiss), der naechste Bogen wird geladen.
     */
    public boolean finishPage() {
        if (!awaitingFinish) return false;
        printedSheets.add(slots.clone());
        int firstLine = finishedLines.size();
        int donePage = free ? -1 : pageIndex;
        if (free) {
            for (int row = 0; row < rows; row++) {
                StringBuilder text = new StringBuilder();
                for (int c = 0; c < lineSlots; c++) {
                    char ch = slots[row * lineSlots + c];
                    text.append(ch == 0 ? ' ' : ch);
                }
                String t = text.toString().stripTrailing();
                if (!t.isBlank()) finishedLines.add(t);
            }
        }
        for (List<Integer> line : free ? List.<List<Integer>>of() : pages.get(pageIndex)) {
            StringBuilder text = new StringBuilder();
            for (int wi : line) {
                if (text.length() > 0) text.append(' ');
                text.append(words.get(wi).latin());
            }
            finishedLines.add(text.toString());
        }
        sheetLog.add(new PrintedSheet(donePage, List.copyOf(finishedLines.subList(firstLine, finishedLines.size()))));
        lastWorn = 0;
        if (free) {
            // Freier Druck: die Lettern bleiben in der Setzform, nur verschlissene brechen.
            for (int i = 0; i < slotCount; i++) {
                if (slots[i] != 0 && !fixed[i] && rng.nextInt(WEAR_ODDS) == 0) {
                    slots[i] = 0;
                    lastWorn++;
                }
            }
            pageIndex++;
            awaitingFinish = false;
            return true;
        }
        for (int i = 0; i < slotCount; i++) {
            if (slots[i] == 0 || fixed[i]) continue;
            if (rng.nextInt(WEAR_ODDS) == 0) lastWorn++;
            else returnToCase(slots[i]);
        }
        pageIndex++;
        loadPage();
        return true;
    }

    // ---- Gemeinsamer Stand (zwei Spieler an derselben Presse) ----

    /** Platzhalter fuer einen leeren Slot im gesicherten Stand. */
    private static final char DOT = (char) 183;

    /**
     * Der Stand des laufenden Bogens als Text: gesetzte Lettern, Einfaerbung, Papier, fertige Zeilen und Abzuege.
     * Vorraete (Lettern, Tinte, Papier, Eisen) gehoeren dem Schrank und sind nicht dabei, ebenso die Walze,
     * die ein Spieler in der Hand haelt.
     */
    public String saveShared() {
        StringBuilder sl = new StringBuilder();
        for (char c : slots) sl.append(c == 0 ? DOT : c);
        List<String> sheets = new ArrayList<>();
        for (char[] sheet : printedSheets) {
            StringBuilder b = new StringBuilder();
            for (char c : sheet) b.append(c == 0 ? DOT : c);
            sheets.add(b.toString());
        }
        String[] f = {
            "P1", Integer.toString(pageIndex), sl.toString(), Snap.ints(inkLevel), paper.name(),
            awaitingFinish ? "1" : "0", Snap.list(finishedLines), Snap.list(sheets)
        };
        return String.join(String.valueOf(Snap.FIELD), f);
    }

    /** Uebernimmt einen mit {@link #saveShared()} gesicherten Stand. Passt er nicht, bleibt alles wie es ist. */
    public boolean loadShared(String data) {
        try {
            String[] f = Snap.fields(data);
            if (f.length != 8 || !f[0].equals("P1")) return false;
            int page = Integer.parseInt(f[1]);
            if (page < 0 || (!free && page > pages.size())) return false;
            int[] lv = Snap.unints(f[3]);
            if (f[2].length() != slotCount || lv.length != slotCount) return false;
            for (int i = 0; i < slotCount; i++) {
                char c = f[2].charAt(i);
                if (c != DOT && !stock.containsKey(c)) return false;   // keine Letter aus dem Kasten
                if (lv[i] < 0 || lv[i] > INK_PASSES) return false;
            }
            Paper p = Paper.valueOf(f[4]);
            List<String> sheets = Snap.unlist(f[7]);
            for (String sh : sheets) if (sh == null || sh.length() != slotCount) return false;
            boolean hadPaper = paper != Paper.NONE;
            // Die Setzform des anderen ersetzt die eigene: Was bisher gesetzt war, geht in den Kasten zurueck, was
            // jetzt gesetzt ist, kommt heraus. So gilt bei jedem Spieler: Kasten + Setzform = Schrank.
            for (int i = 0; i < slotCount; i++) if (!fixed[i] && slots[i] != 0) returnToCase(slots[i]);
            pageIndex = page;
            loadPage();
            paper = Paper.NONE;
            if (!isComplete()) {
                for (int i = 0; i < slotCount; i++) {
                    char c = f[2].charAt(i);
                    if (c != DOT && !fixed[i]) {
                        slots[i] = c;
                        stock.computeIfPresent(c, (k, n) -> Math.max(0, n - 1));
                    }
                    inkLevel[i] = lv[i];
                }
                paper = p;
                awaitingFinish = f[5].equals("1");
            }
            // Das Blatt in der Presse gehoert zum Vorrat jedes Spielers: Wer es nur vom anderen sieht, zieht es ab,
            // damit er den Verbrauch melden kann, falls er selbst den Hebel zieht (sonst gaebe es keinen Bogen).
            boolean hasPaper = paper != Paper.NONE;
            if (hasPaper && !hadPaper) paperStock = Math.max(0, paperStock - 1);
            if (!hasPaper && hadPaper) paperStock++;
            finishedLines.clear();
            for (String l : Snap.unlist(f[6])) finishedLines.add(l == null ? "" : l);
            printedSheets.clear();
            for (String sh : sheets) {
                char[] c = sh.toCharArray();
                for (int i = 0; i < c.length; i++) if (c[i] == DOT) c[i] = 0;
                printedSheets.add(c);
            }
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }
}
