package com.donotwasteyourlives;

import java.math.BigDecimal;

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

    /** How to say a chance in words. NEVER (0%), ALWAYS (100%), EXACT ("1 in every 20"), ABOUT ("about 1 in every 33"). */
    public enum ChanceKind { NEVER, ALWAYS, EXACT, ABOUT }

    public record Chance(ChanceKind kind, long oneIn) {}

    public static Chance chance(double percent) {
        if (percent <= 0) {
            return new Chance(ChanceKind.NEVER, 0);
        }
        if (percent >= 100) {
            return new Chance(ChanceKind.ALWAYS, 1);
        }
        double n = 100.0 / percent;
        long rounded = Math.round(n);
        return Math.abs(n - rounded) < 1e-9 ? new Chance(ChanceKind.EXACT, rounded) : new Chance(ChanceKind.ABOUT, rounded);
    }
}
