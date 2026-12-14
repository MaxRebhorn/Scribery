package de.scribery.core;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class FindMemoryTest {
    private static final long DAY = FindMemory.TICKS_PER_DAY;

    @Test
    void aForgottenFragmentExpires() {
        assertFalse(FindMemory.owns(null, 0, 3), "nie gesehen");
        assertTrue(FindMemory.owns(100L, 100 + 3 * DAY - 1, 3), "kurz vor Ablauf");
        assertFalse(FindMemory.owns(100L, 100 + 3 * DAY, 3), "abgelaufen: darf wieder fallen");
        assertTrue(FindMemory.owns(100L, 100 + 99 * DAY, 0), "0 Tage = verfaellt nie");
    }

    @Test
    void aFiledFragmentNeverExpires() {
        assertTrue(FindMemory.owns(FindMemory.FILED, 999 * DAY, 3));
        assertFalse(FindMemory.needsTouch(FindMemory.FILED, 999 * DAY), "Tragen macht Eingetragenes nicht wieder vorlaeufig");
    }

    @Test
    void carryingRefreshesTheClockAtMostOncePerMinute() {
        assertTrue(FindMemory.needsTouch(null, 5));
        assertFalse(FindMemory.needsTouch(1000L, 1000 + FindMemory.TOUCH_STEP - 1));
        assertTrue(FindMemory.needsTouch(1000L, 1000 + FindMemory.TOUCH_STEP));
    }
}
