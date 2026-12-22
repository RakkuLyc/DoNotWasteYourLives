package com.donotwasteyourlives.lives;

import java.util.Locale;
import java.util.function.IntUnaryOperator;

/**
  * Aggressiveness level of the death message. It goes up as lives run out.
  * Pure logic (nothing from Minecraft) so it can be tested in isolation.
 */
public enum DeathTier {
    HOPEFUL, UNEASY, ALARMING, LAST, FINAL;

    /** How many messages exist per tier in the language files (a test checks this). */
    public static final int MESSAGES_PER_TIER = 6;

    /**
      * @param remaining lives left after this death
      * @param max       configured maximum of lives
     */
    public static DeathTier of(int remaining, int max) {
        if (remaining <= 0) return FINAL;
        if (remaining == 1) return LAST;
        // The "middle" deaths (between the first and the second to last life) are split into 3 equal bands.
        int middleDeaths = max - 2;
        if (middleDeaths <= 0) return HOPEFUL;
        int deathNumber = Math.min(Math.max(max - remaining, 1), middleDeaths);
        int band = Math.min(2, (deathNumber - 1) * 3 / middleDeaths);
        return values()[band];
    }

    /**
      * Draws the number (1 to {@code count}) of the phrase without repeating {@code lastIndex} (the one of the previous death at the same tier; 0 = none).
     *
      * @param draw draw: {@code draw.applyAsInt(n)} returns a number from 0 to n-1
     */
    public static int pickIndex(int count, int lastIndex, IntUnaryOperator draw) {
        if (lastIndex < 1 || lastIndex > count || count < 2) {
            return 1 + draw.applyAsInt(count);
        }
        int candidate = 1 + draw.applyAsInt(count - 1);
        return candidate >= lastIndex ? candidate + 1 : candidate;
    }

    /** Translation key of message number {@code index} (from 1 to {@link #MESSAGES_PER_TIER}). */
    public String messageKey(String modId, int index) {
        return "message." + modId + ".death." + name().toLowerCase(Locale.ROOT) + "." + index;
    }
}
