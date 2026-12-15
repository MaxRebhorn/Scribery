package de.scribery.core;

import java.util.ArrayList;
import java.util.List;

/**
 * Gestitchte Texte: aufeinanderfolgende Manuskripte, die wie ein einziges gelesen werden. Ein Stitch ist durch Start und
 * Anzahl bestimmt und bekommt daraus einen festen Index; es gibt kein Verzeichnis, Boegen bleiben also immer gueltig.
 */
public final class Stitch {
    /** Ab diesem Index liegen Stitches (die Ostraka darunter beginnen bei 100000). */
    public static final int BASE = 200_000;
    public static final int MAX_PARTS = 4;

    private Stitch() {}

    public static boolean isStitch(int index) {
        return index >= BASE;
    }

    /** Index des Stitches aus {@code count} Teilen ab Listenposition {@code start}, oder -1, wenn das keiner sein kann. */
    public static int encode(int start, int count, int total) {
        if (count < 2 || count > MAX_PARTS || start < 0 || start + count > total) return -1;
        return BASE + start * MAX_PARTS + (count - 1);
    }

    /** {Start, Anzahl} eines Stitch-Index. */
    public static int[] decode(int index) {
        int n = index - BASE;
        return new int[] {n / MAX_PARTS, n % MAX_PARTS + 1};
    }

    /** Ein Stueck eines Bogens, das aus einem Teil des Stitches stammt. */
    public record Slice(int part, int firstWord, int words) {}

    /** Teilt die Woerter {@code [first, first+count)} des zusammengesetzten Textes auf die Teile auf; leere Stuecke fehlen. */
    public static List<Slice> split(int[] partWordCounts, int first, int count) {
        List<Slice> out = new ArrayList<>();
        int offset = 0, end = first + count;
        for (int part = 0; part < partWordCounts.length; part++) {
            int from = Math.max(first, offset), to = Math.min(end, offset + partWordCounts[part]);
            if (to > from) out.add(new Slice(part, from - offset, to - from));
            offset += partWordCounts[part];
        }
        return out;
    }
}
