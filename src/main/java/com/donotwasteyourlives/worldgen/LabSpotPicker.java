package com.donotwasteyourlives.worldgen;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.IntUnaryOperator;

/**
 * The draw behind the laboratory's predefined spots, with nothing from the game (testable in JUnit). A {@code draw} is
 * {@code bound -> a number from 0 to bound-1}; the processor feeds it from a random source seeded only by the placement
 * position, so every piece (chunk) of the laboratory reaches the same result.
 */
public final class LabSpotPicker {
    /** One chosen chest: the index of its spot in the data list and whether it is one of the Heart chests. */
    public record Chest(int spot, boolean heart) {}

    private LabSpotPicker() {}

    /**
     * Chooses between {@code minChests} and {@code maxChests} different spots out of {@code spotCount} (the count is uniform), then
     * between {@code minHearts} and {@code maxHearts} of the chosen chests hold the Heart. The result is in spot order.
     */
    public static List<Chest> pickChests(int spotCount, int minChests, int maxChests, int minHearts, int maxHearts, IntUnaryOperator draw) {
        int max = Math.min(maxChests, spotCount);
        int min = Math.min(minChests, max);
        int count = min + draw.applyAsInt(max - min + 1);
        // partial Fisher-Yates shuffle: the first `count` places of the array are `count` different spots in random order
        int[] order = new int[spotCount];
        for (int i = 0; i < spotCount; i++) {
            order[i] = i;
        }
        for (int i = 0; i < count; i++) {
            int j = i + draw.applyAsInt(spotCount - i);
            int t = order[i];
            order[i] = order[j];
            order[j] = t;
        }
        int maxH = Math.min(maxHearts, count);
        int minH = Math.min(minHearts, maxH);
        int hearts = minH + draw.applyAsInt(maxH - minH + 1);
        List<Chest> chests = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            chests.add(new Chest(order[i], i < hearts)); // the order is random, so the first ones are a random subset
        }
        chests.sort(Comparator.comparingInt(Chest::spot));
        return chests;
    }

    /** Index of the weighted choice: {@code weights[i]} out of their sum. */
    public static int pickWeighted(int[] weights, IntUnaryOperator draw) {
        int total = 0;
        for (int w : weights) {
            total += w;
        }
        int r = draw.applyAsInt(total);
        for (int i = 0; i < weights.length; i++) {
            if (r < weights[i]) {
                return i;
            }
            r -= weights[i];
        }
        return weights.length - 1;
    }
}
