package com.donotwasteyourlives;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** Typed values and the heart-chance sentence of the config screen. */
class ConfigValuesTest {
    @Test
    void percentsAcceptOneDecimalAndRejectTheRest() {
        assertEquals(5.0, ConfigValues.parsePercent("5"));
        assertEquals(2.5, ConfigValues.parsePercent("2.5"));
        assertEquals(2.5, ConfigValues.parsePercent("2,5"));
        assertEquals(0.0, ConfigValues.parsePercent("0"));
        assertEquals(100.0, ConfigValues.parsePercent("100"));
        assertEquals(-1, ConfigValues.parsePercent("100.1"));
        assertEquals(-1, ConfigValues.parsePercent("101"));
        assertEquals(-1, ConfigValues.parsePercent("2.55"));
        assertEquals(-1, ConfigValues.parsePercent(""));
        assertEquals(-1, ConfigValues.parsePercent("abc"));
        assertEquals(-1, ConfigValues.parsePercent("-5"));
        assertEquals(-1, ConfigValues.parsePercent("."));
    }

    @Test
    void percentsAreShownWithoutUselessDecimals() {
        assertEquals("5", ConfigValues.formatPercent(5.0));
        assertEquals("2.5", ConfigValues.formatPercent(2.5));
        assertEquals("5", ConfigValues.formatPercent(0.05 * 100));
        assertEquals("3.3", ConfigValues.formatPercent(3.3));
    }

    @Test
    void chanceSentenceCoversTheEdges() {
        assertEquals(new ConfigValues.Chance(ConfigValues.ChanceKind.NEVER, 0), ConfigValues.chance(0));
        assertEquals(new ConfigValues.Chance(ConfigValues.ChanceKind.ALWAYS, 1), ConfigValues.chance(100));
        assertEquals(new ConfigValues.Chance(ConfigValues.ChanceKind.EXACT, 20), ConfigValues.chance(5));
        assertEquals(new ConfigValues.Chance(ConfigValues.ChanceKind.EXACT, 40), ConfigValues.chance(2.5));
        assertEquals(new ConfigValues.Chance(ConfigValues.ChanceKind.ABOUT, 33), ConfigValues.chance(3));
        assertEquals(new ConfigValues.Chance(ConfigValues.ChanceKind.EXACT, 1000), ConfigValues.chance(0.1));
    }

    @Test
    void livesMustBeWholeNumbersInRange() {
        assertEquals(5, ConfigValues.parseInt("5", 1, 15));
        assertEquals(-1, ConfigValues.parseInt("0", 1, 15));
        assertEquals(-1, ConfigValues.parseInt("16", 1, 15));
        assertEquals(-1, ConfigValues.parseInt("", 1, 15));
    }

    @Test
    void percentsRoundToOneDecimal() {
        assertEquals(2.5, ConfigValues.roundPercent(2.54));
        assertEquals(2.6, ConfigValues.roundPercent(2.55));
        assertEquals(5.0, ConfigValues.roundPercent(5.0));
        assertEquals(0.0, ConfigValues.roundPercent(0.04));
    }

    @Test
    void percentsBecomeFractionsWithoutBinaryNoise() {
        assertEquals(0.333, ConfigValues.percentToFraction(33.3));
        assertEquals(0.05, ConfigValues.percentToFraction(5));
        assertEquals(1.0, ConfigValues.percentToFraction(100));
        assertEquals(0.0, ConfigValues.percentToFraction(0));
        assertEquals(0.0537, ConfigValues.percentToFraction(5.37));
    }
}
