package com.donotwasteyourlives.worldgen;

import com.donotwasteyourlives.LivesConfig;

/**
 * Ready-made pairs of lab and bunker spacing (blocks) offered by the Structures page of the config screen. A preset is only a shortcut for
 * the two config values: nothing about it is stored, the page works out which preset (if any) the current values match.
 * No game classes (tested in JUnit).
 */
public enum RarityPreset {
    COMMON("common", 320, 480),
    RARE("rare", LivesConfig.DEFAULT_LAB_SPACING, LivesConfig.DEFAULT_BUNKER_SPACING),
    VERY_RARE("very_rare", 1280, 1920);

    private final String id;
    private final int lab, bunker;

    RarityPreset(String id, int lab, int bunker) {
        this.id = id;
        this.lab = lab;
        this.bunker = bunker;
    }

    /** Language key suffix, e.g. "very_rare". */
    public String id() {
        return id;
    }

    public int lab() {
        return lab;
    }

    public int bunker() {
        return bunker;
    }

    /** True for the preset that holds the mod's default values. */
    public boolean isDefault() {
        return lab == LivesConfig.DEFAULT_LAB_SPACING && bunker == LivesConfig.DEFAULT_BUNKER_SPACING;
    }

    /** The preset with exactly these two values, or null (a manual setting). */
    public static RarityPreset match(int labBlocks, int bunkerBlocks) {
        for (RarityPreset p : values()) {
            if (p.lab == labBlocks && p.bunker == bunkerBlocks) {
                return p;
            }
        }
        return null;
    }
}
