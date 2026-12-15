package de.scribery.core;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class XpRulesTest {
    @Test
    void percentPerStage() {
        assertEquals(0.5, XpRules.percent(XpRules.Stage.PRESS, 0), 1e-9);
        assertEquals(0.5, XpRules.percent(XpRules.Stage.DESK, 9), 1e-9, "Tippen zaehlt nur direkt");
        assertEquals(1.5, XpRules.percent(XpRules.Stage.DIRECT, 0), 1e-9);
        assertEquals(2.0, XpRules.percent(XpRules.Stage.DIRECT, 5), 1e-9);
        assertEquals(1.5, XpRules.percent(XpRules.Stage.DIRECT, -3), 1e-9);
    }

    @Test
    void xpScalesWithNewWordsAndRounds() {
        assertEquals(50, XpRules.xp(100, 0.5, 10, 10));
        assertEquals(25, XpRules.xp(100, 0.5, 5, 10));
        assertEquals(4, XpRules.xp(7, 0.5, 10, 10));
        assertEquals(0, XpRules.xp(100, 1.5, 0, 10));
        assertEquals(0, XpRules.xp(100, 1.5, 3, 0));
        assertEquals(0, XpRules.xp(0, 1.5, 3, 10));
    }

    @Test
    void typedCountStaysOnThePage() {
        assertEquals(12, XpRules.clampTyped(99, 12));
        assertEquals(0, XpRules.clampTyped(-1, 12));
        assertEquals(4, XpRules.clampTyped(4, 12));
    }
}
