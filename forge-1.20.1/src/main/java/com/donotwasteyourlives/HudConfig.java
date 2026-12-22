package com.donotwasteyourlives;

import net.minecraftforge.common.ForgeConfigSpec;

/**
  * Position, size and opacity of the lives counter (client only; file config/donotwasteyourlives-client.toml).
  * Position: fractions of the free screen space (0 = left/top, 1 = right/bottom). Size: 1.0 = the original drawing. Opacity: 1.0 = solid.
  * It imports nothing exclusive to the client.
 */
public final class HudConfig {
    /** Limits of {@code hudScale}; the config screen and the layout maths read them from here. */
    public static final double MIN_SCALE = 0.5;
    public static final double MAX_SCALE = 3.0;

    public static final ForgeConfigSpec SPEC;
    private static final ForgeConfigSpec.DoubleValue X;
    private static final ForgeConfigSpec.DoubleValue Y;
    private static final ForgeConfigSpec.DoubleValue SCALE;
    private static final ForgeConfigSpec.DoubleValue OPACITY;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.comment("Position of the lives counter, as a fraction of the free screen space.",
                  "Easier to change in game: press the 'Move lives counter' key (default J).");
        X = b.defineInRange("hudX", 0.0, 0.0, 1.0);
        Y = b.defineInRange("hudY", 0.0, 0.0, 1.0);
        b.comment("Size of the lives counter (1.0 = normal) and how solid it is (1.0 = solid, 0.0 = invisible).");
        SCALE = b.defineInRange("hudScale", 1.0, MIN_SCALE, MAX_SCALE);
        OPACITY = b.defineInRange("hudOpacity", 1.0, 0.0, 1.0);
        SPEC = b.build();
    }

    private HudConfig() {}

    private static double clamp01(double v) {
        return Math.max(0, Math.min(1, v));
    }

    public static double x() {
        return X.get();
    }

    public static double y() {
        return Y.get();
    }

    public static double scale() {
        return SCALE.get();
    }

    public static double opacity() {
        return OPACITY.get();
    }

    /** Changes the size in memory only (see {@link #set}). */
    public static void setScale(double scale) {
        SCALE.set(Math.max(MIN_SCALE, Math.min(MAX_SCALE, scale)));
    }

    /** Changes the opacity in memory only (see {@link #set}). */
    public static void setOpacity(double opacity) {
        OPACITY.set(clamp01(opacity));
    }

    /** Changes the position in memory only (the config screen writes the file once, with {@link #saveFile()}). */
    public static void set(double x, double y) {
        X.set(clamp01(x));
        Y.set(clamp01(y));
    }

    public static void saveFile() {
        SPEC.save();
    }

    /** Stores the position and writes the file. */
    public static void save(double x, double y) {
        set(x, y);
        saveFile();
    }
}
