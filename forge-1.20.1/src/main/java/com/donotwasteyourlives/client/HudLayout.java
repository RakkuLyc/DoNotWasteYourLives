package com.donotwasteyourlives.client;

/**
  * Position maths of the lives counter, with nothing from the game (so it can be tested in JUnit).
  * The position is stored as a fraction (0 to 1) of the free screen space, to survive changes of resolution and GUI
  * scale: (0, 0) is the top left corner, (1, 1) the bottom right, (0.5, 0) the middle of the top, and so on.
 */
public final class HudLayout {
    public static final int MARGIN = 6;
    public static final int HEART_SIZE = 18;
    public static final int GAP = 4;
    public static final int TEXT_SCALE = 2;

    private HudLayout() {}

    /**
      * Opacity of the pulsing number on the last life, 0.3 to 1. In double on purpose: the game's sine table takes a
      * float and stops moving once the world is a few hundred thousand ticks old.
     */
    public static float lastLifePulse(long gameTime) {
        return 0.65f + 0.35f * (float) Math.sin(gameTime * 0.3);
    }

    /** Height of the whole at size {@code scale} (rounded up, so the frame is never smaller than the drawing). */
    public static int elementHeight(double scale) {
        return roundUp(HEART_SIZE * scale);
    }

    /** Width of the heart + number whole; {@code textWidth} is the UNSCALED text width. */
    /** Width at size {@code scale}. The position maths uses the already scaled size, otherwise a big counter would go past the edge. */
    public static int elementWidth(int textWidth, double scale) {
        return roundUp((HEART_SIZE + GAP + textWidth * TEXT_SCALE) * scale);
    }

    private static int roundUp(double v) {
        return (int) Math.ceil(v - 1e-9); // the epsilon keeps 18 * 1.5 style products that are exact in maths from jumping up
    }

    private static int freeSpace(int screen, int element) {
        return Math.max(0, screen - 2 * MARGIN - element);
    }

    private static double clamp01(double v) {
        return v < 0 ? 0 : Math.min(v, 1);
    }

    public static int pixelX(double fraction, int screenWidth, int elementWidth) {
        return MARGIN + (int) Math.round(clamp01(fraction) * freeSpace(screenWidth, elementWidth));
    }

    public static int pixelY(double fraction, int screenHeight, int elementHeight) {
        return MARGIN + (int) Math.round(clamp01(fraction) * freeSpace(screenHeight, elementHeight));
    }

    public static double fractionX(int pixel, int screenWidth, int elementWidth) {
        int free = freeSpace(screenWidth, elementWidth);
        return free == 0 ? 0 : clamp01((pixel - MARGIN) / (double) free);
    }

    public static double fractionY(int pixel, int screenHeight, int elementHeight) {
        int free = freeSpace(screenHeight, elementHeight);
        return free == 0 ? 0 : clamp01((pixel - MARGIN) / (double) free);
    }
}
