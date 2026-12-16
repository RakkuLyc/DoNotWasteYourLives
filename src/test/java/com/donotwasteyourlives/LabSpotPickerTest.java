package com.donotwasteyourlives;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.donotwasteyourlives.worldgen.LabSpotPicker;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;

/** The draw of the laboratory's predefined chest spots and ore markers. */
class LabSpotPickerTest {
    @Test
    void chestCountsAreInRangeAndSpotsAreDifferent() {
        Set<Integer> counts = new TreeSet<>();
        Set<Integer> used = new HashSet<>();
        for (int seed = 0; seed < 3000; seed++) {
            Random r = new Random(seed);
            List<LabSpotPicker.Chest> chests = LabSpotPicker.pickChests(61, 7, 25, 1, 2, r::nextInt);
            counts.add(chests.size());
            assertEquals(chests.size(), chests.stream().map(LabSpotPicker.Chest::spot).distinct().count(), "a spot was chosen twice");
            chests.forEach(c -> {
                assertTrue(c.spot() >= 0 && c.spot() < 61);
                used.add(c.spot());
            });
            for (int i = 1; i < chests.size(); i++) {
                assertTrue(chests.get(i - 1).spot() < chests.get(i).spot(), "the result is in spot order");
            }
            long hearts = chests.stream().filter(LabSpotPicker.Chest::heart).count();
            assertTrue(hearts == 1 || hearts == 2, "hearts: " + hearts);
        }
        assertEquals(19, counts.size(), "every count from 7 to 25 comes up: " + counts);
        assertEquals(7, counts.iterator().next());
        assertEquals(61, used.size(), "every spot is used sometime");
    }

    @Test
    void heartSplitIsAboutHalfAndHalf() {
        int one = 0;
        for (int seed = 0; seed < 4000; seed++) {
            Random r = new Random(seed * 7919L);
            one += LabSpotPicker.pickChests(61, 7, 25, 1, 2, r::nextInt).stream().filter(LabSpotPicker.Chest::heart).count() == 1 ? 1 : 0;
        }
        assertEquals(0.5, one / 4000.0, 0.04);
    }

    @Test
    void sameDrawsGiveTheSameResultAndLimitsAreRespected() {
        assertEquals(LabSpotPicker.pickChests(61, 7, 25, 1, 2, new Random(5)::nextInt), LabSpotPicker.pickChests(61, 7, 25, 1, 2, new Random(5)::nextInt));
        // fewer spots than the minimum: all of them; hearts never more than chests
        List<LabSpotPicker.Chest> few = LabSpotPicker.pickChests(3, 7, 25, 1, 2, new Random(1)::nextInt);
        assertEquals(3, few.size());
        assertTrue(LabSpotPicker.pickChests(1, 1, 1, 2, 2, new Random(1)::nextInt).stream().filter(LabSpotPicker.Chest::heart).count() <= 1);
    }

    @Test
    void oreWeightsGiveHalfAndHalfAgain() {
        int[] weights = {100, 50, 25};
        int[] got = new int[3];
        Random r = new Random(42);
        int n = 70000;
        for (int i = 0; i < n; i++) {
            got[LabSpotPicker.pickWeighted(weights, r::nextInt)]++;
        }
        assertEquals(100 / 175.0, got[0] / (double) n, 0.01);
        assertEquals(50 / 175.0, got[1] / (double) n, 0.01);
        assertEquals(25 / 175.0, got[2] / (double) n, 0.01);
    }

    /** The laboratory's ore wall: 4 wide, 2 high; markers 0-3 are the bottom row, 4-7 the top row right above them. */
    private static final int[] WALL_Y = {2, 2, 2, 2, 3, 3, 3, 3};
    private static final int[] WALL_BELOW = {-1, -1, -1, -1, 0, 1, 2, 3};

    @Test
    void stackedOresFillTheBottomRowFirstAndNeverFloat() {
        Set<Integer> counts = new TreeSet<>();
        Set<Integer> topUsed = new HashSet<>();
        for (int seed = 0; seed < 5000; seed++) {
            boolean[] chosen = LabSpotPicker.pickStacked(WALL_Y, WALL_BELOW, 4, 8, new Random(seed)::nextInt);
            int count = 0;
            for (int i = 0; i < 8; i++) {
                count += chosen[i] ? 1 : 0;
                if (i < 4) {
                    assertTrue(chosen[i], "seed " + seed + ": the bottom row is always full (min 4)");
                } else if (chosen[i]) {
                    topUsed.add(i);
                    assertTrue(chosen[WALL_BELOW[i]], "seed " + seed + ": a top block floats at " + i);
                }
            }
            assertTrue(count >= 4 && count <= 8, "count " + count);
            counts.add(count);
        }
        assertEquals(Set.of(4, 5, 6, 7, 8), counts, "every count from 4 to 8 comes up");
        assertEquals(Set.of(4, 5, 6, 7), topUsed, "every top spot is used sometime");
    }

    @Test
    void stackedOresCountsAreUniform() {
        int[] seen = new int[9];
        int runs = 20000;
        Random r = new Random(7);
        for (int i = 0; i < runs; i++) {
            boolean[] chosen = LabSpotPicker.pickStacked(WALL_Y, WALL_BELOW, 4, 8, r::nextInt);
            int count = 0;
            for (boolean b : chosen) {
                count += b ? 1 : 0;
            }
            seen[count]++;
        }
        for (int c = 4; c <= 8; c++) {
            assertTrue(Math.abs(seen[c] / (double) runs - 0.2) < 0.015, "count " + c + " came out " + seen[c] + " of " + runs);
        }
    }

    @Test
    void stackedOresWithoutLimitsTakeEveryMarker() {
        boolean[] all = LabSpotPicker.pickStacked(WALL_Y, WALL_BELOW, 8, 8, new Random(1)::nextInt);
        for (boolean b : all) {
            assertTrue(b);
        }
        assertEquals(0, LabSpotPicker.pickStacked(new int[0], new int[0], 0, 0, new Random(1)::nextInt).length);
        boolean[] none = LabSpotPicker.pickStacked(WALL_Y, WALL_BELOW, 0, 0, new Random(1)::nextInt);
        for (boolean b : none) {
            assertTrue(!b);
        }
    }
}
