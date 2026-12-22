package com.donotwasteyourlives;

import java.math.BigDecimal;
import java.util.function.DoubleUnaryOperator;

/** Text rules of the config screen that need no game classes (tested in JUnit): typed numbers and the heart-chance sentence. */
public final class ConfigValues {
    private ConfigValues() {}

    /** A whole number in [min, max], or -1. */
    public static int parseInt(String text, int min, int max) {
        String t = text.trim();
        if (t.isEmpty() || t.length() > 6 || !t.chars().allMatch(Character::isDigit)) {
            return -1;
        }
        int v = Integer.parseInt(t);
        return v >= min && v <= max ? v : -1;
    }

    /** A percentage 0..100 with at most one decimal ("5", "2.5", "100"), or -1. A comma is accepted as the decimal mark too. */
    public static double parsePercent(String text) {
        String t = text.trim().replace(',', '.');
        if (!t.matches("\\d{1,3}(\\.\\d)?")) {
            return -1;
        }
        double v = Double.parseDouble(t);
        return v <= 100 ? v : -1;
    }

    /** Percentage shown in a field: "5", "2.5" (never "5.0"). */
    public static String formatPercent(double percent) {
        double r = roundPercent(percent);
        return r == Math.rint(r) ? Long.toString((long) r) : Double.toString(r);
    }

    /** A percentage rounded to one decimal, the precision of the config screen's fields. */
    public static double roundPercent(double percent) {
        return Math.round(percent * 10) / 10.0;
    }

    /** A percentage as the fraction the file keeps, without binary noise (33.3 -> 0.333, not 0.33299999999999996). */
    public static double percentToFraction(double percent) {
        return BigDecimal.valueOf(percent).movePointLeft(2).doubleValue();
    }

    /** How to say a chance in words. NEVER (0%), ALWAYS (100%), MOST (over 50%), EXACT ("1 in every 20"), ABOUT ("about 1 in every 33"). */
    public enum ChanceKind { NEVER, ALWAYS, EXACT, ABOUT, MOST }

    public record Chance(ChanceKind kind, long oneIn) {}

    /**
      * Where an arrow key takes a slider: one pixel at a time until the value really moves in that direction (a single
      * pixel is usually rounded back to the same value). Returns {@code current} at the end of the slider.
     */
    public static double stepSlider(double current, int direction, double pixel,
                                    DoubleUnaryOperator toSlider, DoubleUnaryOperator fromSlider) {
        double position = Math.max(0, Math.min(1, toSlider.applyAsDouble(current)));
        while (direction > 0 ? position < 1 : position > 0) {
            position = Math.max(0, Math.min(1, position + direction * pixel));
            double value = fromSlider.applyAsDouble(position);
            if ((value - current) * direction > 1e-9) {
                return value;
            }
        }
        return current;
    }

    public static Chance chance(double percent) {
        if (percent <= 0) {
            return new Chance(ChanceKind.NEVER, 0);
        }
        if (percent >= 100) {
            return new Chance(ChanceKind.ALWAYS, 1);
        }
        if (percent > 50) {
            return new Chance(ChanceKind.MOST, 0); // "1 in every N" rounds to 1 or 2 here and misleads
        }
        double n = 100.0 / percent;
        long rounded = Math.round(n);
        return Math.abs(n - rounded) < 1e-9 ? new Chance(ChanceKind.EXACT, rounded) : new Chance(ChanceKind.ABOUT, rounded);
    }
}
