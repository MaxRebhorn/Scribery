package de.scribery.core;

/**
 * Merkt sich, fuer welche Woerter eines Textes schon XP gezahlt wurden: eine Zeichenkette aus '0' und '1', ein Zeichen je
 * Wort. Sie waechst nach Bedarf; fehlende Zeichen gelten als nicht belohnt.
 */
public final class RewardLedger {
    private RewardLedger() {}

    /** Wie viele Woerter in {@code [first, first+count)} noch nicht belohnt sind. {@code bits} darf null sein. */
    public static int fresh(String bits, int first, int count) {
        int n = 0;
        for (int i = first; i < first + count; i++) {
            if (bits == null || i >= bits.length() || bits.charAt(i) != '1') n++;
        }
        return n;
    }

    /** Das Ledger, in dem {@code [first, first+count)} als belohnt gilt. */
    public static String mark(String bits, int first, int count) {
        StringBuilder sb = new StringBuilder(bits == null ? "" : bits);
        while (sb.length() < first + count) sb.append('0');
        for (int i = first; i < first + count; i++) sb.setCharAt(i, '1');
        return sb.toString();
    }
}
