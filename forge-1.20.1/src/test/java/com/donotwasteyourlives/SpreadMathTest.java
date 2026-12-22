package com.donotwasteyourlives;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.donotwasteyourlives.worldgen.SpreadMath;
import org.junit.jupiter.api.Test;

/** Blocks -> chunks of the structures' spacing. */
class SpreadMathTest {
    @Test
    void defaultsReproduceTheOldDataValuesExactly() {
        assertEquals(40, SpreadMath.spacingChunks(640));
        assertEquals(16, SpreadMath.separationChunks(40));
        assertEquals(60, SpreadMath.spacingChunks(960));
        assertEquals(24, SpreadMath.separationChunks(60));
    }

    @Test
    void roundsToTheNearestChunk() {
        assertEquals(31, SpreadMath.spacingChunks(500)); // 31.25
        assertEquals(8, SpreadMath.spacingChunks(128));
        assertEquals(32, SpreadMath.spacingChunks(504)); // 31.5 rounds up
        assertEquals(31, SpreadMath.spacingChunks(503)); // 31.44
        assertEquals(12, SpreadMath.separationChunks(31));
    }

    @Test
    void separationIsAlwaysSmallerThanSpacingForTheWholeAllowedRange() {
        for (int blocks = 128; blocks <= 16000; blocks++) {
            int spacing = SpreadMath.spacingChunks(blocks);
            int separation = SpreadMath.separationChunks(spacing);
            assertTrue(separation < spacing && separation >= 1, "blocks=" + blocks);
            assertTrue(spacing <= 4096, "blocks=" + blocks); // the game codec's limit
        }
    }

    @Test
    void tinyValuesStillWork() {
        assertEquals(2, SpreadMath.spacingChunks(1));
        assertEquals(1, SpreadMath.separationChunks(2));
    }
}
