package de.scribery.core;

/**
 * Was sich ein Spieler zu einem Manuskript merkt: wann er das Fragment zuletzt bei sich trug, oder {@link #FILED}, wenn er
 * es in ein Archiv eingetragen hat. Ein Fragment, das zu lange nirgends getragen und nie eingetragen wurde (z. B. in
 * einer Kiste vergessen), gilt wieder als fehlend und kann erneut gefunden werden.
 */
public final class FindMemory {
    /** Eingetragen: gilt fuer immer als gefunden. */
    public static final long FILED = -1L;
    /** Die Uhr wird hoechstens einmal pro Minute (Spielzeit) neu gestellt, damit nicht jeder Tick gespeichert wird. */
    public static final long TOUCH_STEP = 1200L;
    public static final long TICKS_PER_DAY = 24000L;

    private FindMemory() {}

    /** Muss {@code seen} (null = nie gesehen) auf {@code now} gestellt werden? */
    public static boolean needsTouch(Long seen, long now) {
        return seen == null || (seen != FILED && now - seen >= TOUCH_STEP);
    }

    /** Gilt das Manuskript als gefunden? {@code expiryDays} 0 = verfaellt nie. */
    public static boolean owns(Long seen, long now, int expiryDays) {
        if (seen == null) return false;
        if (seen == FILED || expiryDays <= 0) return true;
        return now - seen < expiryDays * TICKS_PER_DAY;
    }
}
