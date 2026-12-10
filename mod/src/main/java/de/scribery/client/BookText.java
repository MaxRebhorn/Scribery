package de.scribery.client;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import de.scribery.core.BookMarkup;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;

/**
 * Liest ein Buch (Markdown-Teilmenge) und setzt es in Seiten. Unterstuetzt: # ## ### Ueberschriften,
 * Absaetze, "- " Listen, **fett**, *kursiv*, Tabellen mit "|" und "---" als Trenner. Jeder Abschnitt
 * "## Page N - Titel" beginnt eine neue Seite; was davor steht, ist die Titelseite. Ein Abschnitt,
 * der nicht auf eine Seite passt, laeuft auf weitere Seiten.
 *
 * <p>Querverweise: {@code [Text](#anker)}, {@code [Text](book:id)} und {@code [Text](book:id#anker)} werden zu anklickbaren,
 * blau unterstrichenen Textstuecken (Klickereignis im Stil, Wert = Linkziel). Ueberschriften tragen einen Anker, entweder
 * fest ({@code ### Alpha {#alpha}}) oder als Slug ihres Textes; {@link #anchors} liefert Anker -> Seite.
 */
final class BookText {
    /** Textflaeche einer Seite: breit und hoch genug fuer Handbuchseiten (siehe BookScreen). */
    static final int WIDTH = 150, HEIGHT = 140, LINE = 9;
    private static final int BLACK = 0xFF000000, HEAD = 0xFF6A1E14, SUB = 0xFF5A3A22, RULE = 0xFF8F7446;
    private static final int LINK = 0xFF1B4F8F, LINK_HOVER = 0xFF2F86E0;

    /**
     * Etwas, das auf einer Seite steht: Text oder eine Linie.
     *
     * @param hover  dieselbe Zeile mit hervorgehobenen Links, oder null ohne Link
     * @param anchor Anker der Ueberschrift, die in dieser Zeile beginnt, oder null
     */
    record Drawn(int x, int y, FormattedCharSequence text, int color, float scale, int ruleWidth,
                 FormattedCharSequence hover, String anchor, Image image) {
        Drawn(int x, int y, FormattedCharSequence text, int color, float scale, int ruleWidth) {
            this(x, y, text, color, scale, ruleWidth, null, null, null);
        }

        Drawn(int x, int y, FormattedCharSequence text, int color, float scale, int ruleWidth, FormattedCharSequence hover, String anchor) {
            this(x, y, text, color, scale, ruleWidth, hover, anchor, null);
        }
    }

    /** Ein Bild auf der Seite: Datei unter textures/gui/book/<name>.png, Anzeigegroesse w x h, Texturgroesse tw x th. */
    record Image(String name, int w, int h, int tw, int th) {}

    record Page(List<Drawn> items) {}

    private BookText() {}

    static boolean exists(String id) {
        return BookText.class.getResource("/assets/scribery/books/" + id + ".md") != null;
    }

    static String read(String id) {
        try (InputStream in = BookText.class.getResourceAsStream("/assets/scribery/books/" + id + ".md")) {
            if (in == null) return null;
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            return null;
        }
    }

    // ------------------------------------------------------------------ Markdown -> Block

    private sealed interface Block permits Heading, Para, Bullet, Table, Picture, Group, Form {}

    private record Heading(int level, String text, boolean centered, String anchor) implements Block {}

    /** {@code small}: eine mit "~" beginnende Zeile darunter, kleiner gesetzt (weitere Bedeutungen). */
    private record Para(String text, boolean centered, String small) implements Block {}

    private record Bullet(String text) implements Block {}

    private record Table(List<List<String>> rows) implements Block {}

    /** {@code ![Unterschrift](name)}: ein Bild aus textures/gui/book/name.png. */
    private record Picture(String caption, String name) implements Block {}

    /** {@code >> Name}: Zwischenueberschrift einer Formengruppe. */
    private record Group(String text) implements Block {}

    /** {@code > Form | Bestimmung}: eine Form pro Zeile, die Bestimmung rechtsbuendig. */
    private record Form(String form, String parse, String meaning) implements Block {}

