package de.scribery;

import java.util.List;

import de.scribery.core.PageText;

/** Prueft auf dem Server, was der Client als gedruckt oder uebersetzt meldet: gegen den Text, den er selbst ausrechnet. */
final class Translation {
    private Translation() {}

    /** Die Zeilen, die auf diesem Bogen stehen muessen; leer, wenn es das Manuskript oder den Bogen nicht gibt. */
    static List<String> pageLines(int fragment, int page) {
        if (fragment < 0 || !Manuscripts.has(fragment)) return List.of();
        var layout = de.scribery.client.UiLayout.get();   // reines Java, auch auf dem Server
        return PageText.lines(Manuscripts.at(fragment).words().stream().map(w -> w.latin()).toList(), page,
                layout.lineSlots, layout.rows, layout.maxWordsPerLine);
    }

    /** Die Zeilen der Seiten {@code page} bis {@code page + pages - 1}; leer, wenn eine davon fehlt. */
    static List<String> pageLines(int fragment, int page, int pages) {
        List<String> out = new java.util.ArrayList<>();
        for (int p = page; p < page + pages; p++) {
            List<String> lines = pageLines(fragment, p);
            if (lines.isEmpty()) return List.of();
            out.addAll(lines);
        }
        return out;
    }

    /** Stehen auf dem Bogen genau die Woerter seiner Seiten? */
    static boolean matchesPage(SheetData sheet) {
        return PageText.sameWords(sheet.lines(), pageLines(sheet.fragment(), sheet.page(), sheet.pages()));
    }

    /** Ein (passender) Bogen mit mehreren Seiten als einzelne Bogen, eine Seite je Bogen. */
    static List<SheetData> split(SheetData sheet) {
        if (sheet.pages() <= 1) return List.of(sheet);
        List<SheetData> out = new java.util.ArrayList<>();
        int word = 0;
        for (int p = sheet.page(); p <= sheet.lastPage(); p++) {
            List<String> lines = pageLines(sheet.fragment(), p);
            int n = PageText.words(lines).size();
            List<String> english = sheet.english().isEmpty() ? List.of()
                    : List.copyOf(sheet.english().subList(Math.min(word, sheet.english().size()), Math.min(word + n, sheet.english().size())));
            out.add(new SheetData(sheet.fragment(), p, lines, english));
            word += n;
        }
        return out;
    }

    /** Die Seiten ab {@code from} bis zum Ende des Bogens als eigener (gedruckter) Bogen; null, wenn nichts uebrig ist. */
    static SheetData rest(SheetData sheet, int from) {
        if (from > sheet.lastPage() || !sheet.english().isEmpty()) return null;
        int pages = sheet.lastPage() - from + 1;
        return new SheetData(sheet.fragment(), from, pageLines(sheet.fragment(), from, pages), List.of(), pages);
    }

    /** Der Bogen stimmt, und jedes seiner Woerter hat an seiner Stelle eine erlaubte Glosse (wie am Tisch). */
    static boolean isCorrect(SheetData sheet, List<String> english) {
        if (!matchesPage(sheet)) return false;
        var fragment = Manuscripts.at(sheet.fragment());
        List<String> latin = PageText.words(sheet.lines());
        if (latin.size() != english.size()) return false;
        // Wo die Seite im Manuskript beginnt: alle Woerter der Seiten davor
        int first = 0;
        for (int page = 0; page < sheet.page(); page++) first += PageText.words(pageLines(sheet.fragment(), page)).size();
        for (int i = 0; i < english.size(); i++) {
            if (!fragment.tileWords().get(first + i).accepts(english.get(i))) return false;
        }
        return true;
    }
}
