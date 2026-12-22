package com.donotwasteyourlives.worldgen;

/** Structure spacing maths, with nothing from the game (testable in JUnit). Measured in blocks; the game works in chunks of 16 blocks. */
public final class SpreadMath {
    /** Minimum separation between two structures, as a fraction of the square (today's proportion: 16/40 and 24/60). */
    public static final double SEPARATION_RATIO = 0.4;

    private SpreadMath() {}

    /** Side of the square in chunks: the value in blocks rounded to the nearest chunk (500 -> 31), never less than 2. */
    public static int spacingChunks(int blocks) {
        return Math.max(2, (int) Math.round(blocks / 16.0));
    }

    /** Minimum separation in chunks (40% of the square, rounded), always smaller than the square. */
    public static int separationChunks(int spacingChunks) {
        return Math.min(spacingChunks - 1, (int) Math.round(spacingChunks * SEPARATION_RATIO));
    }
}
