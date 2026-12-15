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
}
