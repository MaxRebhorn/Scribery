package de.scribery.core;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.Test;

import de.scribery.core.TileSession.Tile;
import de.scribery.core.TileSession.Word;

/** Der gemeinsame Stand zweier Spieler muss sich verlustfrei sichern und auf einer frischen Sitzung wiederherstellen lassen. */
class SharedStateTest {
    private static final List<Word> WORDS = List.of(
            new Word("Ἐν", "EN", List.of("in"), List.of("into", "through", "under"), 2),
            new Word("ἀρχῇ", "ARCHĒ", List.of("beginning"), List.of("beginnings", "ruler", "end"), 1),
            new Word("ἦν", "ĒN", List.of("was"), List.of("is", "were", "being"), 0));

    private static TileSession fresh() {
        return new TileSession(WORDS, TileSession.pagesOf(WORDS.size(), 2), 5, 7L);
    }

    private static void put(TileSession s, String face, int slot) {
        s.reveal(slot);
        for (Tile t : s.tiles()) {
            if (!t.used() && t.slot() < 0 && t.face().equals(face)) {
                assertTrue(s.place(t.id(), slot));
                return;
            }
        }
        fail(face);
    }

    @Test
    void tileSessionRoundTrips() {
        TileSession a = fresh();
        put(a, "in", 0);
        a.reveal(1);
        a.setTyped(1, "wrong");
        assertNull(a.write().refusal());          // Wort 0 stimmt, Wort 1 verwischt
        a.reveal(1);

        TileSession b = fresh();
        assertTrue(b.load(a.save()));
        assertEquals(a.save(), b.save());
        assertTrue(b.isDone(0));
        assertEquals("in", b.written(0));
        assertEquals("wrong", b.smudged(1));
        assertEquals(a.ink(), b.ink());
        assertEquals(a.tablets(), b.tablets());
        assertTrue(b.tiles().stream().anyMatch(t -> t.face().equals("in") && t.used()));
    }

    @Test
    void tileSessionKeepsPlacedTilesAndNextPage() {
        TileSession a = fresh();
        put(a, "in", 0);
        a.reveal(1);
        put(a, "beginning", 1);
        TileSession b = fresh();
        assertTrue(b.load(a.save()));
        assertEquals("in", b.tileInSlot(0).face());
        assertEquals("beginning", b.tileInSlot(1).face());

        assertNull(a.write().refusal());
        assertTrue(a.finishPage());
        TileSession c = fresh();
        assertTrue(c.load(a.save()));
        assertEquals(1, c.pageIndex());
        assertEquals(a.save(), c.save());
    }

    @Test
    void tileSessionRejectsWhatDoesNotFit() {
        TileSession a = fresh();
        put(a, "in", 0);
        String before = a.save();
        assertFalse(a.load("garbage"));
        assertFalse(a.load(before.replace("T1", "T9")));
        assertEquals(before, a.save());
        // Ein Stand eines anderen Fragments (andere Blattgroesse) wird abgelehnt
        TileSession other = new TileSession(WORDS, TileSession.pagesOf(WORDS.size(), 3), 5, 7L);
        assertFalse(other.load(before));
    }

    @Test
    void paperLaidByTheOtherPlayerCountsAgainstTheOwnStock() {
        List<PressWord> words = List.of(PressWord.of("Ἐν", false), PressWord.of("ἀρχῇ", null));
        PressSession a = new PressSession(words, 16, 1, 4, 4, 8, 24, new Random(1));
        PressSession b = new PressSession(words, 16, 1, 4, 4, 8, 24, new Random(2));
        a.setPaperStock(10);
        b.setPaperStock(10);
        String empty = a.saveShared();
        assertTrue(a.layPaper());

        assertTrue(b.loadShared(a.saveShared()));
        assertEquals(9, b.paperStock());          // zieht B den Hebel, meldet B dieses Blatt
        assertTrue(b.loadShared(a.saveShared()));
        assertEquals(9, b.paperStock());          // derselbe Stand zaehlt nicht doppelt
        assertTrue(b.loadShared(empty));
        assertEquals(10, b.paperStock());         // Blatt wieder weg: zurueck im Vorrat
    }

