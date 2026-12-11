package de.scribery.core;

import java.util.ArrayList;
import java.util.List;

/**
 * Macht aus einem Formcode der STEPBible (z. B. "V-IAI-3S") die Zeilen, die der Form-Finder-Trank zeigt: nur Grammatik,
 * nie das Wort oder seine Bedeutung.
 */
public final class MorphText {
    private MorphText() {}

    public static List<String> describe(String code) {
        // "CONJ + G1437=COND": zwei zusammengezogene Woerter, beschrieben wird das erste
        String[] p = code.split(" \\+ ")[0].split("-");
        List<String> out = new ArrayList<>();
        switch (p[0]) {
            case "V" -> verb(out, p);
            case "N" -> nominal(out, "Noun", p);
            case "A" -> nominal(out, "Adjective", p);
            case "T" -> nominal(out, "Article", p);
            case "D" -> nominal(out, "Demonstrative pronoun", p);
            case "P" -> nominal(out, "Personal pronoun", p);
            case "R" -> nominal(out, "Relative pronoun", p);
            case "C" -> nominal(out, "Reciprocal pronoun", p);
            case "F" -> nominal(out, "Reflexive pronoun", p);
            case "I" -> nominal(out, "Question pronoun", p);
            case "X" -> nominal(out, "Indefinite pronoun", p);
            case "K" -> nominal(out, "Correlative pronoun", p);
            case "S" -> nominal(out, "Possessive pronoun", p);
            case "ADV" -> out.add("Adverb");
            case "CONJ" -> out.add("Conjunction");
            case "PREP" -> out.add("Preposition");
            case "PRT" -> out.add("Particle");
            case "COND" -> out.add("Conditional particle");
            case "INJ" -> out.add("Interjection");
            default -> throw new IllegalArgumentException("Formcode " + code);
        }
        return out;
    }

    private static void verb(List<String> out, String[] p) {
        String t = p[1].startsWith("2") ? p[1].substring(1) : p[1];
        out.add("Verb");
        out.add(switch (t.charAt(0)) {
            case 'P' -> "Present: ongoing, now";
            case 'I' -> "Imperfect: ongoing, past";
            case 'F' -> "Future: still to come";
            case 'A' -> "Aorist: one whole action";
            case 'R' -> "Perfect: done, result remains";
            case 'L' -> "Pluperfect: done before then";
            default -> throw new IllegalArgumentException("Zeitform " + t);
        });
        String voice = switch (t.charAt(1)) {
            case 'A' -> "Active";
            case 'M' -> "Middle";
            case 'P' -> "Passive";
            case 'E' -> "Middle or passive";
            case 'D' -> "Middle form, active sense";
            case 'O' -> "Passive form, active sense";
            case 'N' -> "Middle/passive form, active sense";
            default -> throw new IllegalArgumentException("Genus verbi " + t);
        };
        out.add(voice);
        out.add(switch (t.charAt(2)) {
            case 'I' -> "Indicative: a statement";
            case 'S' -> "Subjunctive: may, might";
            case 'O' -> "Optative: a wish";
            case 'M' -> "Imperative: a command";
            case 'N' -> "Infinitive: to ...";
            case 'P' -> "Participle: ...-ing, having ...";
            default -> throw new IllegalArgumentException("Modus " + t);
        });
        if (p.length < 3) return;                        // Infinitiv
        if (t.charAt(2) == 'P') caseNumberGender(out, p[2]);
        else out.add(person(p[2].charAt(0)) + " " + number(p[2].charAt(1)));
    }

    private static void nominal(List<String> out, String kind, String[] p) {
        out.add(kind);
        if (p.length < 2) return;
        String f = p[1];
        if (f.equals("NUI")) {
            out.add("Numeral, never changes");
            return;
        }
        if (Character.isDigit(f.charAt(0))) {
            // Possessiv: "1SAPF" = Besitzer 1. Person Singular, dann Fall, Zahl, Geschlecht; sonst "1AS" = Person, Fall, Zahl
            if (p[0].equals("S")) {
                out.add("Owner: " + person(f.charAt(0)) + " " + number(f.charAt(1)));
                f = f.substring(2);
            } else {
                out.add(person(f.charAt(0)));
                f = f.substring(1);
            }
        }
        caseNumberGender(out, f);
        if (p.length > 2 && p[2].equals("C")) out.add("Comparative: more");
        if (p.length > 2 && p[2].equals("S")) out.add("Superlative: most");
    }

    private static void caseNumberGender(List<String> out, String f) {
        out.add(switch (f.charAt(0)) {
            case 'N' -> "Nominative: the subject";
            case 'G' -> "Genitive: of ...";
            case 'D' -> "Dative: to, for, with ...";
            case 'A' -> "Accusative: the object";
            case 'V' -> "Vocative: calling someone";
            default -> throw new IllegalArgumentException("Fall " + f);
        });
        String last = number(f.charAt(1));
        if (f.length() > 2) {
            last += ", " + switch (f.charAt(2)) {
                case 'M' -> "masculine";
                case 'F' -> "feminine";
                case 'N' -> "neuter";
                default -> throw new IllegalArgumentException("Geschlecht " + f);
            };
        }
        out.add(Character.toUpperCase(last.charAt(0)) + last.substring(1));
    }

    private static String person(char c) {
        return c == '1' ? "1st person" : c == '2' ? "2nd person" : "3rd person";
    }

    private static String number(char c) {
        return switch (c) {
            case 'S' -> "singular";
            case 'P' -> "plural";
            default -> throw new IllegalArgumentException("Zahl " + c);
        };
    }
}
