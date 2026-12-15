package com.donotwasteyourlives.worldgen;

import java.util.Arrays;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;

/**
 * Preview of where labs and bunkers would be placed for a seed and two spacings, without a world.
 * Uses the game's own {@link RandomSpreadStructurePlacement} (the same maths as {@link ConfigurableSpreadPlacement}) and repeats the
 * lab's relocation ({@link LabRelocation}) and its exclusion zone (a lab spot that could not move away is dropped if a bunker spot lies within {@link #EXCLUSION_CHUNKS} chunks, as
 * {@code ChunkGeneratorStructureState.hasStructureChunkInRange} does). Biomes and terrain are ignored: they are not known without a world.
 * The salts must match the structure_set JSON files (checked by a unit test).
 */
public final class RaritySimulator {
    public static final int LAB_SALT = 1884520731;
    public static final int BUNKER_SALT = 1597730843;
    public static final int EXCLUSION_CHUNKS = 4;

    private RaritySimulator() {}

    /**
     * Result in chunk coordinates. Arrays hold pairs (x, z): index 2i is x, 2i+1 is z.
     * {@code labs} = lab spots that generate, {@code droppedLabs} = lab spots dropped near a bunker, {@code bunkers} = bunker spots,
     * all inside the requested rectangle (bunkers just outside it still drop labs inside it).
     */
    public record Result(int[] labs, int[] droppedLabs, int[] bunkers, int labSpacingChunks, int bunkerSpacingChunks, long nanos) {
        public int labCount() {
            return labs.length / 2;
        }

        public int droppedLabCount() {
            return droppedLabs.length / 2;
        }

        public int bunkerCount() {
            return bunkers.length / 2;
        }
    }

    public static RandomSpreadStructurePlacement grid(int spacingBlocks, int salt) {
        int spacing = SpreadMath.spacingChunks(spacingBlocks);
        return new RandomSpreadStructurePlacement(spacing, SpreadMath.separationChunks(spacing), RandomSpreadType.LINEAR, salt);
    }

    /** Spots inside the chunk rectangle [minX, maxX] x [minZ, maxZ] (inclusive). */
    public static Result simulate(long seed, int labBlocks, int bunkerBlocks, int minX, int minZ, int maxX, int maxZ) {
        long start = System.nanoTime();
        RandomSpreadStructurePlacement lab = grid(labBlocks, LAB_SALT);
        RandomSpreadStructurePlacement bunker = grid(bunkerBlocks, BUNKER_SALT);
        int ls = lab.spacing();
        int bs = bunker.spacing();

        // Bunker spots for every region touching the rectangle grown by the exclusion distance.
        int e = EXCLUSION_CHUNKS;
        int brx0 = Math.floorDiv(minX - e, bs), brx1 = Math.floorDiv(maxX + e, bs);
        int brz0 = Math.floorDiv(minZ - e, bs), brz1 = Math.floorDiv(maxZ + e, bs);
        int bw = brx1 - brx0 + 1, bh = brz1 - brz0 + 1;
        int[] bx = new int[bw * bh], bz = new int[bw * bh];
        IntList bunkers = new IntList();
        for (int rx = brx0; rx <= brx1; rx++) {
            for (int rz = brz0; rz <= brz1; rz++) {
                ChunkPos p = bunker.getPotentialStructureChunk(seed, rx * bs, rz * bs);
                int i = (rx - brx0) * bh + (rz - brz0);
                bx[i] = p.x;
                bz[i] = p.z;
                if (p.x >= minX && p.x <= maxX && p.z >= minZ && p.z <= maxZ) {
                    bunkers.add(p.x, p.z);
                }
            }
        }

        IntList labs = new IntList(), dropped = new IntList();
        int lrx0 = Math.floorDiv(minX, ls), lrx1 = Math.floorDiv(maxX, ls);
        int lrz0 = Math.floorDiv(minZ, ls), lrz1 = Math.floorDiv(maxZ, ls);
        for (int rx = lrx0; rx <= lrx1; rx++) {
            for (int rz = lrz0; rz <= lrz1; rz++) {
                ChunkPos p = LabRelocation.labSpot(seed, lab, bunker, rx * ls, rz * ls);
                if (p.x < minX || p.x > maxX || p.z < minZ || p.z > maxZ) {
                    continue;
                }
                boolean near = false;
                for (int qx = Math.floorDiv(p.x - e, bs); qx <= Math.floorDiv(p.x + e, bs) && !near; qx++) {
                    for (int qz = Math.floorDiv(p.z - e, bs); qz <= Math.floorDiv(p.z + e, bs) && !near; qz++) {
                        int i = (qx - brx0) * bh + (qz - brz0);
                        near = Math.abs(bx[i] - p.x) <= e && Math.abs(bz[i] - p.z) <= e;
                    }
                }
                (near ? dropped : labs).add(p.x, p.z);
            }
        }
        return new Result(labs.toArray(), dropped.toArray(), bunkers.toArray(), ls, bs, System.nanoTime() - start);
    }

    /** Small growable int array (pairs), to avoid boxing hundreds of thousands of points. */
    private static final class IntList {
        private int[] data = new int[64];
        private int size;

        void add(int a, int b) {
            if (size + 2 > data.length) {
                data = Arrays.copyOf(data, data.length * 2);
            }
            data[size++] = a;
            data[size++] = b;
        }

        int[] toArray() {
            return Arrays.copyOf(data, size);
        }
    }
}