    /** Zerlegt den Text in Abschnitte; der erste ist die Titelseite. */
    private static List<List<Block>> sections(String md) {
        List<List<Block>> out = new ArrayList<>();
        List<Block> cur = new ArrayList<>();
        boolean cover = true;
        List<String> para = new ArrayList<>();
        List<List<String>> table = new ArrayList<>();
        Runnable flush = () -> {};
        for (String raw : md.replace("\r", "").split("\n")) {
            String line = raw.strip();
            boolean isTable = line.startsWith("|");
            if (!isTable && !table.isEmpty()) {
                cur.add(new Table(new ArrayList<>(table)));
                table.clear();
            }
            if (!para.isEmpty() && (line.isEmpty() || line.startsWith("#") || line.startsWith("- ") || line.startsWith(">") || line.startsWith("~") || line.startsWith("![") || isTable || line.equals("---"))) {
                cur.add(new Para(String.join(" ", para), cover, null));
                para.clear();
            }
            if (line.isEmpty()) continue;
            if (line.equals("---")) continue;
            if (line.startsWith("## Page")) {
                if (!cur.isEmpty()) out.add(cur);
                cur = new ArrayList<>();
                cover = false;
                String title = line.substring(2).strip();
                int dash = title.indexOf('—');
                BookMarkup.Heading hd = BookMarkup.heading(dash >= 0 ? title.substring(dash + 1).strip() : title);
                cur.add(new Heading(2, hd.text(), false, hd.anchor()));
            } else if (line.startsWith("### ")) {
                BookMarkup.Heading hd = BookMarkup.heading(line.substring(4));
                cur.add(new Heading(3, hd.text(), cover, hd.anchor()));
            } else if (line.startsWith("## ")) {
                BookMarkup.Heading hd = BookMarkup.heading(line.substring(3));
                cur.add(new Heading(2, hd.text(), cover, hd.anchor()));
            } else if (line.startsWith("# ")) {
                BookMarkup.Heading hd = BookMarkup.heading(line.substring(2));
                cur.add(new Heading(1, hd.text(), cover, hd.anchor()));
            } else if (line.startsWith("![") && line.contains("](") && line.endsWith(")")) {
                int close = line.indexOf("](");
                cur.add(new Picture(line.substring(2, close), line.substring(close + 2, line.length() - 1)));
            } else if (line.startsWith("~") && !cur.isEmpty() && cur.get(cur.size() - 1) instanceof Para last) {
                cur.set(cur.size() - 1, new Para(last.text(), last.centered(), line.substring(1).strip()));
            } else if (line.startsWith(">>")) {
                cur.add(new Group(line.substring(2).strip()));
            } else if (line.startsWith(">")) {
                String[] part = line.substring(1).split("\\|", -1);
                cur.add(new Form(part[0].strip(), part.length > 1 ? part[1].strip() : "", part.length > 2 ? part[2].strip() : ""));
            } else if (line.startsWith("- ")) {
                cur.add(new Bullet(line.substring(2).strip()));
            } else if (isTable) {
                if (line.replace("|", "").replace("-", "").replace(" ", "").isEmpty()) continue; // Trennzeile
                List<String> cells = new ArrayList<>();
                for (String c : line.substring(1, line.endsWith("|") ? line.length() - 1 : line.length()).split("\\|")) {
                    cells.add(c.strip());
                }
                table.add(cells);
            } else {
                para.add(line);
            }
        }
        if (!para.isEmpty()) cur.add(new Para(String.join(" ", para), cover, null));
        if (!table.isEmpty()) cur.add(new Table(table));
        if (!cur.isEmpty()) out.add(cur);
        return out;
    }

    // ------------------------------------------------------------------ Inline: **fett** und *kursiv*

    static MutableComponent inline(String s, boolean baseBold, int color) {
        return inline(s, baseBold, color, false);
    }

