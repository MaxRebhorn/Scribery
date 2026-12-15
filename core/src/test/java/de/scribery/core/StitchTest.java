package de.scribery.core;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

class StitchTest {
    @Test
    void encodeAndDecodeRoundTrip() {
        int index = Stitch.encode(3, 2, 100);
        assertTrue(Stitch.isStitch(index));
        assertArrayEquals(new int[] {3, 2}, Stitch.decode(index));
        assertTrue(Stitch.encode(0, 4, 4) >= Stitch.BASE, "vier Teile am Ende der Liste");
    }

    @Test
    void refusesWhatIsNotAStitch() {
        assertEquals(-1, Stitch.encode(0, 1, 10), "ein Teil ist kein Stitch");
        assertEquals(-1, Stitch.encode(0, 5, 10), "mehr als vier");
        assertEquals(-1, Stitch.encode(98, 3, 100), "ragt ueber die Liste");
        assertEquals(-1, Stitch.encode(-1, 2, 10), "negativer Start");
        assertFalse(Stitch.isStitch(Stitch.BASE - 1));
    }

    @Test
    void everyStitchHasItsOwnIndex() {
        Set<Integer> seen = new HashSet<>();
        for (int start = 0; start <= 50; start++)
            for (int count = 2; count <= Stitch.MAX_PARTS; count++)
                assertTrue(seen.add(Stitch.encode(start, count, 100)), start + "/" + count);
    }

    @Test
    void aPageThatCrossesATextBorderSplitsByWords() {
        assertEquals(List.of(new Stitch.Slice(0, 8, 2), new Stitch.Slice(1, 0, 3)), Stitch.split(new int[] {10, 6}, 8, 5));
        assertEquals(List.of(new Stitch.Slice(0, 0, 10)), Stitch.split(new int[] {10, 6}, 0, 10));
        assertEquals(List.of(new Stitch.Slice(1, 2, 4)), Stitch.split(new int[] {10, 6}, 12, 4));
    }

    @Test
    void sliceWordsAddUpToThePage() {
        int total = Stitch.split(new int[] {5, 7, 3}, 3, 11).stream().mapToInt(Stitch.Slice::words).sum();
        assertEquals(11, total);
    }
}
