package de.scribery.core;

import java.util.ArrayList;
import java.util.List;

/**
 * Was auf einem Bogen eines Manuskripts stehen muss. Der Server rechnet das selbst aus, statt dem Client zu glauben; die
 * Teilung in Zeilen und Boegen ist dieselbe wie in der Presse ({@link PressSession}).
 */
public final class PageText {
    private PageText() {}

    /** Die Zeilen (lateinische Umschrift) des Bogens {@code page}; leer, wenn es diesen Bogen nicht gibt. */
    public static List<String> lines(List<String> latin, int page, int lineSlots, int rows, int maxWords) {
        List<List<Integer>> all = LineBreaker.breakLines(latin.stream().map(String::length).toList(), lineSlots, maxWords);
        List<String> out = new ArrayList<>();
        if (page < 0 || page > all.size() / rows) return out;
        for (int i = page * rows; i < Math.min(all.size(), (page + 1) * rows); i++) {
            out.add(String.join(" ", all.get(i).stream().map(latin::get).toList()));
        }
        return out;
    }

    /** Die Woerter aller Zeilen in Reihenfolge. */
    public static List<String> words(List<String> lines) {
        List<String> out = new ArrayList<>();
        for (String line : lines) for (String w : line.split(" ")) if (!w.isBlank()) out.add(w);
        return out;
    }

    /** Dieselben Woerter in derselben Reihenfolge, gleich wie die Zeilen umbrochen sind; ein leerer Bogen passt nie. */
    public static boolean sameWords(List<String> sheetLines, List<String> pageLines) {
        List<String> expected = words(pageLines);
        return !expected.isEmpty() && words(sheetLines).equals(expected);
    }
}
