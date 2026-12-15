package com.donotwasteyourlives.gametest;

import com.donotwasteyourlives.DoNotWasteYourLives;
import com.donotwasteyourlives.LivesConfig;
import com.donotwasteyourlives.worldgen.ConfigurableSpreadPlacement;
import com.donotwasteyourlives.worldgen.SpreadMath;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterLists;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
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
    private static final int EXCL = com.donotwasteyourlives.worldgen.RaritySimulator.EXCLUSION_CHUNKS;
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

    /** Only measures and records (does not fail): what fraction of the bunker candidates falls EXCLUSION_CHUNKS chunks or less from a laboratory candidate, for each laboratory size. */
    @GameTest(template = TEMPLATE)
    public static void measureBunkerSuppressionByLabSpacing(GameTestHelper helper) {
        RandomSpreadStructurePlacement bunker = new RandomSpreadStructurePlacement(60, 24, RandomSpreadType.LINEAR, BUNKER_SALT);
        int[] labBlocks = {640, 500, 400, 300, 256, 200, 128};
        StringBuilder out = new StringBuilder("[SPREAD-MEASURE] bunker 960 blocks, exclusion " + com.donotwasteyourlives.worldgen.RaritySimulator.EXCLUSION_CHUNKS + " chunks, blocked share by lab square:");
        for (int blocks : labBlocks) {
            int spacing = SpreadMath.spacingChunks(blocks);
            RandomSpreadStructurePlacement lab = new RandomSpreadStructurePlacement(spacing, SpreadMath.separationChunks(spacing), RandomSpreadType.LINEAR, LAB_SALT);
            int total = 0, blocked = 0;
            for (long seed : new long[] {1L, 123456789L, -987654321L}) {
                for (int rx = -60; rx < 60; rx++) {
                    for (int rz = -60; rz < 60; rz++) {
                        ChunkPos c = bunker.getPotentialStructureChunk(seed, rx * 60, rz * 60);
                        total++;
                        boolean hit = false;
                        for (int dx = -EXCL; dx <= EXCL && !hit; dx++) {
                            for (int dz = -EXCL; dz <= EXCL && !hit; dz++) {
                                ChunkPos l = lab.getPotentialStructureChunk(seed, c.x + dx, c.z + dz);
                                hit = l.x == c.x + dx && l.z == c.z + dz;
                            }
                        }
                        if (hit) {
                            blocked++;
                        }
                    }
                }
            }
            out.append(String.format(" %d->%.0f%%", blocks, 100.0 * blocked / total));
        }
        System.out.println(out);
        helper.succeed();
    }

    /**
      * Measures alternative B: the bunker would only be blocked by laboratory points that can really spawn (biome of the has_abandoned_lab list,
      * seen at sea level, 63, at the centre of the chunk). Uses the default world's biome generator with fixed seeds. Only records, does not fail.
     */
    @GameTest(template = TEMPLATE, timeoutTicks = 2400)
    public static void measureAlternativeBOnlyCountLabsInValidBiomes(GameTestHelper helper) {
        var access = helper.getLevel().registryAccess();
        var list = access.registryOrThrow(Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST)
            .getHolderOrThrow(MultiNoiseBiomeSourceParameterLists.OVERWORLD);
        MultiNoiseBiomeSource source = MultiNoiseBiomeSource.createFromPreset(list);
        TagKey<Biome> valid = TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(DoNotWasteYourLives.MOD_ID, "has_abandoned_lab"));
        RandomSpreadStructurePlacement bunker = new RandomSpreadStructurePlacement(60, 24, RandomSpreadType.LINEAR, BUNKER_SALT);
        int[] labBlocks = {640, 500, 400, 300, 256, 200, 128};
        long[] seeds = {1L, 123456789L, -987654321L};
        int[] total = new int[labBlocks.length], blockedNow = new int[labBlocks.length], blockedB = new int[labBlocks.length];
        int[] labHits = new int[labBlocks.length], labHitsValid = new int[labBlocks.length];
        int bunkerSpots = 0, bunkerSpotsValid = 0;
        for (long seed : seeds) {
            Climate.Sampler sampler = RandomState.create(access.asGetterLookup(), NoiseGeneratorSettings.OVERWORLD, seed).sampler();
            for (int rx = -45; rx < 45; rx++) {
                for (int rz = -45; rz < 45; rz++) {
                    ChunkPos c = bunker.getPotentialStructureChunk(seed, rx * 60, rz * 60);
                    bunkerSpots++;
                    if (validAt(source, sampler, valid, c)) {
                        bunkerSpotsValid++;
                    }
                    for (int i = 0; i < labBlocks.length; i++) {
                        int spacing = SpreadMath.spacingChunks(labBlocks[i]);
                        RandomSpreadStructurePlacement lab = new RandomSpreadStructurePlacement(spacing, SpreadMath.separationChunks(spacing), RandomSpreadType.LINEAR, LAB_SALT);
                        total[i]++;
                        boolean any = false, anyValid = false;
                        for (int dx = -EXCL; dx <= EXCL; dx++) {
                            for (int dz = -EXCL; dz <= EXCL; dz++) {
                                ChunkPos l = lab.getPotentialStructureChunk(seed, c.x + dx, c.z + dz);
                                if (l.x == c.x + dx && l.z == c.z + dz) {
                                    any = true;
                                    labHits[i]++;
                                    if (validAt(source, sampler, valid, l)) {
                                        anyValid = true;
                                        labHitsValid[i]++;
                                    }
                                }
                            }
                        }
                        blockedNow[i] += any ? 1 : 0;
                        blockedB[i] += anyValid ? 1 : 0;
                    }
                }
            }
        }
        StringBuilder out = new StringBuilder(String.format("[SPREAD-MEASURE-B] %d bunker spots (3 seeds), %.0f%% of them in a valid biome. lab square -> bunker spots lost: now / with B; lab spots in the window that are in a valid biome:",
            bunkerSpots, 100.0 * bunkerSpotsValid / bunkerSpots));
        for (int i = 0; i < labBlocks.length; i++) {
            out.append(String.format(" [%d: %.0f%% / %.0f%%, valid %.0f%%]", labBlocks[i], 100.0 * blockedNow[i] / total[i], 100.0 * blockedB[i] / total[i],
                labHits[i] == 0 ? 0.0 : 100.0 * labHitsValid[i] / labHits[i]));
        }
        System.out.println(out);
        helper.succeed();
    }

    /** Measures alternative C: with the priority inverted, what fraction of the LABORATORY points falls EXCLUSION_CHUNKS chunks or less from a bunker point. */
    @GameTest(template = TEMPLATE)
    public static void measureAlternativeCLabsLostNearBunkers(GameTestHelper helper) {
        int[] labBlocks = {640, 500, 400, 300, 256, 200, 128};
        int[] bunkerBlocks = {960, 500};
        StringBuilder out = new StringBuilder("[SPREAD-MEASURE-C] lab spots lost near a bunker spot (any bunker spot counted, even in ocean):");
        for (int bb : bunkerBlocks) {
            int bs = SpreadMath.spacingChunks(bb);
            RandomSpreadStructurePlacement bunker = new RandomSpreadStructurePlacement(bs, SpreadMath.separationChunks(bs), RandomSpreadType.LINEAR, BUNKER_SALT);
            out.append(" bunker ").append(bb).append(":");
            for (int lb : labBlocks) {
                int ls = SpreadMath.spacingChunks(lb);
                RandomSpreadStructurePlacement lab = new RandomSpreadStructurePlacement(ls, SpreadMath.separationChunks(ls), RandomSpreadType.LINEAR, LAB_SALT);
                int total = 0, lost = 0;
                for (long seed : new long[] {1L, 123456789L, -987654321L}) {
                    int regions = Math.max(40, 2400 / ls);
                    for (int rx = -regions; rx < regions; rx++) {
                        for (int rz = -regions; rz < regions; rz++) {
                            ChunkPos c = lab.getPotentialStructureChunk(seed, rx * ls, rz * ls);
                            total++;
                            boolean hit = false;
                            for (int dx = -EXCL; dx <= EXCL && !hit; dx++) {
                                for (int dz = -EXCL; dz <= EXCL && !hit; dz++) {
                                    ChunkPos b = bunker.getPotentialStructureChunk(seed, c.x + dx, c.z + dz);
                                    hit = b.x == c.x + dx && b.z == c.z + dz;
                                }
                            }
                            lost += hit ? 1 : 0;
                        }
                    }
                }
                out.append(String.format(" [lab %d: %.1f%%]", lb, 100.0 * lost / total));
            }
        }
        System.out.println(out);
        helper.succeed();
    }

    private static boolean validAt(MultiNoiseBiomeSource source, Climate.Sampler sampler, TagKey<Biome> valid, ChunkPos c) {
        return source.getNoiseBiome(QuartPos.fromBlock(c.getMiddleBlockX()), QuartPos.fromBlock(63), QuartPos.fromBlock(c.getMiddleBlockZ()), sampler).is(valid);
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
