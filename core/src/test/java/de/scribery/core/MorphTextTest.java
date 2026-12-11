package de.scribery.core;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;

class MorphTextTest {
    @Test
    void describesTheFormOnly() {
        assertEquals(List.of("Verb", "Imperfect: ongoing, past", "Active", "Indicative: a statement", "3rd person singular"),
                MorphText.describe("V-IAI-3S"));
        assertEquals(List.of("Noun", "Dative: to, for, with ...", "Singular, feminine"), MorphText.describe("N-DSF-L"));
        assertEquals(List.of("Personal pronoun", "1st person", "Accusative: the object", "Singular"), MorphText.describe("P-1AS"));
        assertEquals(List.of("Conjunction"), MorphText.describe("CONJ + G1437=COND"));
    }

    @Test
    void knowsEveryCodeInTheData() throws IOException {
        for (String file : new String[] { "manuscripts.john1.json", "manuscripts.john-rest.json" }) {
            var root = JsonParser.parseString(Files.readString(Path.of("..", "tools", "data", file), StandardCharsets.UTF_8));
            for (JsonElement f : root.getAsJsonObject().getAsJsonArray("fragments")) {
                for (JsonElement w : f.getAsJsonObject().getAsJsonArray("words")) {
                    String code = w.getAsJsonObject().get("morph").getAsString();
                    assertFalse(MorphText.describe(code).isEmpty(), code);
                }
            }
        }
    }
}
