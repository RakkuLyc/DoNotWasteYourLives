package com.donotwasteyourlives.worldgen;

import java.util.ArrayList;
import java.util.Arrays;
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

    /**
     * The ore blocks of a stack of markers, filled from the bottom up. {@code y[i]} is the height of marker i and {@code below[i]} the index of the marker directly
     * under it (or -1 when there is none). The number of blocks is uniform between {@code minCount} and {@code maxCount}; the lowest layer is filled first (all of it, when
     * the count allows), then the next one up, and a marker is only drawn when the one under it was drawn, so no block floats. Inside a layer the drawn markers are random.
     * Returns, for every marker, whether it gets an ore.
     */
    public static boolean[] pickStacked(int[] y, int[] below, int minCount, int maxCount, IntUnaryOperator draw) {
        int n = y.length;
        boolean[] chosen = new boolean[n];
        if (n == 0) {
            return chosen;
        }
        int max = Math.min(maxCount, n);
        int min = Math.min(minCount, max);
        int remaining = min + draw.applyAsInt(max - min + 1);
        for (int height : Arrays.stream(y).distinct().sorted().toArray()) {
            if (remaining == 0) {
                break;
            }
            List<Integer> available = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                if (y[i] == height && (below[i] < 0 || chosen[below[i]])) {
                    available.add(i);
                }
            }
            int take = Math.min(remaining, available.size());
            for (int k = 0; k < take; k++) { // partial shuffle: the first `take` places are `take` different markers
                int j = k + draw.applyAsInt(available.size() - k);
                int t = available.get(k);
                available.set(k, available.get(j));
                available.set(j, t);
                chosen[available.get(k)] = true;
            }
            remaining -= take;
        }
        return chosen;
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
