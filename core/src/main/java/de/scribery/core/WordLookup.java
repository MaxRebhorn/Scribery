package de.scribery.core;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Das Woerterbuch des Scribe Villagers: Der Spieler tippt ein Wort in lateinischer Schreibweise (oder griechisch) und
 * bekommt die griechische Form mit allen Bedeutungen, die in den Texten vorkommen.
 */
public final class WordLookup {
    /** So viele Bedeutungen nennt er hoechstens je Form. */
    public static final int MAX_MEANINGS = 5;

    /** Eine griechische Form mit ihren Bedeutungen, die haeufigste zuerst. */
    public record Entry(String greek, List<String> meanings) {}

    /** Was ein Name ausser dem Namen noch heisst, nach der englischen Namensform. */
    private static final Map<String, String> NAMES = Map.of(
            "peter", "stone, rock", "cephas", "stone, rock (Aramaic)", "thomas", "twin (Aramaic)", "didymus", "twin",
            "siloam", "sent", "christ", "anointed one", "messiah", "anointed one (Hebrew)",
            "golgotha", "place of a skull (Aramaic)", "jesus", "the Lord saves (Hebrew)", "rabbi", "my teacher (Hebrew)");

    private static final class Form {
        final String greek;
        final Map<String, String> shown = new LinkedHashMap<>();
        final Map<String, Integer> count = new LinkedHashMap<>();
        int total;
        /** Kam die Form auch klein vor? Sonst ist es ein Name und bleibt gross. */
        boolean lower;

        Form(String greek) {
            this.greek = greek;
        }
    }

    /** Suchschluessel ohne Laengenzeichen, darunter die Formen nach ihrer griechischen Schreibung. */
    private final Map<String, Map<String, Form>> byKey = new LinkedHashMap<>();

    /** So viel zaehlt die Bedeutung aus dem Lexikon: sie steht immer vorn. */
    private static final int HEADWORD_WEIGHT = 100_000;

    /** Eine Grundform mit den Bedeutungen aus dem Lexikon. */
    public void addHeadword(String greek, List<String> meanings) {
        Form f = add(greek, meanings);
        if (f == null) return;
        for (String m : meanings) f.count.merge(m.strip().toLowerCase(Locale.ROOT), HEADWORD_WEIGHT, Integer::sum);
    }

    /** Ein Vorkommen eines Wortes im Text mit den Bedeutungen, die dort gelten. */
    public void addText(String greek, List<String> meanings) {
        add(greek, meanings);
    }

    private Form add(String greek, List<String> meanings) {
        String form = clean(greek);
        String latin = Translit.word(form);
        if (latin.isEmpty() || meanings.isEmpty()) return null;
        Form f = byKey.computeIfAbsent(plain(latin), k -> new LinkedHashMap<>()).computeIfAbsent(form, Form::new);
        f.total++;
        int first = greek.codePoints().filter(Character::isLetter).findFirst().orElse(0);
        f.lower |= Character.isLowerCase(first);
        for (String m : meanings) {
            String k = m.strip().toLowerCase(Locale.ROOT);
            if (k.isEmpty()) continue;
            f.shown.putIfAbsent(k, m.strip());
            f.count.merge(k, 1, Integer::sum);
        }
        return f;
    }

    /**
     * Alle Formen zu einer Eingabe, die haeufigste zuerst. Mit Laengenzeichen (ē, ō) getippt gewinnt die genau passende
     * Form, ohne sie passen beide.
     */
    public List<Entry> find(String input) {
        String typed = input == null ? "" : input.strip();
        if (typed.isEmpty() || typed.indexOf(' ') >= 0) return List.of();
        boolean greek = typed.chars().anyMatch(c -> c >= 0x370 && c < 0x400 || c >= 0x1F00 && c < 0x2000);
        String latin = greek ? Translit.word(typed) : typed;
        Map<String, Form> forms = byKey.get(plain(latin));
        if (forms == null) forms = byKey.get(plain("h" + latin));      // den Hauch vergisst man leicht
        if (forms == null) return List.of();
        List<Form> found = new ArrayList<>(forms.values());
        String exact = latin.toLowerCase(Locale.ROOT);
        if (exact.indexOf('ē') >= 0 || exact.indexOf('ō') >= 0) {
            List<Form> same = found.stream().filter(f -> Translit.word(f.greek).toLowerCase(Locale.ROOT).equals(exact)).toList();
            if (!same.isEmpty()) found = new ArrayList<>(same);
        }
        found.sort((a, b) -> b.total - a.total);
        return found.stream().map(WordLookup::entry).toList();
    }

