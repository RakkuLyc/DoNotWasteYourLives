package com.donotwasteyourlives;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.donotwasteyourlives.lives.DeathTier;
import com.donotwasteyourlives.lives.LineWrapper;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

/** Makes sure no message is left untranslated (the game would show the raw key). */
class LangFilesTest {
    private static JsonObject load(String lang) throws IOException {
        String path = "/assets/" + DoNotWasteYourLives.MOD_ID + "/lang/" + lang + ".json";
        try (Reader reader = new InputStreamReader(
            LangFilesTest.class.getResourceAsStream(path), StandardCharsets.UTF_8)) {
            return new Gson().fromJson(reader, JsonObject.class);
        }
    }

    @Test
    void everyDeathMessageExists() throws IOException {
        for (String lang : new String[] {"en_us"}) {
            JsonObject json = load(lang);
            for (DeathTier tier : DeathTier.values()) {
                for (int i = 1; i <= DeathTier.MESSAGES_PER_TIER; i++) {
                    String key = tier.messageKey(DoNotWasteYourLives.MOD_ID, i);
                    assertTrue(json.has(key), lang + " is missing " + key);
                    assertFalse(json.get(key).getAsString().isBlank(), lang + " has empty " + key);
                }
            }
        }
    }

    /** Every phrase must fit in at most 2 lines of 37 characters, with the vowel rule. */
    @Test
    void everyDeathMessageWrapsIntoAtMostTwoLinesEndingInVowels() throws IOException {
        for (String lang : new String[] {"en_us"}) {
            JsonObject json = load(lang);
            for (DeathTier tier : DeathTier.values()) {
                for (int i = 1; i <= DeathTier.MESSAGES_PER_TIER; i++) {
                    String text = json.get(tier.messageKey(DoNotWasteYourLives.MOD_ID, i)).getAsString();
                    java.util.List<String> lines = LineWrapper.wrap(text);
                    String where = lang + " " + tier + " #" + i + ": " + lines;
                    assertTrue(lines.size() <= 2, "more than 2 lines: " + where);
                    for (String line : lines) {
                        assertTrue(line.length() <= LineWrapper.MAX_LINE, "line too long: " + where);
                    }
                    for (int k = 0; k < lines.size() - 1; k++) {
                        assertTrue(LineWrapper.endsWithVowel(lines.get(k)), "broken line ends in consonant: " + where);
                    }
                }
            }
        }
    }
}
