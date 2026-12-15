package de.scribery.core;

/** Wie viel XP eine fertige Seite gibt. 100 % ist der XP-Bedarf fuer den naechsten Level des Spielers. */
public final class XpRules {
    private XpRules() {}

    /** Druck (Griechisch zu Latein), Tisch (gedruckter Bogen uebersetzen), direkt (vom Fragment uebersetzen). */
    public enum Stage { PRESS, DESK, DIRECT }

    /** Anteil eines Levels fuer eine volle, neue Seite; direkt gibt 10 % mehr je von Hand getipptem Wort. */
    public static double percent(Stage stage, int typedWords) {
        return switch (stage) {
            case PRESS, DESK -> 0.5;
            case DIRECT -> 1.5 + 0.1 * Math.max(0, typedWords);
        };
    }

    /** XP fuer eine Seite: der Anteil gilt fuer die neuen Woerter der Seite; schon belohnte Woerter zaehlen nicht. */
    public static int xp(int levelNeed, double percent, int freshWords, int pageWords) {
        if (levelNeed <= 0 || freshWords <= 0 || pageWords <= 0) return 0;
        return (int) Math.round(levelNeed * percent * freshWords / pageWords);
    }

    /** Der Client meldet, wie viele Woerter er getippt hat; mehr als auf der Seite stehen koennen es nicht sein. */
    public static int clampTyped(int typed, int pageWords) {
        return Math.max(0, Math.min(typed, pageWords));
    }
}
