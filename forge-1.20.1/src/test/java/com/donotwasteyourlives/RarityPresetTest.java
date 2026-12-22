package com.donotwasteyourlives;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.donotwasteyourlives.worldgen.RarityPreset;
import com.donotwasteyourlives.worldgen.SpacingScale;
import org.junit.jupiter.api.Test;

/** The Structures page presets: the numbers the author chose, and that the slider and the typed field can represent them exactly. */
class RarityPresetTest {
    @Test
    void presetsHoldTheChosenNumbers() {
        assertEquals(320, RarityPreset.COMMON.lab());
        assertEquals(480, RarityPreset.COMMON.bunker());
        assertEquals(640, RarityPreset.RARE.lab());
        assertEquals(960, RarityPreset.RARE.bunker());
        assertEquals(1280, RarityPreset.VERY_RARE.lab());
        assertEquals(1920, RarityPreset.VERY_RARE.bunker());
    }

    @Test
    void rareIsTheDefaultAndOnlyRare() {
        assertTrue(RarityPreset.RARE.isDefault());
        assertEquals(LivesConfig.DEFAULT_LAB_SPACING, RarityPreset.RARE.lab());
        assertEquals(LivesConfig.DEFAULT_BUNKER_SPACING, RarityPreset.RARE.bunker());
        for (RarityPreset p : RarityPreset.values()) {
            assertEquals(p == RarityPreset.RARE, p.isDefault(), p.name());
        }
    }

    @Test
    void everyValueIsAllowedWholeChunksAndSurvivesTheSlider() {
        for (RarityPreset p : RarityPreset.values()) {
            for (int v : new int[] {p.lab(), p.bunker()}) {
                assertTrue(v >= SpacingScale.MIN && v <= SpacingScale.MAX, p.name() + " " + v);
                assertEquals(0, v % 16, p.name() + " " + v);
                assertEquals(v, SpacingScale.fromSlider(SpacingScale.toSlider(v)), p.name() + " " + v + " must not move when the slider shows it");
                assertEquals(v, SpacingScale.parse(Integer.toString(v)), p.name() + " " + v);
                assertEquals(v, SpacingScale.effectiveBlocks(v), p.name() + " " + v + " is already a whole number of chunks");
            }
        }
    }

    @Test
    void presetsGetRarerInOrder() {
        RarityPreset[] all = RarityPreset.values();
        for (int i = 1; i < all.length; i++) {
            assertTrue(all[i].lab() > all[i - 1].lab() && all[i].bunker() > all[i - 1].bunker());
        }
    }

    @Test
    void matchNeedsBothValuesToAgree() {
        assertSame(RarityPreset.COMMON, RarityPreset.match(320, 480));
        assertSame(RarityPreset.RARE, RarityPreset.match(640, 960));
        assertSame(RarityPreset.VERY_RARE, RarityPreset.match(1280, 1920));
        assertNull(RarityPreset.match(320, 960));
        assertNull(RarityPreset.match(640, 480));
        assertNull(RarityPreset.match(500, 500));
        assertNull(RarityPreset.match(0, 0));
    }

    @Test
    void idsAreUniqueAndLookLikeLanguageKeys() {
        var seen = new java.util.HashSet<String>();
        for (RarityPreset p : RarityPreset.values()) {
            assertTrue(p.id().matches("[a-z_]+"), p.id());
            assertTrue(seen.add(p.id()), p.id());
        }
    }
}
