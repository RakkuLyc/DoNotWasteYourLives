package com.donotwasteyourlives;

import com.donotwasteyourlives.lives.LivesMath;
import net.neoforged.neoforge.common.ModConfigSpec;

/** The mod's options. The generated file is config/donotwasteyourlives-common.toml. */
public final class LivesConfig {
    public static final int MIN_LIVES = 1;
    public static final int MAX_LIVES = 15;
    public static final int DEFAULT_LIVES = 5;

    public static final ModConfigSpec SPEC;
    private static final ModConfigSpec.IntValue STARTING_LIVES;
    private static final ModConfigSpec.IntValue CAP_LIVES;
    private static final ModConfigSpec.DoubleValue HEART_CHEST_CHANCE;
    private static final ModConfigSpec.IntValue LAB_SPACING;
    private static final ModConfigSpec.IntValue BUNKER_SPACING;
    public static final double DEFAULT_HEART_CHANCE = 0.05;
    public static final int DEFAULT_LAB_SPACING = 640;
    public static final int DEFAULT_BUNKER_SPACING = 960;
    public static final int MIN_SPACING = 128;
    public static final int MAX_SPACING = 16000;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        STARTING_LIVES = b
            .comment("Lives each NEW player starts with (1 to 15). If it is higher than maxLives, maxLives is used instead.",
                     "Players who already joined keep their current lives.")
            .defineInRange("startingLives", DEFAULT_LIVES, MIN_LIVES, MAX_LIVES);
        CAP_LIVES = b
            .comment("The most lives anyone can hold (1 to 15). Hearts give lives up to this number, so it can be higher than startingLives.",
                     "Players who already have more than this are cut down to it immediately or on their next login.")
            .defineInRange("maxLives", DEFAULT_LIVES, MIN_LIVES, MAX_LIVES);
        HEART_CHEST_CHANCE = b
            .comment("Chance (0.0 to 1.0) that each structure chest contains a Beating Heart (+1 life).",
                     "Applies to the next loot roll, including unopened chests.")
            .defineInRange("heartChestChance", DEFAULT_HEART_CHANCE, 0.0, 1.0);
        LAB_SPACING = b
            .comment("Rarity of the Abandoned Laboratory: the world is divided into squares of this many blocks per side, and each square gets at most one lab",
                     "(it sits at a random spot inside its square; two labs are never closer than 40% of this value; a lab never starts within 6 chunks of a bunker:",
                     "its spot moves to the nearest free chunk of its square instead, and is only dropped if none is free, e.g. lab 128 with bunker 128).",
                     "Bigger = rarer. Default 640 (a 640 x 640 square = 40 chunks, 256 blocks minimum gap, about one lab per 410,000 blocks of area).",
                     "Rounded to the nearest chunk (16 blocks): 500 becomes 496. Range 128 to 16000.",
                     "Newly generated chunks follow the updated grid immediately,",
                     "so a new lab can appear near an old one.")
            .defineInRange("labSpacingBlocks", DEFAULT_LAB_SPACING, MIN_SPACING, MAX_SPACING);
        BUNKER_SPACING = b
            .comment("Rarity of the Underground Bunker, same rules as labSpacingBlocks. Default 960 (a 960 x 960 square = 60 chunks, 384 blocks minimum gap).",
                     "A bunker is never moved or dropped because of a lab (it still needs a valid biome). A lab that would start within 6 chunks of a bunker spot moves away inside its own square;",
                     "measured: no lab lost with the defaults or 500/500; 16% lost with 256/256; all labs lost with a bunker square of 128 and a lab square of 640 or 128.")
            .defineInRange("bunkerSpacingBlocks", DEFAULT_BUNKER_SPACING, MIN_SPACING, MAX_SPACING);
        SPEC = b.build();
    }

    private LivesConfig() {}

    /** Cap on lives: nobody goes past it. */
    public static int maxLives() {
        return CAP_LIVES.get();
    }

    /** Starting lives of a new player (never above the cap). */
    public static int startingLives() {
        return LivesMath.effectiveStart(STARTING_LIVES.get(), CAP_LIVES.get());
    }

    /** Side of the laboratory's square, in blocks. */
    public static int labSpacingBlocks() {
        return LAB_SPACING.get();
    }

    /** Side of the bunker's square, in blocks. */
    public static int bunkerSpacingBlocks() {
        return BUNKER_SPACING.get();
    }

    /** The stored startingLives, NOT capped by maxLives (the screen must show and keep what the file says). */
    public static int rawStartingLives() {
        return STARTING_LIVES.get();
    }

    /** The stored chance as a double (the float getter would turn 0.05 into 0.0500000007 if written back). */
    public static double rawHeartChestChance() {
        return HEART_CHEST_CHANCE.get();
    }

    private static int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }

    // Setters for the config screen: each changes one key in memory; save() writes the file once. Values outside the range are clamped.
    public static void setStartingLives(int v) {
        STARTING_LIVES.set(clamp(v, MIN_LIVES, MAX_LIVES));
    }

    public static void setMaxLives(int v) {
        CAP_LIVES.set(clamp(v, MIN_LIVES, MAX_LIVES));
    }

    public static void setHeartChestChance(double v) {
        HEART_CHEST_CHANCE.set(Math.max(0.0, Math.min(1.0, v)));
    }

    public static void setLabSpacing(int v) {
        LAB_SPACING.set(clamp(v, MIN_SPACING, MAX_SPACING));
    }

    public static void setBunkerSpacing(int v) {
        BUNKER_SPACING.set(clamp(v, MIN_SPACING, MAX_SPACING));
    }

    public static void save() {
        SPEC.save();
    }

    /** Stores both spacings (clamped to the spec's range) and writes the file. Only the GameTests use it: the config screen's Apply calls the per-key setters and then {@link #save()}. */
    public static void setSpacing(int labBlocks, int bunkerBlocks) {
        setSpacingInMemory(labBlocks, bunkerBlocks);
        SPEC.save();
    }

    /** Same, without writing the file (GameTests change the value for one check and put it back). */
    public static void setSpacingInMemory(int labBlocks, int bunkerBlocks) {
        setLabSpacing(labBlocks);
        setBunkerSpacing(bunkerBlocks);
    }

    public static float heartChestChance() {
        return HEART_CHEST_CHANCE.get().floatValue();
    }
}
