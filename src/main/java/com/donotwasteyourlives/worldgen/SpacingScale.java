package com.donotwasteyourlives.worldgen;

import com.donotwasteyourlives.ConfigValues;
import com.donotwasteyourlives.LivesConfig;

/**
 * The "Frequent ... Rare" slider of the config screen: position 0..1 <-> spacing in blocks, on a logarithmic scale
 * (128 to 16000 is a factor of 125, so a linear slider would spend almost all its length on very rare values).
 * Slider values are rounded to whole chunks (16 blocks). No game classes (tested in JUnit).
 */
public final class SpacingScale {
    public static final int MIN = LivesConfig.MIN_SPACING;
    public static final int MAX = LivesConfig.MAX_SPACING;

    private SpacingScale() {}

    public static double toSlider(int blocks) {
        int b = Math.max(MIN, Math.min(MAX, blocks));
        return Math.log((double) b / MIN) / Math.log((double) MAX / MIN);
    }

    public static int fromSlider(double position) {
        double p = Math.max(0, Math.min(1, position));
        double raw = MIN * Math.exp(p * Math.log((double) MAX / MIN));
        int rounded = (int) Math.round(raw / 16.0) * 16;
        return Math.max(MIN, Math.min(MAX, rounded));
    }

    /** Parses what the player typed. Returns -1 if it is not a whole number between MIN and MAX. */
    public static int parse(String text) {
        return ConfigValues.parseInt(text, MIN, MAX);
    }

    /** Spacing really used by the game, in blocks (rounded to the nearest chunk). */
    public static int effectiveBlocks(int blocks) {
        return SpreadMath.spacingChunks(blocks) * 16;
    }

    /** Minimum gap between two of the same structure, in blocks. */
    public static int minimumGapBlocks(int blocks) {
        return SpreadMath.separationChunks(SpreadMath.spacingChunks(blocks)) * 16;
    }
}