    private static Entry entry(Form f) {
        List<String> keys = new ArrayList<>(f.count.keySet());
        keys.sort((a, b) -> f.count.get(b) - f.count.get(a));
        List<String> out = new ArrayList<>();
        for (String k : keys) if (out.size() < MAX_MEANINGS) out.add(f.shown.get(k));
        for (String k : keys) {
            String name = NAMES.get(k);
            if (name != null && !out.contains(name)) out.add(name);
        }
        return new Entry(f.lower ? f.greek : capital(f.greek), List.copyOf(out));
    }

    private static String capital(String s) {
        return s.substring(0, 1).toUpperCase(Locale.ROOT) + s.substring(1);
    }

    /** Ohne Satzzeichen, klein, ohne den zweiten Akzent vor angehaengten Woertchen (pneuma mou), Gravis wie Akut: so zaehlt dieselbe Form nur einmal. */
    static String clean(String greek) {
        String nfd = Normalizer.normalize(greek, Normalizer.Form.NFD).replace('̀', '́').toLowerCase(Locale.ROOT);
        StringBuilder sb = new StringBuilder();
        boolean accented = false;
        for (int i = 0; i < nfd.length(); i++) {
            char c = nfd.charAt(i);
            if (c == '́' && accented) continue;
            accented |= c == '́' || c == '͂';
            sb.append(c);
        }
        return Normalizer.normalize(sb, Normalizer.Form.NFC).replaceAll("[^\\p{L}\\p{M}]", "");
    }

    /** Suchschluessel: klein, ohne Zeichen; y wie u; Nasal vor Kehllaut (gg) wie ng. */
    static String plain(String latin) {
        String s = Normalizer.normalize(latin, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
        return s.replaceAll("[^a-z]", "").replace('y', 'u').replace("gg", "ng").replace("gk", "nk").replace("gch", "nch");
    }

    /**
     * Bei einem Tippfehler (ein Buchstabe falsch, zu viel, zu wenig oder zwei vertauscht) die gemeinte Schreibweise,
     * sonst null. Unter mehreren gewinnt die haeufigste Form.
     */
    public String suggest(String input) {
        if (input == null || !find(input).isEmpty()) return null;
        String typed = plain(input.strip());
        if (typed.length() < 3 || input.strip().indexOf(' ') >= 0) return null;
        Form best = null;
        for (var e : byKey.entrySet()) {
            if (!oneSlip(typed, e.getKey())) continue;
            for (Form f : e.getValue().values()) if (best == null || f.total > best.total) best = f;
        }
        return best == null ? null : spelled(best.greek);
    }

    /** Genau ein Tippfehler zwischen den beiden. */
    static boolean oneSlip(String a, String b) {
        if (a.equals(b) || Math.abs(a.length() - b.length()) > 1) return false;
        int i = 0, min = Math.min(a.length(), b.length());
        while (i < min && a.charAt(i) == b.charAt(i)) i++;
        if (a.length() > b.length()) return a.substring(i + 1).equals(b.substring(i));
        if (a.length() < b.length()) return a.substring(i).equals(b.substring(i + 1));
        if (a.substring(i + 1).equals(b.substring(i + 1))) return true;
        return i + 1 < a.length() && a.charAt(i) == b.charAt(i + 1) && a.charAt(i + 1) == b.charAt(i)
                && a.substring(i + 2).equals(b.substring(i + 2));
    }

    /** Wie man die Form in lateinischen Buchstaben schreibt, so wie in den Lexika. */
    static String spelled(String greek) {
        return Translit.word(greek).toLowerCase(Locale.ROOT).replace("gg", "ng").replace("gk", "nk").replace("gch", "nch");
    }

    /** Was der Schreiber zu den Treffern sagt. */
    public static String say(List<Entry> found, String opener) {
        StringBuilder sb = new StringBuilder();
        for (Entry e : found.subList(0, Math.min(3, found.size()))) {
            String spoken = e.greek() + ", " + spelled(e.greek());
            sb.append(sb.length() == 0 ? opener.replace("%s", spoken) : " Or " + spoken + ": that is ");
            sb.append('"').append(e.meanings().get(0)).append('"');
            for (int i = 1; i < e.meanings().size(); i++) sb.append(i == 1 ? ", also \"" : ", \"").append(e.meanings().get(i)).append('"');
            sb.append('.');
        }
        return sb.toString();
    }
}
