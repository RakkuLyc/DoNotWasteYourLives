package com.donotwasteyourlives;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.donotwasteyourlives.lives.NiceColor;
import org.junit.jupiter.api.Test;

class NiceColorTest {
    private static int brightness(int rgb) {
        return ((rgb >> 16) & 0xFF) + ((rgb >> 8) & 0xFF) + (rgb & 0xFF);
    }

    @Test
    void fullLivesIsTheLightestAndFewestIsTheDarkest() {
        assertEquals(NiceColor.LIGHTEST, NiceColor.forLives(5, 5));
        assertEquals(NiceColor.DARKEST, NiceColor.forLives(1, 5));
    }

    @Test
    void moreLivesIsAlwaysStrictlyLighterForEveryConfiguredMax() {
        for (int max = 2; max <= 15; max++) {
            for (int lives = 2; lives <= max; lives++) {
                assertTrue(brightness(NiceColor.forLives(lives, max)) > brightness(NiceColor.forLives(lives - 1, max)),
                    "max=" + max + " lives=" + lives);
            }
        }
    }

    @Test
    void everyShadeStaysGreenAndNeverDarkerThanTheChosenDarkest() {
        for (int max = 2; max <= 15; max++) {
            for (int lives = 2; lives <= max; lives++) {
                int c = NiceColor.forLives(lives, max);
                int r = (c >> 16) & 0xFF, g = (c >> 8) & 0xFF, b = c & 0xFF;
                assertTrue(g > r && g > b, "not green: " + Integer.toHexString(c));
                assertTrue(g >= 0x59, "darker than the chosen darkest green: " + Integer.toHexString(c));
            }
        }
    }

    @Test
    void oddValuesDoNotCrashAndStayInRange() {
        assertEquals(NiceColor.LIGHTEST, NiceColor.forLives(9, 5));
        assertEquals(NiceColor.DARKEST, NiceColor.forLives(-2, 5));
        assertEquals(NiceColor.LIGHTEST, NiceColor.forLives(1, 1));
    }
}
