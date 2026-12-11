package de.scribery.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Funde in Erzaehlreihenfolge: Das Johannesevangelium ist in Abschnitte (Geschichten) geteilt. Die meisten Funde kommen aus
 * dem ersten Abschnitt, dem noch etwas fehlt; ist er vollstaendig, ist der naechste dran. Innerhalb des Abschnitts sind
 * fruehere Stuecke etwas wahrscheinlicher.
 */
public final class StoryOrder {
    /** Anteil der Funde, die aus dem laufenden Abschnitt kommen. */
    public static final double STORY_CHANCE = 0.75;

    /** Anfang jedes Abschnitts als Kapitel * 1000 + Vers. */
    private static final int[] STARTS = {
        1001, 1006, 1014, 1019, 1029, 1035, 1043, 2001, 2013, 3001, 3022, 4001, 4027, 4043, 5001, 5019, 5031,
        6001, 6016, 6022, 6041, 6060, 7001, 7025, 7045, 7053, 8012, 8031, 8048, 9001, 9013, 9035, 10001, 10022,
        11001, 11017, 11038, 11045, 12001, 12012, 12020, 12037, 13001, 13021, 13031, 14001, 14015, 15001, 15018,
        16005, 16016, 17001, 18001, 18012, 18028, 19001, 19017, 19028, 19038, 20001, 20011, 20019, 20024, 21001, 21015
    };

    private static final Pattern REF = Pattern.compile("(\\d+):(\\d+)");

    private StoryOrder() {}

    /** Nummer des Abschnitts zu einer Stellenangabe wie "John 1:21b" oder "John 1:19-20" (es zaehlt der erste Vers). */
    public static int storyOf(String ref) {
        Matcher m = REF.matcher(ref);
        if (!m.find()) return 0;
        int at = Integer.parseInt(m.group(1)) * 1000 + Integer.parseInt(m.group(2));
        int story = 0;
        while (story + 1 < STARTS.length && STARTS[story + 1] <= at) story++;
        return story;
    }

    /** Teilt die Manuskripte (in Textreihenfolge, {@code ids} und {@code refs} laufen gleich) in ihre Abschnitte. */
    public static List<List<String>> group(List<String> ids, List<String> refs) {
        List<List<String>> out = new ArrayList<>();
        for (int i = 0; i < STARTS.length; i++) out.add(new ArrayList<>());
        for (int i = 0; i < ids.size(); i++) out.get(storyOf(refs.get(i))).add(ids.get(i));
        out.removeIf(List::isEmpty);
        return out;
    }

    /**
     * Ein fehlendes Stueck aus dem ersten unvollstaendigen Abschnitt, oder null, wenn alles da ist. Das erste fehlende
     * wiegt doppelt so viel wie ein sehr spaetes, dazwischen faellt das Gewicht gleichmaessig.
     */
    public static String pick(List<List<String>> stories, Predicate<String> owned, Random random) {
        for (List<String> story : stories) {
            List<String> missing = story.stream().filter(owned.negate()).toList();
            int n = missing.size();
            if (n == 0) continue;
            double roll = random.nextDouble() * (1.5 * n + 0.5);   // Summe der Gewichte 1 + (n - i) / n
            for (int i = 0; i < n; i++) {
                roll -= 1 + (n - i) / (double) n;
                if (roll < 0) return missing.get(i);
            }
            return missing.get(n - 1);
        }
        return null;
    }
}
