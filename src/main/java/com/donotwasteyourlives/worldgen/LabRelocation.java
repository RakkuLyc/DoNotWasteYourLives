package com.donotwasteyourlives.worldgen;

import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;

/**
 * A lab never shares space with a bunker: the lab's exclusion zone forbids a lab start within {@link RaritySimulator#EXCLUSION_CHUNKS} chunks
 * (Chebyshev distance) of a bunker spot. Instead of losing that lab, its spot is moved to the nearest free chunk of its OWN region, inside the
 * normal offsets (0 .. spacing - separation - 1), so the minimum gap between labs still holds and bunkers are never touched.
 * Search: rings 1..{@link #MAX_RING} around the original spot, nearest by straight distance, ties by scan order (dx, then dz, ascending).
 * If no free chunk exists (e.g. lab 128 + bunker 128) the original spot is kept and the exclusion zone drops it, as before.
 * Pure maths on the game's own grid classes: used by {@link ConfigurableSpreadPlacement} (generation, /locate) and {@link RaritySimulator} (preview).
 */
public final class LabRelocation {
    public static final int MAX_RING = 16;

    private LabRelocation() {}

    /** True if a bunker spot lies within the exclusion distance of chunk (x, z). */
    public static boolean nearBunker(long seed, RandomSpreadStructurePlacement bunker, int x, int z) {
        int e = RaritySimulator.EXCLUSION_CHUNKS;
        int bs = bunker.spacing();
        for (int qx = Math.floorDiv(x - e, bs); qx <= Math.floorDiv(x + e, bs); qx++) {
            for (int qz = Math.floorDiv(z - e, bs); qz <= Math.floorDiv(z + e, bs); qz++) {
                ChunkPos b = bunker.getPotentialStructureChunk(seed, qx * bs, qz * bs);
                if (Math.abs(b.x - x) <= e && Math.abs(b.z - z) <= e) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * The lab spot of the region that contains chunk (x, z): the vanilla spot, or the nearest free chunk of the region if the vanilla spot is
     * near a bunker (the vanilla spot again if none is free).
     */
    public static ChunkPos labSpot(long seed, RandomSpreadStructurePlacement lab, RandomSpreadStructurePlacement bunker, int x, int z) {
        ChunkPos p = lab.getPotentialStructureChunk(seed, x, z);
        if (!nearBunker(seed, bunker, p.x, p.z)) {
            return p;
        }
        int ls = lab.spacing();
        int minX = Math.floorDiv(x, ls) * ls, minZ = Math.floorDiv(z, ls) * ls;
        int range = ls - lab.separation();
        int maxX = minX + range - 1, maxZ = minZ + range - 1;
        // The bunker spots that can touch any allowed cell of this region (usually 1 to 4), computed once.
        int e = RaritySimulator.EXCLUSION_CHUNKS, bs = bunker.spacing();
        int qx0 = Math.floorDiv(minX - e, bs), qx1 = Math.floorDiv(maxX + e, bs);
        int qz0 = Math.floorDiv(minZ - e, bs), qz1 = Math.floorDiv(maxZ + e, bs);
        int[] bx = new int[(qx1 - qx0 + 1) * (qz1 - qz0 + 1)], bz = new int[bx.length];
        int n = 0;
        for (int qx = qx0; qx <= qx1; qx++) {
            for (int qz = qz0; qz <= qz1; qz++) {
                ChunkPos b = bunker.getPotentialStructureChunk(seed, qx * bs, qz * bs);
                bx[n] = b.x;
                bz[n++] = b.z;
            }
        }
        // Rings around the original spot, only cells inside the region's offsets, in the order dx ascending then dz ascending.
        int lastRing = Math.min(MAX_RING, Math.max(Math.max(p.x - minX, maxX - p.x), Math.max(p.z - minZ, maxZ - p.z)));
        for (int ring = 1; ring <= lastRing; ring++) {
            ChunkPos best = null;
            long bestD = Long.MAX_VALUE;
            for (int dx = Math.max(-ring, minX - p.x); dx <= Math.min(ring, maxX - p.x); dx++) {
                for (int dz = Math.max(-ring, minZ - p.z); dz <= Math.min(ring, maxZ - p.z); dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) {
                        continue;
                    }
                    long d = (long) dx * dx + (long) dz * dz;
                    if (d < bestD && free(p.x + dx, p.z + dz, bx, bz, n, e)) {
                        bestD = d;
                        best = new ChunkPos(p.x + dx, p.z + dz);
                    }
                }
            }
            if (best != null) {
                return best;
            }
        }
        return p;
    }

    private static boolean free(int x, int z, int[] bx, int[] bz, int n, int e) {
        for (int i = 0; i < n; i++) {
            if (Math.abs(bx[i] - x) <= e && Math.abs(bz[i] - z) <= e) {
                return false;
            }
        }
        return true;
    }
}