    @Test
    void pressSessionRoundTripsTheSheet() {
        List<PressWord> words = List.of(PressWord.of("Ἐν", false), PressWord.of("ἀρχῇ", null));
        PressSession a = new PressSession(words, 16, 1, 4, 4, 8, 24, new Random(1));
        // "ARCHĒ" setzen
        String letters = "ARCHĒ";
        int start = 3;   // "EN" ist vorgedruckt (3 Slots mit Leerstelle)
        for (int i = 0; i < letters.length(); i++) {
            char c = letters.charAt(i);
            if (!a.takeFromCase(c)) fail("keine Letter " + c);
            assertTrue(a.place(start + i, c));
        }
        assertTrue(a.dipRoller());
        a.inkSlot(start);

        PressSession b = new PressSession(words, 16, 1, 4, 4, 8, 24, new Random(2));
        assertTrue(b.loadShared(a.saveShared()));
        assertEquals(a.formeString(), b.formeString());
        assertEquals(a.inkLevel(start), b.inkLevel(start));
        assertEquals(a.saveShared(), b.saveShared());
        assertEquals(3, b.stock('A'), "das A liegt jetzt in der Setzform, nicht mehr im Kasten");
        assertEquals(8, b.ink());
        assertFalse(b.loadShared("garbage"));
    }

    @Test
    void pressSessionRejectsForeignLettersAndBadInk() {
        List<PressWord> words = List.of(PressWord.of("Ἐν", false), PressWord.of("ἀρχῇ", null));
        PressSession a = new PressSession(words, 16, 1, 4, 4, 8, 24, new Random(1));
        PressSession b = new PressSession(words, 16, 1, 4, 4, 8, 24, new Random(2));
        String good = a.saveShared();
        String[] f = good.split(String.valueOf(Snap.FIELD), -1);
        String before = b.saveShared();

        String[] foreign = f.clone();
        foreign[2] = foreign[2].substring(0, 3) + "q" + foreign[2].substring(4);
        assertFalse(b.loadShared(String.join(String.valueOf(Snap.FIELD), foreign)), "q ist keine Letter");

        String[] badInk = f.clone();
        badInk[3] = badInk[3].replaceFirst("^-?\\d+", "-7");
        assertFalse(b.loadShared(String.join(String.valueOf(Snap.FIELD), badInk)), "negative Tinte");
        assertEquals(before, b.saveShared());
        assertEquals(4, b.stock('A'));

        assertTrue(a.layPaper());
        b.setPaperStock(0);
        assertTrue(b.loadShared(a.saveShared()));
        assertEquals(0, b.paperStock(), "der Vorrat faellt nie unter 0");
    }

    @Test
    void pressStockFollowsTheOtherPlayersForme() {
        List<PressWord> words = List.of(PressWord.of("Ἐν", false), PressWord.of("ἀρχῇ", null));
        PressSession a = new PressSession(words, 16, 1, 4, 4, 8, 24, new Random(1));
        PressSession b = new PressSession(words, 16, 1, 4, 4, 8, 24, new Random(2));
        int slot = 3;   // erster offener Slot nach dem vorgedruckten "EN"
        assertTrue(a.takeFromCase('A'));
        assertTrue(a.place(slot, 'A'));

        assertTrue(b.loadShared(a.saveShared()));
        assertEquals(3, b.stock('A'));
        assertTrue(b.loadShared(a.saveShared()));
        assertEquals(3, b.stock('A'), "derselbe Stand zaehlt nicht doppelt");
        assertEquals(a.stock('A'), b.stock('A'));

        a.returnToCase(a.pickUp(slot));
        assertTrue(b.loadShared(a.saveShared()));
        assertEquals(4, b.stock('A'), "herausgenommen: zurueck im Kasten");
        assertEquals(a.stock('A'), b.stock('A'));

        int before = b.stock('A');
        assertFalse(b.loadShared("garbage"));
        assertEquals(before, b.stock('A'), "ein abgelehnter Stand aendert den Vorrat nicht");
    }
}
