package de.scribery.core;

import java.util.ArrayList;
import java.util.List;

/**
 * Kleine Hilfen, um den Arbeitsstand einer Station als Text zu verpacken, damit zwei Spieler am selben Tisch ihn
 * austauschen koennen. Felder trennt U+001F, Listeneintraege U+001E; ein fehlender Text steht als U+0002.
 */
final class Snap {
    static final char FIELD = '\u001F', ITEM = '\u001E';
    private static final String NULL = "\u0002";

    private Snap() {}

    /** Steuerzeichen raus, damit der Text die Trenner nicht stoeren kann. */
    static String clean(String s) {
        if (s == null) return NULL;
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            sb.append(c < 0x20 ? ' ' : c);
        }
        return sb.toString();
    }

    static String unclean(String s) {
        return NULL.equals(s) ? null : s;
    }

    static String list(List<String> items) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < items.size(); i++) {
            if (i > 0) sb.append(ITEM);
            sb.append(clean(items.get(i)));
        }
        return sb.toString();
    }

    static List<String> unlist(String s) {
        List<String> out = new ArrayList<>();
        if (s.isEmpty()) return out;
        int from = 0;
        while (true) {
            int at = s.indexOf(ITEM, from);
            out.add(unclean(at < 0 ? s.substring(from) : s.substring(from, at)));
            if (at < 0) break;
            from = at + 1;
        }
        return out;
    }

    static String bools(boolean[] b) {
        StringBuilder sb = new StringBuilder();
        for (boolean x : b) sb.append(x ? '1' : '0');
        return sb.toString();
    }

    static String ints(int[] a) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < a.length; i++) {
            if (i > 0) sb.append(',');
            sb.append(a[i]);
        }
        return sb.toString();
    }

    static int[] unints(String s) {
        if (s.isEmpty()) return new int[0];
        String[] p = s.split(",");
        int[] out = new int[p.length];
        for (int i = 0; i < p.length; i++) out[i] = Integer.parseInt(p[i]);
        return out;
    }

    static String[] fields(String s) {
        return s.split(String.valueOf(FIELD), -1);
    }
}
