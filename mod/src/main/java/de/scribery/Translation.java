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

    /** Wo die Seite im Manuskript beginnt: alle Woerter der Seiten davor. */
    static int firstWord(int fragment, int page) {
        int first = 0;
        for (int p = 0; p < page; p++) first += PageText.words(pageLines(fragment, p)).size();
        return first;
    }

    /** Stehen auf dem Bogen genau die Woerter seiner Seite? */
    static boolean matchesPage(SheetData sheet) {
        return PageText.sameWords(sheet.lines(), pageLines(sheet.fragment(), sheet.page()));
    }

    /** Der Bogen stimmt, und jedes seiner Woerter hat an seiner Stelle eine erlaubte Glosse (wie am Tisch). */
    static boolean isCorrect(SheetData sheet, List<String> english) {
        if (!matchesPage(sheet)) return false;
        var fragment = Manuscripts.at(sheet.fragment());
        List<String> latin = PageText.words(sheet.lines());
        if (latin.size() != english.size()) return false;
        int first = firstWord(sheet.fragment(), sheet.page());
        for (int i = 0; i < english.size(); i++) {
            if (!fragment.tileWords().get(first + i).accepts(english.get(i))) return false;
        }
        return true;
    }
}
