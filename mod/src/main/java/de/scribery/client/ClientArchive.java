package de.scribery.client;

import de.scribery.ArchiveData;
import de.scribery.core.ArchiveProgress;

/**
 * Die Sammlung des Spielers im Manuscript Archive, wie der Server sie zuletzt geschickt hat. Der Client zeigt sie nur an;
 * eingetragen wird auf dem Server (ArchiveService). {@link #version()} zaehlt hoch, wenn sich etwas geaendert hat.
 */
public final class ClientArchive {
    private static ArchiveData data = ArchiveData.EMPTY;
    private static int version;
    private static java.util.Map<String, Integer> stored = java.util.Map.of();

    private ClientArchive() {}

    public static void set(ArchiveData fresh, java.util.List<String> storedIds) {
        data = fresh;
        java.util.Map<String, Integer> counts = new java.util.HashMap<>();
        for (String id : storedIds) counts.merge(id, 1, Integer::sum);
        stored = counts;
        version++;
    }

    public static ArchiveProgress get(String manuscriptId) {
        return data.get(manuscriptId);
    }

    /** Wie oft dieses Manuskript als Item im Archiv liegt (herausnehmbar). */
    public static int stored(String manuscriptId) {
        return stored.getOrDefault(manuscriptId, 0);
    }

    public static ArchiveData data() {
        return data;
    }

    /** Aendert sich bei jedem neuen Stand, damit der Screen seine Zwischenspeicher neu aufbaut. */
    public static int version() {
        return version;
    }
}
