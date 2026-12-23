package com.donotwasteyourlives.gametest;

import com.donotwasteyourlives.DoNotWasteYourLives;
import com.donotwasteyourlives.LivesConfig;
import com.donotwasteyourlives.worldgen.ConfigurableSpreadPlacement;
import com.donotwasteyourlives.worldgen.SpreadMath;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The rarity (square size) comes from the configuration and reaches the loaded structure set. */
@GameTestHolder(DoNotWasteYourLives.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SpreadGameTests {
    private static final String TEMPLATE = "empty";
    private static final int LAB_SALT = 1884520731;
    private static final int BUNKER_SALT = 1597730843;

    private SpreadGameTests() {}

    private static StructurePlacement placement(GameTestHelper helper, String name) {
        StructureSet set = helper.getLevel().registryAccess().registryOrThrow(Registries.STRUCTURE_SET)
            .get(ResourceLocation.fromNamespaceAndPath(DoNotWasteYourLives.MOD_ID, name));
        if (set == null) {
            helper.fail("structure set not found: " + name);
            throw new IllegalStateException();
        }
        return set.placement();
    }

    @GameTest(template = TEMPLATE)
    public static void spreadSizesComeFromTheConfig(GameTestHelper helper) {
        int labBlocks = LivesConfig.labSpacingBlocks();
        int bunkerBlocks = LivesConfig.bunkerSpacingBlocks();
        check(helper, placement(helper, "abandoned_lab") instanceof ConfigurableSpreadPlacement, "lab placement is not the configurable type");
        RandomSpreadStructurePlacement lab = (RandomSpreadStructurePlacement) placement(helper, "abandoned_lab");
        RandomSpreadStructurePlacement bunker = (RandomSpreadStructurePlacement) placement(helper, "underground_bunker");
        int labSpacing = SpreadMath.spacingChunks(labBlocks);
        int bunkerSpacing = SpreadMath.spacingChunks(bunkerBlocks);
        check(helper, lab.spacing() == labSpacing && lab.separation() == SpreadMath.separationChunks(labSpacing),
            "lab spacing/separation " + lab.spacing() + "/" + lab.separation() + " for config " + labBlocks);
        check(helper, bunker.spacing() == bunkerSpacing && bunker.separation() == SpreadMath.separationChunks(bunkerSpacing),
            "bunker spacing/separation " + bunker.spacing() + "/" + bunker.separation() + " for config " + bunkerBlocks);
        System.out.println("[SPREAD] config lab=" + labBlocks + " bunker=" + bunkerBlocks + " -> lab " + lab.spacing() + "/" + lab.separation()
            + " bunker " + bunker.spacing() + "/" + bunker.separation());
        helper.succeed();
    }

    /** Only valid with the default configuration: the candidate POINTS must be identical to the game's "random_spread" with the old JSON numbers. Does not cover the exclusion zone (which moved: see exclusionZoneBelongsToTheLabNotTheBunker). */
    @GameTest(template = TEMPLATE)
    public static void defaultsMatchTheOldVanillaPlacementExactly(GameTestHelper helper) {
        if (LivesConfig.labSpacingBlocks() != LivesConfig.DEFAULT_LAB_SPACING || LivesConfig.bunkerSpacingBlocks() != LivesConfig.DEFAULT_BUNKER_SPACING) {
            System.out.println("[SPREAD] non-default config: identity test skipped");
            helper.succeed();
            return;
        }
        RandomSpreadStructurePlacement oldBunker = new RandomSpreadStructurePlacement(60, 24, RandomSpreadType.LINEAR, BUNKER_SALT);
        // The lab equals the old vanilla spot except where that spot is near a bunker: there it must be the relocated spot (LabRelocation).
        compare(helper, (RandomSpreadStructurePlacement) placement(helper, "abandoned_lab"),
            new RandomSpreadStructurePlacement(40, 16, RandomSpreadType.LINEAR, LAB_SALT), oldBunker, "lab");
        compare(helper, (RandomSpreadStructurePlacement) placement(helper, "underground_bunker"), oldBunker, null, "bunker");
        helper.succeed();
    }

    /**
     * Bunkers are never blocked by labs; a lab never starts within EXCLUSION_CHUNKS chunks of a bunker spot: its spot moves away (LabRelocation) and the moved
     * spot is accepted by the game (isStructureChunk with the real generator state).
     */
    @GameTest(template = TEMPLATE)
    public static void labsMoveAwayFromBunkersAndBunkersStay(GameTestHelper helper) {
        var level = helper.getLevel();
        var state = level.getChunkSource().getGeneratorState();
        long seed = state.getLevelSeed();
        StructurePlacement labP = placement(helper, "abandoned_lab");
        StructurePlacement bunkerP = placement(helper, "underground_bunker");
        RandomSpreadStructurePlacement lab = (RandomSpreadStructurePlacement) labP;
        RandomSpreadStructurePlacement bunker = (RandomSpreadStructurePlacement) bunkerP;
        RandomSpreadStructurePlacement plainLab = new RandomSpreadStructurePlacement(lab.spacing(), lab.separation(), RandomSpreadType.LINEAR, LAB_SALT);
        int bunkerSpots = 0, labSpots = 0, moved = 0;
        int ls = lab.spacing();
        for (int rx = -40; rx < 40; rx++) {
            for (int rz = -40; rz < 40; rz++) {
                ChunkPos b = bunker.getPotentialStructureChunk(seed, rx * bunker.spacing(), rz * bunker.spacing());
                check(helper, bunkerP.isStructureChunk(state, b.x, b.z), "bunker spot " + b + " was blocked");
                bunkerSpots++;
                ChunkPos l = lab.getPotentialStructureChunk(seed, rx * ls, rz * ls);
                ChunkPos plain = plainLab.getPotentialStructureChunk(seed, rx * ls, rz * ls);
                check(helper, Math.floorDiv(l.x, ls) == rx && Math.floorDiv(l.z, ls) == rz, "lab spot " + l + " left its region");
                check(helper, Math.floorMod(l.x, ls) < ls - lab.separation() && Math.floorMod(l.z, ls) < ls - lab.separation(), "lab spot " + l + " outside the offsets");
                check(helper, labP.isStructureChunk(state, l.x, l.z), "lab spot " + l + " (vanilla " + plain + ") is refused by the game");
                labSpots++;
                moved += l.equals(plain) ? 0 : 1;
            }
        }
        System.out.println("[SPREAD] relocation: " + bunkerSpots + " bunker spots never blocked; " + labSpots + " lab spots all accepted, " + moved + " of them moved away from a bunker");
        check(helper, moved > 0, "no lab spot needed to move: the test did not cover the case");
        helper.succeed();
    }

    private static void compare(GameTestHelper helper, RandomSpreadStructurePlacement actual, RandomSpreadStructurePlacement expected,
                                RandomSpreadStructurePlacement bunker, String name) {
        int checked = 0, moved = 0;
        for (long seed : new long[] {1L, 123456789L, -987654321L}) {
            for (int x = -150; x <= 150; x += 7) {
                for (int z = -150; z <= 150; z += 9) {
                    ChunkPos a = actual.getPotentialStructureChunk(seed, x, z);
                    ChunkPos e = bunker == null ? expected.getPotentialStructureChunk(seed, x, z)
                        : com.donotwasteyourlives.worldgen.LabRelocation.labSpot(seed, expected, bunker, x, z);
                    check(helper, a.equals(e), name + " differs at seed " + seed + " region " + x + "," + z + ": " + a + " vs " + e);
                    moved += e.equals(expected.getPotentialStructureChunk(seed, x, z)) ? 0 : 1;
                    checked++;
                }
            }
        }
        System.out.println("[SPREAD] " + name + ": " + checked + " positions identical to the old vanilla placement (" + moved + " of them moved away from a bunker)");
    }

    private static void check(GameTestHelper helper, boolean condition, String message) {
        if (!condition) {
            helper.fail(message);
            throw new IllegalStateException(message);
        }
    }
}
