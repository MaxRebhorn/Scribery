package de.scribery.core;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;

import org.junit.jupiter.api.Test;

class WordLookupTest {
    private static WordLookup lookup() {
        WordLookup w = new WordLookup();
        w.addText("πόθεν", List.of("whence"));
        w.addText("Πόθεν;", List.of("from where"));
        w.addText("πόθεν", List.of("whence"));
        w.addText("ὑμῖν", List.of("to you"));
        w.addText("ὁ", List.of("the"));
        w.addText("ὁ", List.of("the"));
        w.addText("ὅ", List.of("which"));
        w.addText("ἄγγελος", List.of("angel"));
        w.addText("Πέτρος", List.of("Peter"));
        return w;
    }

    @Test
    void lexiconMeaningComesFirst() {
        WordLookup w = lookup();
        w.addHeadword("πόθεν", List.of("whence?"));   // Lexikon schreibt den Akzent als Oxia
        assertEquals(1, w.find("pothen").size());
        assertEquals("whence?", w.find("pothen").get(0).meanings().get(0));
    }

    @Test
    void findsLatinSpellingAndCollectsMeanings() {
        var found = lookup().find(" Pothen ");
        assertEquals(1, found.size());
        assertEquals("πόθεν", found.get(0).greek());
        assertEquals(List.of("whence", "from where"), found.get(0).meanings());
        assertEquals("Ah, πόθεν, pothen! That means \"whence\", also \"from where\".", WordLookup.say(found, ScribeLines.OPENERS.get(0)));
    }

    @Test
    void forgivesForgottenBreathingYAndNg() {
        assertEquals("ὑμῖν", lookup().find("humin").get(0).greek());
        assertEquals("ὑμῖν", lookup().find("umin").get(0).greek());
        assertEquals("ὑμῖν", lookup().find("hymin").get(0).greek());
        assertEquals("ἄγγελος", lookup().find("angelos").get(0).greek());
        assertEquals("πόθεν", lookup().find("πόθεν").get(0).greek());
    }

    @Test
    void listsBothFormsThatLookAlikeAndNamesTheStone() {
        assertEquals(List.of("ὁ", "ὅ"), lookup().find("ho").stream().map(WordLookup.Entry::greek).toList());
        assertEquals(List.of("Peter", "stone, rock"), lookup().find("petros").get(0).meanings());
        assertTrue(lookup().find("qwert").isEmpty());
        assertTrue(lookup().find("").isEmpty());
    }

    @Test
    void oneSlipGetsASuggestionButNoAnswer() {
        WordLookup w = lookup();
        for (String wrong : new String[] {"pothne", "pothe", "pothenn", "pothan"}) {
            assertTrue(w.find(wrong).isEmpty(), wrong);
            assertEquals("pothen", w.suggest(wrong), wrong);
        }
        assertNull(w.suggest("pothen"));
        assertNull(w.suggest("pxtxen"));
        assertNull(w.suggest("po"));
    }

    @Test
    void namesStayCapitalAndASecondAccentDoesNotMakeANewWord() {
        WordLookup w = lookup();
        w.addText("πνεῦμα", List.of("spirit"));
        w.addText("πνεῦμά", List.of("spirit"));
        assertEquals(1, w.find("pneuma").size());
        assertEquals("Πέτρος", w.find("petros").get(0).greek());
    }
}
