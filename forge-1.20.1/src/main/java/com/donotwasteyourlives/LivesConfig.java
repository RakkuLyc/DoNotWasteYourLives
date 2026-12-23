package com.donotwasteyourlives;

import com.donotwasteyourlives.lives.LivesMath;
import net.minecraftforge.common.ForgeConfigSpec;

/** The mod's options. The generated file is config/donotwasteyourlives-common.toml. */
public final class LivesConfig {
    public static final int MIN_LIVES = 1;
    public static final int MAX_LIVES = 15;
    public static final int DEFAULT_LIVES = 5;

    public static final ForgeConfigSpec SPEC;
    private static final ForgeConfigSpec.IntValue STARTING_LIVES;
    private static final ForgeConfigSpec.IntValue CAP_LIVES;
    private static final ForgeConfigSpec.DoubleValue HEART_CHEST_CHANCE;
    private static final ForgeConfigSpec.IntValue LAB_SPACING;
    private static final ForgeConfigSpec.IntValue BUNKER_SPACING;
    public static final double DEFAULT_HEART_CHANCE = 0.05;
    public static final int DEFAULT_LAB_SPACING = 640;
    public static final int DEFAULT_BUNKER_SPACING = 960;
    public static final int MIN_SPACING = 128;
    public static final int MAX_SPACING = 16000;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        STARTING_LIVES = b
            .comment("Lives each NEW player starts with (1 to 15). If it is higher than maxLives, maxLives is used instead.",
                     "Players who already joined keep their current lives.")
            .defineInRange("startingLives", DEFAULT_LIVES, MIN_LIVES, MAX_LIVES);
        CAP_LIVES = b
            .comment("The most lives anyone can hold (1 to 15). Hearts give lives up to this number, so it can be higher than startingLives.",
                     "Players who already have more than this are cut down to it immediately or on their next login.")
            .defineInRange("maxLives", DEFAULT_LIVES, MIN_LIVES, MAX_LIVES);
        HEART_CHEST_CHANCE = b
            .comment("Chance (0.0 to 1.0) that an eligible vanilla structure chest contains a Heart (+1 life).",
                     "Applies to the next loot roll, including unopened chests.")
            .defineInRange("heartChestChance", DEFAULT_HEART_CHANCE, 0.0, 1.0);
        LAB_SPACING = b
            .comment("Rarity of the Abandoned Laboratory: the world is divided into squares of this many blocks per side, and each square gets at most one lab",
                     "(it sits at a random spot inside its square; two labs are never closer than 40% of this value; a lab never starts within 4 chunks of a bunker:",
                     "its spot moves to the nearest free chunk of its square instead, and is only dropped if none is free, e.g. lab 128 with bunker 128).",
                     "Bigger = rarer. Default 640 (a 640 x 640 square = 40 chunks, 256 blocks minimum gap, about one lab per 410,000 blocks of area).",
                     "Rounded to the nearest chunk (16 blocks): 500 becomes 496. Range 128 to 16000.",
                     "Newly generated chunks follow the updated grid immediately,",
                     "so a new lab can appear near an old one.")
            .defineInRange("labSpacingBlocks", DEFAULT_LAB_SPACING, MIN_SPACING, MAX_SPACING);
        BUNKER_SPACING = b
            .comment("Rarity of the Underground Bunker, same rules as labSpacingBlocks. Default 960 (a 960 x 960 square = 60 chunks, 384 blocks minimum gap).",
                     "A bunker is never moved or dropped because of a lab (it still needs a valid biome). A lab that would start within 4 chunks of a bunker spot moves away inside its own square;",
                     "measured: no lab lost with the defaults, 500/500 or 256/256; 0.3% with lab 640 + bunker 128; all labs lost only with lab 128 + bunker 128.")
            .defineInRange("bunkerSpacingBlocks", DEFAULT_BUNKER_SPACING, MIN_SPACING, MAX_SPACING);
        SPEC = b.build();
    }

    // A file reload clears and repopulates the Forge config. Generation must never
    // read a missing key as its default halfway through that operation.
    public record Spacing(int lab, int bunker) {}
    private static volatile Spacing spacing = new Spacing(DEFAULT_LAB_SPACING, DEFAULT_BUNKER_SPACING);

    // A synchronous simulation must not change the grid used by world-generation
    // workers, or be interrupted by a delayed file notification.
    private static final ThreadLocal<Spacing> simulation = new ThreadLocal<>();

    // Same idea for the lives. A reload empties Forge's config before refilling it, and ConfigValue.get()
    // caches whatever it reads meanwhile: a transient default maxLives would permanently cut players.
    // So the pair is published from a complete, valid file, and then kept current by the setters.
    // It is null until the first such read, and Forge's values are used meanwhile.
    private record Lives(int starting, int max) {}
    private static volatile Lives lives;

    private static Lives lives() {
        Lives current = lives;
        return current != null ? current : new Lives(STARTING_LIVES.get(), CAP_LIVES.get());
    }

    public static Spacing spacing() {
        Spacing local = simulation.get();
        return local == null ? spacing : local;
    }

    private LivesConfig() {}

    /** Cap on lives: nobody goes past it. */
    public static int maxLives() {
        return lives().max();
    }

    /** Starting lives of a new player (never above the cap). */
    public static int startingLives() {
        Lives current = lives();
        return LivesMath.effectiveStart(current.starting(), current.max());
    }

    /** Side of the laboratory's square, in blocks. */
    public static int labSpacingBlocks() {
        return spacing().lab();
    }

    /** Side of the bunker's square, in blocks. */
    public static int bunkerSpacingBlocks() {
        return spacing().bunker();
    }

    /** The stored startingLives, NOT capped by maxLives (the screen must show and keep what the file says). */
    public static int rawStartingLives() {
        return lives().starting();
    }

    /** The stored chance as a double (the float getter would turn 0.05 into 0.0500000007 if written back). */
    public static double rawHeartChestChance() {
        return HEART_CHEST_CHANCE.get();
    }

    private static int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }

    // Forge file-backed setters can auto-save immediately.
    // Synchronized like CommonConfigReload.check(), so an older file read cannot overwrite a new value.
    public static synchronized void setStartingLives(int v) {
        int next = clamp(v, MIN_LIVES, MAX_LIVES);
        STARTING_LIVES.set(next);
        Lives current = lives;
        if (current != null) lives = new Lives(next, current.max());
    }

    public static synchronized void setMaxLives(int v) {
        int next = clamp(v, MIN_LIVES, MAX_LIVES);
        CAP_LIVES.set(next);
        Lives current = lives;
        if (current != null) lives = new Lives(current.starting(), next);
    }

    public static void setHeartChestChance(double v) {
        HEART_CHEST_CHANCE.set(Math.max(0.0, Math.min(1.0, v)));
    }

    public static void save() {
        SPEC.save();
    }

    /** Publish the pair only after both file-backed values have been updated. */
    public static synchronized void setSpacing(int labBlocks, int bunkerBlocks) {
        Spacing next = checkedSpacing(labBlocks, bunkerBlocks);
        if (next.lab() != spacing.lab()) LAB_SPACING.set(next.lab());
        if (next.bunker() != spacing.bunker()) BUNKER_SPACING.set(next.bunker());
        spacing = next;
    }

    private static Spacing checkedSpacing(int lab, int bunker) {
        return new Spacing(clamp(lab, MIN_SPACING, MAX_SPACING), clamp(bunker, MIN_SPACING, MAX_SPACING));
    }

    static void loadLives(int starting, int max) {
        lives = new Lives(starting, max);
    }

    static void loadSpacing(int labBlocks, int bunkerBlocks) {
        spacing = checkedSpacing(labBlocks, bunkerBlocks);
    }

    public static void withSimulationSpacing(int lab, int bunker, Runnable comparison) {
        Spacing previous = simulation.get();
        simulation.set(checkedSpacing(lab, bunker));
        try {
            comparison.run();
        } finally {
            if (previous == null) simulation.remove();
            else simulation.set(previous);
        }
    }

    public static float heartChestChance() {
        return HEART_CHEST_CHANCE.get().floatValue();
    }
}
