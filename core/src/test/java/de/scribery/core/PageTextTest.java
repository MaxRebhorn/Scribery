package de.scribery.core;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;

import org.junit.jupiter.api.Test;

class PageTextTest {
    private static final List<String> LATIN = List.of("EN", "ARCHĒ", "ĒN", "HO", "LOGOS");

    private static List<String> page(int page) {
        return PageText.lines(LATIN, page, 16, 1, 3);
    }

    @Test
    void splitsIntoPagesLikeThePress() {
        assertEquals(List.of("EN ARCHĒ ĒN"), page(0));
        assertEquals(List.of("HO LOGOS"), page(1));
        assertEquals(List.of(), page(2));
        assertEquals(List.of(), page(-1));
        assertEquals(List.of(), page(Integer.MAX_VALUE));
    }

    @Test
    void onlyTheSameWordsInTheSameOrderCount() {
        assertTrue(PageText.sameWords(List.of("EN ARCHĒ", "ĒN"), page(0)));       // anderer Umbruch
        assertFalse(PageText.sameWords(List.of("EN ARCHĒ"), page(0)));            // eins fehlt
        assertFalse(PageText.sameWords(List.of("ARCHĒ EN ĒN"), page(0)));         // vertauscht
        assertFalse(PageText.sameWords(List.of("HO LOGOS"), page(0)));            // anderer Bogen
        assertFalse(PageText.sameWords(List.of(), page(2)));                      // Bogen gibt es nicht
    }
}
