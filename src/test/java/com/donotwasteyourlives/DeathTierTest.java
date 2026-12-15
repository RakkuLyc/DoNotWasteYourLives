package com.donotwasteyourlives;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.donotwasteyourlives.lives.DeathTier;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class DeathTierTest {
    /** Tiers seen at each death, from the 1st to the last, for a maximum of lives. */
    private static List<DeathTier> sequence(int max) {
        List<DeathTier> tiers = new ArrayList<>();
        for (int remaining = max - 1; remaining >= 0; remaining--) {
            tiers.add(DeathTier.of(remaining, max));
        }
        return tiers;
    }

    @Test
    void zeroLivesIsAlwaysFinalAndOneLifeIsAlwaysLast() {
        for (int max = 1; max <= 15; max++) {
            assertEquals(DeathTier.FINAL, DeathTier.of(0, max), "max=" + max);
            if (max >= 2) {
                assertEquals(DeathTier.LAST, DeathTier.of(1, max), "max=" + max);
            }
        }
    }

    @Test
    void singleLifeShowsOnlyTheFinalMessage() {
        assertEquals(List.of(DeathTier.FINAL), sequence(1));
    }

    @Test
    void defaultFiveLivesEscalatesOneStepAtATime() {
        assertEquals(List.of(DeathTier.HOPEFUL, DeathTier.UNEASY, DeathTier.ALARMING, DeathTier.LAST, DeathTier.FINAL),
            sequence(5));
    }

    @Test
    void tenLivesSplitsTheMiddleInThreeBands() {
        assertEquals(List.of(
            DeathTier.HOPEFUL, DeathTier.HOPEFUL, DeathTier.HOPEFUL,
            DeathTier.UNEASY, DeathTier.UNEASY, DeathTier.UNEASY,
            DeathTier.ALARMING, DeathTier.ALARMING,
            DeathTier.LAST, DeathTier.FINAL), sequence(10));
    }

    @Test
    void fifteenLivesSplitsTheMiddleInThreeBands() {
        assertEquals("HHHHHUUUUAAAALF", sequence(15).stream().map(t -> t.name().substring(0, 1)).collect(java.util.stream.Collectors.joining()));
    }

    @Test
    void bonusLivesAboveTheStartingValueCountAsHopeful() {
        // Born with 5 (cap 15): the bands are measured against 5, and extra lives above it stay in the hopeful band.
        assertEquals(DeathTier.HOPEFUL, DeathTier.of(4, 5));
        for (int remaining = 5; remaining <= 14; remaining++) {
            assertEquals(DeathTier.HOPEFUL, DeathTier.of(remaining, 5), "remaining=" + remaining);
        }
        assertEquals(DeathTier.LAST, DeathTier.of(1, 5));
    }

    @Test
    void phraseNeverRepeatsTheLastOneAndCanReturnEveryOther() {
        for (int last = 0; last <= DeathTier.MESSAGES_PER_TIER; last++) {
            java.util.Set<Integer> seen = new java.util.TreeSet<>();
            int options = last == 0 ? DeathTier.MESSAGES_PER_TIER : DeathTier.MESSAGES_PER_TIER - 1;
            for (int roll = 0; roll < options; roll++) {
                int r = roll;
                int index = DeathTier.pickIndex(DeathTier.MESSAGES_PER_TIER, last, n -> r);
                assertTrue(index >= 1 && index <= DeathTier.MESSAGES_PER_TIER, "index " + index);
                assertTrue(last == 0 || index != last, "repeated " + last);
                seen.add(index);
            }
            assertEquals(options, seen.size(), "last=" + last + " seen=" + seen);
        }
    }

    @Test
    void tierNeverGetsMilderAsLivesRunOutForAnyConfiguredMax() {
        for (int max = 1; max <= 15; max++) {
            List<DeathTier> tiers = sequence(max);
            for (int i = 1; i < tiers.size(); i++) {
                assertTrue(tiers.get(i).ordinal() >= tiers.get(i - 1).ordinal(),
                    "max=" + max + " seq=" + tiers);
            }
            assertEquals(DeathTier.FINAL, tiers.get(tiers.size() - 1));
        }
    }

    @Test
    void oddValuesAfterConfigChangesDoNotCrash() {
        // lives above the new maximum (config lowered) and a very small maximum
        assertEquals(DeathTier.HOPEFUL, DeathTier.of(8, 5));
        assertEquals(DeathTier.HOPEFUL, DeathTier.of(2, 2));
        assertEquals(DeathTier.FINAL, DeathTier.of(-3, 5));
    }
}
