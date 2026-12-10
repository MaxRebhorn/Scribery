package de.scribery.core;

import java.util.List;

/** Alles, was der Schreiber beim Wort-Erfragen sagt. {@code %s} steht fuer das Wort. */
public final class ScribeLines {
    /** Beim Oeffnen des Fensters. */
    public static final List<String> GREETINGS = List.of(
            "Sure, what do you want to know?",
            "Which word would you like translated?",
            "You know I don't translate for free, right?",
            "Ah, a student! One emerald, please.",
            "Hrmm. Ink is not cheap, you know.",
            "Another word? Let's hear it.",
            "My eyes are tired, but go on.");

    /** Anfang der Antwort; dahinter folgen die Bedeutungen. */
    public static final List<String> OPENERS = List.of(
            "Ah, %s! That means ",
            "Oh, %s! That one means ",
            "Let me see... %s. It means ",
            "Easy. %s means ",
            "Hrmm, %s... yes! It means ",
            "%s! A fine word. It means ");

    /** Er kennt das Wort nicht. */
    public static final List<String> UNKNOWN = List.of(
            "Hrmm. I never heard that one.",
            "That is not in any of my scrolls.",
            "Hmm. Are you making words up?",
            "No idea, I am afraid.",
            "I have copied many pages, but never that.",
            "Hrmm? That is not Greek to me.");

    /** Nur ein Buchstabe daneben: er nennt die richtige Schreibweise, aber nicht die Bedeutung. */
    public static final List<String> DID_YOU_MEAN = List.of(
            "Hrmm. Did you mean %s?",
            "Your spelling... did you mean %s?",
            "Close! Is it %s you want?",
            "A slip of the pen? Try %s.",
            "I think you mean %s.");

    /** Easter Egg: die Muetze ist runter. */
    public static final List<String> HAT_OFF = List.of(
            "HEY! My beret! Stop staring!",
            "Do you mind?! Give me a moment.",
            "Not one word about the shine!");

    private ScribeLines() {}
}
