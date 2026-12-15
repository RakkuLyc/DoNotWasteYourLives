package com.donotwasteyourlives.gametest;

import com.donotwasteyourlives.DoNotWasteYourLives;
import com.donotwasteyourlives.worldgen.LabRelocation;
import com.donotwasteyourlives.worldgen.RaritySimulator;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The lab relocation ({@link LabRelocation}, used by the mod since 2026-12-15) over 3 seeds and many spacing pairs: labs lost without vs
 * with it, the shift, both distance guarantees (fails if a moved lab is near a bunker or two labs come closer than the separation) and the cost.
 */
@GameTestHolder(DoNotWasteYourLives.MOD_ID)
@PrefixGameTestTemplate(false)
public final class LabRelocationGameTests {

    private LabRelocationGameTests() {}

    static boolean nearBunker(long seed, RandomSpreadStructurePlacement bunker, int x, int z) {
        return LabRelocation.nearBunker(seed, bunker, x, z);
    }

    /** The relocated spot, or null if the lab is still dropped (no free chunk). Uses the mod's real rule. */
    static ChunkPos relocated(long seed, RandomSpreadStructurePlacement lab, RandomSpreadStructurePlacement bunker, int rx, int rz) {
        ChunkPos p = LabRelocation.labSpot(seed, lab, bunker, rx * lab.spacing(), rz * lab.spacing());
        return nearBunker(seed, bunker, p.x, p.z) ? null : p;
    }

    @GameTest(template = "empty", timeoutTicks = 2400)
    public static void measureLabRelocation(GameTestHelper helper) {
        int[][] pairs = {{640, 960}, {500, 960}, {500, 500}, {256, 256}, {640, 128}, {128, 960}, {128, 128}, {16000, 960}, {960, 640}, {320, 480}, {1280, 1920}, {640, 192}, {640, 256}, {640, 384}};
        long[] seeds = {1L, 123456789L, -987654321L};
        StringBuilder out = new StringBuilder("[RELOCATE] lab/bunker: spots, lost now -> lost with relocation, mean/max shift (blocks), min lab-lab gap vs separation (chunks), min lab-bunker distance (chunks):");
        for (int[] pair : pairs) {
            RandomSpreadStructurePlacement lab = RaritySimulator.grid(pair[0], RaritySimulator.LAB_SALT);
            RandomSpreadStructurePlacement bunker = RaritySimulator.grid(pair[1], RaritySimulator.BUNKER_SALT);
            int ls = lab.spacing();
            int n = Math.max(20, Math.min(120, 6000 / ls));
            long total = 0, lostNow = 0, lostAfter = 0, moved = 0;
            double shiftSum = 0, shiftMax = 0;
            int minGap = Integer.MAX_VALUE, minBunker = Integer.MAX_VALUE;
            for (long seed : seeds) {
                ChunkPos[][] grid = new ChunkPos[n][n];
                for (int i = 0; i < n; i++) {
                    for (int j = 0; j < n; j++) {
                        int rx = i - n / 2, rz = j - n / 2;
                        ChunkPos orig = lab.getPotentialStructureChunk(seed, rx * ls, rz * ls);
                        ChunkPos r = relocated(seed, lab, bunker, rx, rz);
                        total++;
                        boolean wasNear = nearBunker(seed, bunker, orig.x, orig.z);
                        lostNow += wasNear ? 1 : 0;
                        if (r == null) {
                            lostAfter++;
                            continue;
                        }
                        check(helper, !nearBunker(seed, bunker, r.x, r.z), "relocated lab still near a bunker");
                        if (wasNear) {
                            moved++;
                            double s = 16 * Math.sqrt(Math.pow(r.x - orig.x, 2) + Math.pow(r.z - orig.z, 2));
                            shiftSum += s;
                            shiftMax = Math.max(shiftMax, s);
                        }
                        grid[i][j] = r;
                    }
                }
                // minimum gap (Chebyshev, chunks) between labs of neighbouring regions, and to the nearest bunker spot
                for (int i = 0; i < n; i++) {
                    for (int j = 0; j < n; j++) {
                        ChunkPos a = grid[i][j];
                        if (a == null) {
                            continue;
                        }
                        for (int di = 0; di <= 1; di++) {
                            for (int dj = -1; dj <= 1; dj++) {
                                if ((di == 0 && dj <= 0) || i + di >= n || j + dj < 0 || j + dj >= n || grid[i + di][j + dj] == null) {
                                    continue;
                                }
                                ChunkPos b = grid[i + di][j + dj];
                                minGap = Math.min(minGap, Math.max(Math.abs(a.x - b.x), Math.abs(a.z - b.z)));
                            }
                        }
                        int bs = bunker.spacing();
                        for (int qx = Math.floorDiv(a.x, bs) - 1; qx <= Math.floorDiv(a.x, bs) + 1; qx++) {
                            for (int qz = Math.floorDiv(a.z, bs) - 1; qz <= Math.floorDiv(a.z, bs) + 1; qz++) {
                                ChunkPos b = bunker.getPotentialStructureChunk(seed, qx * bs, qz * bs);
                                minBunker = Math.min(minBunker, Math.max(Math.abs(a.x - b.x), Math.abs(a.z - b.z)));
                            }
                        }
                    }
                }
            }
            check(helper, minGap == Integer.MAX_VALUE || minGap > lab.separation(), "two labs closer than the separation for " + pair[0] + "/" + pair[1]);
            check(helper, minBunker == Integer.MAX_VALUE || minBunker > RaritySimulator.EXCLUSION_CHUNKS, "a lab within " + RaritySimulator.EXCLUSION_CHUNKS + " chunks of a bunker for " + pair[0] + "/" + pair[1]);
            if (pair[0] == 640 && pair[1] == 960) {
                check(helper, lostAfter == 0, "labs still lost with the default spacings: " + lostAfter);
            }
            out.append(String.format(" [%d/%d: %d, lost %.1f%% -> %.2f%%, shift %.0f/%.0f, gap %d (sep %d), bunker >= %d]", pair[0], pair[1], total,
                100.0 * lostNow / total, 100.0 * lostAfter / total, moved == 0 ? 0 : shiftSum / moved, shiftMax, minGap, lab.separation(), minBunker));
        }
        System.out.println(out);

        // Cost: the game asks for the spot of a region once per chunk it generates; time 200,000 calls with and without relocation (640/960).
        RandomSpreadStructurePlacement lab = RaritySimulator.grid(640, RaritySimulator.LAB_SALT);
        RandomSpreadStructurePlacement bunker = RaritySimulator.grid(960, RaritySimulator.BUNKER_SALT);
        long sink = 0;
        long t0 = System.nanoTime();
        for (int k = 0; k < 200_000; k++) {
            sink += lab.getPotentialStructureChunk(1L, (k % 400) * 40, (k / 400) * 40).x;
        }
        long t1 = System.nanoTime();
        for (int k = 0; k < 200_000; k++) {
            ChunkPos r = relocated(1L, lab, bunker, k % 400, k / 400);
            sink += r == null ? 0 : r.x;
        }
        long t2 = System.nanoTime();
        System.out.println(String.format("[RELOCATE-COST] 200,000 calls: plain %.0f ns/call, with relocation %.0f ns/call (sink %d)",
            (t1 - t0) / 200_000.0, (t2 - t1) / 200_000.0, sink));

        helper.succeed();
    }

    private static void check(GameTestHelper helper, boolean ok, String message) {
        if (!ok) {
            helper.fail(message);
            throw new IllegalStateException(message);
        }
    }
}