    /** Ob der Text einen Link enthaelt (dann gibt es eine zweite Fassung mit hervorgehobenem Link). */
    static boolean hasLink(String s) {
        for (BookMarkup.Span span : BookMarkup.spans(s)) if (span.target() != null) return true;
        return false;
    }

    /**
     * @param hover wahr: Links in der Hervorhebungsfarbe (wenn die Maus darueber ist). Fett und kursiv gelten ueber Links hinweg.
     */
    static MutableComponent inline(String s, boolean baseBold, int color, boolean hover) {
        MutableComponent out = Component.empty();
        boolean bold = baseBold, italic = false;
        for (BookMarkup.Span span : BookMarkup.spans(s)) {
            if (span.target() != null) {
                Style st = Style.EMPTY.withBold(bold).withItalic(italic).withUnderlined(true)
                        .withColor((hover ? LINK_HOVER : LINK) & 0xFFFFFF)
                        .withClickEvent(new ClickEvent(ClickEvent.Action.CHANGE_PAGE, span.target()));
                out.append(Component.literal(span.text()).withStyle(st));
                continue;
            }
            String t = span.text();
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < t.length(); i++) {
                char c = t.charAt(i);
                boolean twoStars = c == '*' && i + 1 < t.length() && t.charAt(i + 1) == '*';
                if (c == '*') {
                    if (sb.length() > 0) out.append(styled(sb.toString(), bold, italic, color));
                    sb.setLength(0);
                    if (twoStars) {
                        bold = !bold;
                        i++;
                    } else {
                        italic = !italic;
                    }
                } else {
                    sb.append(c);
                }
            }
            if (sb.length() > 0) out.append(styled(sb.toString(), bold, italic, color));
        }
        return out;
    }

    private static MutableComponent styled(String text, boolean bold, boolean italic, int color) {
        Style st = Style.EMPTY.withBold(bold).withItalic(italic).withColor(color & 0xFFFFFF);
        return Component.literal(text).withStyle(st);
    }

    // ------------------------------------------------------------------ Seiten setzen

    private static final class Builder {
        final Font font;
        final List<Page> pages = new ArrayList<>();
        List<Drawn> cur = new ArrayList<>();
        int y;
        /** Index des ersten Elements der letzten Ueberschrift auf dieser Seite, oder -1. */
        int headStart = -1;
        /** Das Wort, dessen Formen gerade gesetzt werden; steht auf der Folgeseite noch einmal oben. */
        String word = "";
        /** Ob zuletzt eine Form oder ein Listenpunkt gesetzt wurde: der naechste Absatz bekommt dann etwas Abstand. */
        boolean afterForm;
        /** Wenn wahr, bleiben Absaetze nicht zwingend auf einer Seite. */
        boolean allowSplit;

        record State(List<Page> pages, List<Drawn> cur, int y, int headStart) {}

        State save() {
            return new State(new ArrayList<>(pages), new ArrayList<>(cur), y, headStart);
        }

        void restore(State s) {
            pages.clear();
            pages.addAll(s.pages());
            cur = new ArrayList<>(s.cur());
            y = s.y();
            headStart = s.headStart();
        }

        Builder(Font font) {
            this.font = font;
        }

        void newPage() {
            if (!cur.isEmpty()) pages.add(new Page(cur));
            cur = new ArrayList<>();
            y = 0;
        }

        void need(int height) {
            if (y + height > HEIGHT && !cur.isEmpty()) newPage();
        }

        /** Beginnt eine neue Seite, wenn der Block nicht mehr passt, aber auf eine ganze Seite passen wuerde. */
        void keepTogether(int height) {
            if (allowSplit) {
                headStart = -1;
                return;
            }
            if (y + height > HEIGHT && height <= HEIGHT && !cur.isEmpty()) {
                // Eine Ueberschrift direkt davor wandert mit, sie soll nicht allein am Seitenende stehen
                if (headStart >= 0 && headStart < cur.size()) {
                    List<Drawn> carried = new ArrayList<>(cur.subList(headStart, cur.size()));
                    cur.subList(headStart, cur.size()).clear();
                    newPage();
                    int base = carried.get(0).y();
                    for (Drawn d : carried) cur.add(new Drawn(d.x(), d.y() - base, d.text(), d.color(), d.scale(), d.ruleWidth(), d.hover(), d.anchor(), d.image()));
                    Drawn last = carried.get(carried.size() - 1);
                    y = last.y() - base + (last.text() == null ? 3 : LINE) + 2;
                } else {
                    newPage();
                }
            }
            headStart = -1;
        }

        void line(int x, FormattedCharSequence seq, int color, float scale, int rowHeight) {
            line(x, seq, color, scale, rowHeight, null, null);
        }

        void line(int x, FormattedCharSequence seq, int color, float scale, int rowHeight, FormattedCharSequence hover, String anchor) {
            need(rowHeight);
            cur.add(new Drawn(x, y, seq, color, scale, 0, hover, anchor));
            y += rowHeight;
        }

        void rule(int x, int width) {
            need(3);
            cur.add(new Drawn(x, y + 1, null, RULE, 1f, width));
            y += 3;
        }

        /** Beginnt eine neue Doppelseite: die naechste Seite ist eine linke. */
        void spread() {
            if (!cur.isEmpty()) newPage();
            if (pages.size() % 2 == 1) pages.add(new Page(new ArrayList<>()));
            y = 0;
        }

        /** Springt auf die rechte Seite der Doppelseite, wenn man gerade auf der linken steht. */
        void toRightPage() {
            if (pages.size() % 2 == 0 && !cur.isEmpty()) newPage();
        }

        void gap(int h) {
            if (y > 0) y += h;
        }

        void finish() {
            if (!cur.isEmpty()) pages.add(new Page(cur));
        }
    }

    /** Anker -> Seitenindex (ab 0): die Seite, auf der die Ueberschrift mit diesem Anker beginnt. Der erste gewinnt. */
    static Map<String, Integer> anchors(List<Page> pages) {
        Map<String, Integer> out = new HashMap<>();
        for (int i = 0; i < pages.size(); i++) {
            for (Drawn d : pages.get(i).items()) if (d.anchor() != null) out.putIfAbsent(d.anchor(), i);
        }
        return out;
    }

    /** Setzt das Buch in Seiten. Muss auf dem Client laufen, weil es die Schriftbreite braucht. */
    static List<Page> paginate(Font font, String md) {
        Builder b = new Builder(font);
        boolean firstSection = true, inLetter = false;
        for (List<Block> section : sections(md)) {
            // Nur die Titelseite steht allein; danach fliesst der Text weiter, sonst bleiben halbe Seiten leer.
            if (firstSection) {
                b.newPage();
                b.y = 26; // Titelseite: etwas Luft oben
            } else {
                b.newPage(); // jedes neue Kapitel beginnt auf einer neuen Seite
            }
            int i = 0;
            while (i < section.size()) {
                Block block = section.get(i);
                if (!firstSection && block instanceof Heading h && h.level() == 2) {
                    // Nach den Buchstaben beginnt der naechste Abschnitt auf einer neuen Doppelseite
                    if (inLetter) {
                        b.spread();
                        inLetter = false;
                    }
                    if (i + 1 < section.size() && section.get(i + 1) instanceof Heading n && isLetter(n)) {
                        b.spread();
                        inLetter = true;
                    }
                    place(b, block, false);
                    i++;
                } else if (block instanceof Heading h && h.level() == 3 && isLetter(h)) {
                    boolean afterGroup = i > 0 && section.get(i - 1) instanceof Heading p && p.level() == 2 && inLetter;
                    if (!afterGroup) b.spread(); // jeder Buchstabe bekommt eine Doppelseite
                    inLetter = true;
                    int j = i + 1;
                    while (j < section.size() && !(section.get(j) instanceof Heading n && isLetter(n))) j++;
                    placeLetter(b, section, i, j);
                    i = j;
                } else {
                    place(b, block, firstSection);
                    i++;
                }
            }
            if (firstSection) b.newPage();
            firstSection = false;
        }
        b.finish();
        return b.pages;
    }

    /**
     * Setzt einen Buchstaben auf seine Doppelseite: links die Beschreibung, rechts das Beispiel. Absaetze bleiben
     * ganz, wenn es geht. Reicht der Platz dafuer nicht, darf ein Absatz von der linken auf die rechte Seite laufen,
     * damit der Buchstabe trotzdem eine Doppelseite bleibt.
     */
    private static void placeLetter(Builder b, List<Block> section, int from, int to) {
        Builder.State saved = b.save();
        placeRange(b, section, from, to, false);
        int used = b.pages.size() + (b.cur.isEmpty() ? 0 : 1) - saved.pages().size();
        if (used > 2) {
            b.restore(saved);
            placeRange(b, section, from, to, true);
        }
    }

    private static void placeRange(Builder b, List<Block> section, int from, int to, boolean split) {
        b.allowSplit = split;
        for (int k = from; k < to; k++) {
            Block block = section.get(k);
            if (k > from && block instanceof Para p && p.text().startsWith("Example")) b.toRightPage();
            place(b, block, false);
        }
        b.allowSplit = false;
    }

    /** Ein Buchstabenabschnitt: "1. Alpha - ...". */
    private static boolean isLetter(Heading h) {
        return h.text().matches("^\\d+\\..*");
    }

    private static int centerX(Font font, FormattedCharSequence seq, int width) {
        return Math.max(0, (width - font.width(seq)) / 2);
    }

    private static void place(Builder b, Block block, boolean cover) {
        Font font = b.font;
        if (block instanceof Heading h) {
            int color = h.level() == 3 ? SUB : HEAD;
            String htext = h.text();
            String big = null;
            // Buchstabenueberschrift "21. Phi — Φ φ": die griechischen Zeichen gross und ohne Fettdruck in eigener Zeile,
            // sonst sind sie in dieser kleinen Schrift kaum zu erkennen
            int dash = htext.indexOf(" — ");
            if (h.level() == 3 && dash > 0 && htext.substring(dash + 3).chars().anyMatch(c -> c > 0x370 && c < 0x400)) {
                big = htext.substring(dash + 3).strip();
                htext = htext.substring(0, dash);
            }
            List<FormattedCharSequence> lines = font.split(inline(htext, true, color), WIDTH);
            b.gap(h.level() == 3 ? (b.cur.isEmpty() || b.y < 20 ? 2 : 5) : 0);
            b.need(lines.size() * LINE + 2 * LINE); // Ueberschrift nicht allein am Seitenende
            b.headStart = b.cur.size();
            // Seitentitel (Ebene 2) stehen zentriert und unterstrichen wie in einem Handbuch
            boolean center = h.centered() || h.level() == 2;
            int widest = 0;
            for (int li = 0; li < lines.size(); li++) {
                FormattedCharSequence l = lines.get(li);
                widest = Math.max(widest, font.width(l));
                // Der Anker haengt an der ersten Zeile der Ueberschrift
                b.line(center ? centerX(font, l, WIDTH) : 0, l, color, 1f, LINE, null, li == 0 ? h.anchor() : null);
            }
            if (h.level() == 2 && !h.centered()) b.rule((WIDTH - widest) / 2, widest);
            if (big != null) {
                FormattedCharSequence g = inline(big, false, HEAD).getVisualOrderText();
                float gs = 3f;
                b.y += 2;
                b.line(Math.round((WIDTH - font.width(g) * gs) / 2), g, HEAD, gs, Math.round(LINE * gs));
            }
            b.y += 2;
        } else if (block instanceof Para p) {
            List<FormattedCharSequence> lines = font.split(inline(p.text(), false, BLACK), WIDTH);
            List<FormattedCharSequence> hover = hasLink(p.text()) ? font.split(inline(p.text(), false, BLACK, true), WIDTH) : null;
            if (b.afterForm) b.gap(5);
            b.afterForm = false;
            List<FormattedCharSequence> small = p.small() == null ? List.of() : smallLines(font, p.small());
            b.keepTogether(lines.size() * LINE + small.size() * SMALL_LINE); // ein Absatz bleibt auf einer Seite, wenn er passt
            int start = b.cur.size();
            for (int li = 0; li < lines.size(); li++) {
                FormattedCharSequence l = lines.get(li);
                b.line(p.centered() ? centerX(font, l, WIDTH) : 0, l, BLACK, 1f, LINE,
                        hover != null && li < hover.size() ? hover.get(li) : null, null);
            }
            for (FormattedCharSequence l : small) b.line(6, l, SUB, SMALL, SMALL_LINE);
            b.y += 3;
            // Ein Absatz, der mit ":" endet ("Example:"), bleibt mit dem Folgenden zusammen
            if (p.text().strip().endsWith(":") && start < b.cur.size()) b.headStart = start;
            b.word = p.text().split(" ")[0];
        } else if (block instanceof Bullet bl) {
            List<FormattedCharSequence> lines = font.split(inline(bl.text(), false, BLACK), WIDTH - 8);
            List<FormattedCharSequence> hover = hasLink(bl.text()) ? font.split(inline(bl.text(), false, BLACK, true), WIDTH - 8) : null;
            b.keepTogether(lines.size() * LINE);
            for (int i = 0; i < lines.size(); i++) {
                if (i == 0) b.cur.add(new Drawn(0, Math.min(b.y, HEIGHT - LINE), Component.literal("•").getVisualOrderText(), BLACK, 1f, 0));
                b.line(8, lines.get(i), BLACK, 1f, LINE, hover != null && i < hover.size() ? hover.get(i) : null, null);
            }
            b.y += 1;
            b.afterForm = true;
        } else if (block instanceof Group g) {
            // Wortkopf und Gruppenname bleiben bei der ersten Form
            int head = b.headStart >= 0 ? b.headStart : b.cur.size();
            b.headStart = head;
            if (b.y + 2 * LINE + 2 > HEIGHT) {
                b.keepTogether(2 * LINE + 2);
                head = 0;
            }
            if (b.cur.isEmpty()) continued(b);
            b.gap(2);
            b.line(0, inline("*" + g.text() + "*", false, SUB).getVisualOrderText(), SUB, 1f, LINE);
            b.headStart = Math.min(head, b.cur.size() - 1);
        } else if (block instanceof Form f) {
            FormattedCharSequence form = inline(f.form(), false, BLACK).getVisualOrderText();
            FormattedCharSequence parse = inline(f.parse(), false, SUB).getVisualOrderText();
            int fw = font.width(form), pw = f.parse().isEmpty() ? 0 : font.width(parse);
            boolean two = pw > 0 && 6 + fw + 6 + pw > WIDTH;
            List<FormattedCharSequence> means = f.meaning().isEmpty() ? List.of() : smallLines(font, f.meaning());
            int need = (two ? 2 * LINE : LINE) + means.size() * SMALL_LINE;
            if (b.y + need > HEIGHT) {
                b.keepTogether(need);
                if (b.cur.isEmpty()) continued(b);
            }
            b.headStart = -1;
            b.afterForm = true;
            int row = b.y;
            b.line(6, form, BLACK, 1f, LINE);
            if (pw > 0) b.cur.add(new Drawn(WIDTH - pw, two ? b.y : row, parse, SUB, 1f, 0));
            if (two) b.y += LINE;
            for (FormattedCharSequence l : means) b.line(12, l, SUB, SMALL, SMALL_LINE);
        } else if (block instanceof Table t) {
            placeTable(b, t);
        } else if (block instanceof Picture pic) {
            placePicture(b, pic);
        }
    }

    private static final float SMALL = 0.75f;
    private static final int SMALL_LINE = 7;

    /** Zeilen in der kleinen Schrift, eingerueckt. */
    private static List<FormattedCharSequence> smallLines(Font font, String text) {
        return font.split(inline(text, false, SUB), (int) ((WIDTH - 12) / SMALL));
    }

    /** Oben auf der Folgeseite: zu welchem Wort die Formen gehoeren. */
    private static void continued(Builder b) {
        b.line(0, inline(b.word + " *(continued)*", false, HEAD).getVisualOrderText(), HEAD, 1f, LINE);
    }

    /** Groesse einer Bilddatei aus dem PNG-Kopf, oder null, wenn es sie nicht gibt. */
    static int[] pngSize(String name) {
        try (InputStream in = BookText.class.getResourceAsStream("/assets/scribery/textures/gui/book/" + name + ".png")) {
            if (in == null) return null;
            byte[] h = in.readNBytes(24);
            if (h.length < 24) return null;
            return new int[] { java.nio.ByteBuffer.wrap(h, 16, 4).getInt(), java.nio.ByteBuffer.wrap(h, 20, 4).getInt() };
        } catch (IOException e) {
            return null;
        }
    }

    /** Ein Bild in Seitenbreite (hoechstens halbe Texturbreite, die Bilder sind doppelt aufgeloest) mit Unterschrift darunter. */
    private static void placePicture(Builder b, Picture pic) {
        int[] size = pngSize(pic.name());
        if (size == null) {
            place(b, new Para("[missing picture: " + pic.name() + "]", false, null), false);
            return;
        }
        int w = Math.min(WIDTH, Math.max(1, size[0] / 2));
        int h = Math.max(1, Math.round(w * (float) size[1] / size[0]));
        List<FormattedCharSequence> cap = b.font.split(inline(pic.caption(), false, SUB).copy().withStyle(s -> s.withItalic(true)), WIDTH);
        b.keepTogether(h + 2 + cap.size() * LINE + 4);
        b.need(h);
        b.cur.add(new Drawn((WIDTH - w) / 2, b.y, null, 0, 1f, 0, null, null, new Image(pic.name(), w, h, size[0], size[1])));
        b.y += h + 2;
        for (FormattedCharSequence l : cap) b.line(centerX(b.font, l, WIDTH), l, SUB, 1f, LINE);
        b.y += 4;
    }

    private static void placeTable(Builder b, Table t) {
        Font font = b.font;
        b.headStart = -1;
        int cols = 0;
        for (List<String> r : t.rows()) cols = Math.max(cols, r.size());
        int[] w = new int[cols];
        for (int ri = 0; ri < t.rows().size(); ri++) {
            List<String> r = t.rows().get(ri);
            for (int c = 0; c < r.size(); c++) {
                w[c] = Math.max(w[c], font.width(inline(r.get(c), ri == 0, BLACK)));
            }
        }
        int gap = 6, total = gap * (cols - 1);
        for (int x : w) total += x;
        float scale = total <= WIDTH ? 1f : Math.max(0.6f, (float) WIDTH / total);
        int rowH = Math.max(7, (int) Math.ceil(LINE * scale));
        b.gap(2);
        for (int ri = 0; ri < t.rows().size(); ri++) {
            boolean header = ri == 0;
            // Auf einer neuen Seite die Kopfzeile wiederholen
            if (!header && b.y + rowH > HEIGHT && !b.cur.isEmpty()) {
                b.newPage();
                placeRow(b, t.rows().get(0), w, gap, scale, rowH, true);
                b.rule(0, WIDTH);
            }
            placeRow(b, t.rows().get(ri), w, gap, scale, rowH, header);
            if (header) b.rule(0, WIDTH);
        }
        b.y += 3;
    }

    private static void placeRow(Builder b, List<String> cells, int[] w, int gap, float scale, int rowH, boolean header) {
        b.need(rowH);
        int x = 0;
        for (int c = 0; c < cells.size(); c++) {
            FormattedCharSequence seq = inline(cells.get(c), header, header ? HEAD : BLACK).getVisualOrderText();
            FormattedCharSequence hover = hasLink(cells.get(c)) ? inline(cells.get(c), header, header ? HEAD : BLACK, true).getVisualOrderText() : null;
            b.cur.add(new Drawn(Math.round(x * scale), b.y, seq, header ? HEAD : BLACK, scale, 0, hover, null));
            x += w[c] + gap;
        }
        b.y += rowH;
    }
}
