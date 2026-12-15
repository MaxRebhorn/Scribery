package de.scribery.core;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class RewardLedgerTest {
    @Test
    void marksAndCountsWords() {
        assertEquals(5, RewardLedger.fresh(null, 0, 5));
        assertEquals("00111", RewardLedger.mark(null, 2, 3));
        assertEquals(2, RewardLedger.fresh("00111", 0, 5));
        assertEquals(2, RewardLedger.fresh("00111", 3, 4), "Wort 5 und 6 fehlen im Ledger und sind neu");
    }

    @Test
    void markingTwiceChangesNothing() {
        String once = RewardLedger.mark(null, 0, 8);
        assertEquals(once, RewardLedger.mark(once, 0, 8));
        assertEquals(0, RewardLedger.fresh(once, 0, 8), "dieselbe Seite zahlt kein zweites Mal");
    }

    @Test
    void marksKeepEarlierWords() {
        assertEquals("110011", RewardLedger.mark(RewardLedger.mark(null, 0, 2), 4, 2));
        assertEquals("11", RewardLedger.mark("11", 0, 1));
    }
}
