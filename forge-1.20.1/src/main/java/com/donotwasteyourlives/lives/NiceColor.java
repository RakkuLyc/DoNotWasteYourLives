package com.donotwasteyourlives.lives;

/**
  * Shade of green of the "Nice.": the more lives the player has after gaining theirs, the lighter.
  * Pure logic (nothing from Minecraft) so it can be tested in isolation.
 */
public final class NiceColor {
    /** Darkest green, used with few lives (colour chosen by the author). */
    public static final int DARKEST = 0x1B5900;
    /** Lightest green, used with full lives (colour chosen by the author). */
    public static final int LIGHTEST = 0x4DFF00;

    private NiceColor() {}

    /**
      * @param lives lives after gaining the new one (from 2 up to {@code max}; after gaining there are never fewer than 2)
      * @param max   configured maximum of lives
      * @return RGB colour (no transparency)
     */
    public static int forLives(int lives, int max) {
        // 1 life is the "floor": it never happens after gaining, but it serves as the starting point of the gradient.
        double t = max <= 1 ? 1.0 : (double) (lives - 1) / (max - 1);
        t = Math.max(0.0, Math.min(1.0, t));
        return mix(DARKEST, LIGHTEST, t);
    }

    private static int mix(int from, int to, double t) {
        int r = channel(from >> 16, to >> 16, t);
        int g = channel(from >> 8, to >> 8, t);
        int b = channel(from, to, t);
        return (r << 16) | (g << 8) | b;
    }

    private static int channel(int from, int to, double t) {
        int a = from & 0xFF;
        int b = to & 0xFF;
        return (int) Math.round(a + (b - a) * t);
    }
}
