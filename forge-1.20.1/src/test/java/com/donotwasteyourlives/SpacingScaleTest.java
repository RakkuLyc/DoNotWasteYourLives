package com.donotwasteyourlives;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.donotwasteyourlives.worldgen.RaritySimulator;
import com.donotwasteyourlives.worldgen.SpacingScale;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

/** The config screen's slider, typed values and the simulator's salts. */
class SpacingScaleTest {
    @Test
    void sliderEndsAreTheAllowedRange() {
        assertEquals(SpacingScale.MIN, SpacingScale.fromSlider(0));
        assertEquals(SpacingScale.MAX, SpacingScale.fromSlider(1));
        assertEquals(0.0, SpacingScale.toSlider(SpacingScale.MIN), 1e-9);
        assertEquals(1.0, SpacingScale.toSlider(SpacingScale.MAX), 1e-9);
    }

    @Test
    void sliderIsMonotonicAndRoundTripsWithinOneChunk() {
        int previous = 0;
        for (int i = 0; i <= 1000; i++) {
            int v = SpacingScale.fromSlider(i / 1000.0);
            assertTrue(v >= previous, "not monotonic at " + i);
            previous = v;
        }
        for (int blocks : new int[] {128, 500, 640, 960, 2000, 16000}) {
            int back = SpacingScale.fromSlider(SpacingScale.toSlider(blocks));
            assertTrue(Math.abs(back - blocks) <= 8, blocks + " -> " + back);
        }
    }

    @Test
    void typedValuesAreValidatedWithoutCrashing() {
        assertEquals(500, SpacingScale.parse("500"));
        assertEquals(16000, SpacingScale.parse(" 16000 "));
        assertEquals(-1, SpacingScale.parse(""));
        assertEquals(-1, SpacingScale.parse("127"));
        assertEquals(-1, SpacingScale.parse("16001"));
        assertEquals(-1, SpacingScale.parse("12a"));
        assertEquals(-1, SpacingScale.parse("-500"));
        assertEquals(-1, SpacingScale.parse("99999999999"));
    }

    @Test
    void effectiveSpacingIsRoundedToChunks() {
        assertEquals(496, SpacingScale.effectiveBlocks(500));
        assertEquals(640, SpacingScale.effectiveBlocks(640));
        assertEquals(256, SpacingScale.minimumGapBlocks(640));
    }

    @Test
    void simulatorSaltsMatchTheStructureSets() throws IOException {
        assertEquals(RaritySimulator.LAB_SALT, salt("abandoned_lab"));
        assertEquals(RaritySimulator.BUNKER_SALT, salt("underground_bunker"));
        JsonObject lab = set("abandoned_lab").getAsJsonObject("placement").getAsJsonObject("exclusion_zone");
        assertEquals(RaritySimulator.EXCLUSION_CHUNKS, lab.get("chunk_count").getAsInt());
        assertEquals(DoNotWasteYourLives.MOD_ID + ":underground_bunker", lab.get("other_set").getAsString());
    }

    private static int salt(String name) throws IOException {
        return set(name).getAsJsonObject("placement").get("salt").getAsInt();
    }

    private static JsonObject set(String name) throws IOException {
        String path = "/data/" + DoNotWasteYourLives.MOD_ID + "/worldgen/structure_set/" + name + ".json";
        try (Reader reader = new InputStreamReader(SpacingScaleTest.class.getResourceAsStream(path), StandardCharsets.UTF_8)) {
            return new Gson().fromJson(reader, JsonObject.class);
        }
    }
}
