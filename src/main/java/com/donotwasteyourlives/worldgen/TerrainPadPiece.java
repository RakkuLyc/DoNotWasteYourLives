package com.donotwasteyourlives.worldgen;

import com.donotwasteyourlives.ModStructures;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/**
  * Shapes the terrain around a buried structure: inside the "pad" (the structure's area plus a margin) the
  * surface becomes exactly {@code surface} (cut where the terrain is higher, filled where it is lower); outside the pad
  * NOTHING IS CUT: terrain higher than {@code surface} stays as it is, and terrain lower than it is filled flat up to
  * {@code surface}, up to the edge of the piece (author decision 2026-12-15). That way the mouth of the ramp is at ground
  * level and the roof is covered, on hillsides too, and the ground around the structure is never lower than its level.
  * This piece must come BEFORE the structure's piece: the cut would erase whatever was above the level.
 */
public class TerrainPadPiece extends StructurePiece {
    private final int surface;
    private final BoundingBox pad;

    public TerrainPadPiece(BoundingBox region, int surface, BoundingBox pad) {
        super(ModStructures.TERRAIN_PAD_PIECE.get(), 0, region);
        this.surface = surface;
        this.pad = pad;
    }

    public TerrainPadPiece(CompoundTag tag) {
        super(ModStructures.TERRAIN_PAD_PIECE.get(), tag);
        this.surface = tag.getInt("Surface");
        this.pad = new BoundingBox(tag.getInt("PadMinX"), tag.getInt("PadMinY"), tag.getInt("PadMinZ"),
            tag.getInt("PadMaxX"), tag.getInt("PadMaxY"), tag.getInt("PadMaxZ"));
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putInt("Surface", surface);
        tag.putInt("PadMinX", pad.minX());
        tag.putInt("PadMinY", pad.minY());
        tag.putInt("PadMinZ", pad.minZ());
        tag.putInt("PadMaxX", pad.maxX());
        tag.putInt("PadMaxY", pad.maxY());
        tag.putInt("PadMaxZ", pad.maxZ());
    }

    public BoundingBox pad() {
        return pad;
    }

    public int surface() {
        return surface;
    }

    /**
     * Final height of the surface in a column: exactly {@code surface} inside the pad (distance 0); outside it the natural terrain
     * when that is higher (no cut), otherwise {@code surface} (a flat fill).
     */
    public static int targetSurface(int natural, int surface, int distanceOutsidePad) {
        return distanceOutsidePad <= 0 ? surface : Math.max(natural, surface);
    }

    private static int outside(int v, int min, int max) {
        return v < min ? min - v : Math.max(v - max, 0);
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random,
                            BoundingBox chunkBox, ChunkPos chunkPos, BlockPos pivot) {
        var randomState = level.getLevel().getChunkSource().randomState();
        int x0 = Math.max(chunkBox.minX(), boundingBox.minX());
        int x1 = Math.min(chunkBox.maxX(), boundingBox.maxX());
        int z0 = Math.max(chunkBox.minZ(), boundingBox.minZ());
        int z1 = Math.min(chunkBox.maxZ(), boundingBox.maxZ());
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                int d = Math.max(outside(x, pad.minX(), pad.maxX()), outside(z, pad.minZ(), pad.maxZ()));
                int top = generator.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, randomState) - 1;
                int bed = generator.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, randomState) - 1;
                int target = targetSurface(top, surface, d);
                BlockState topState = level.getBlockState(p.set(x, top, z));
                boolean wet = !topState.getFluidState().isEmpty();
                if (wet && d > 0) {
                    continue; // only the water under the pad is removed; rivers, lakes and sea around it stay as they are
                }
                if (target == top && !wet) {
                    continue;
                }
                if (topState.isAir()) {
                    continue; // void over the terrain (e.g. natural opening): leave it alone
                }
                // Lake or shallow water: the surface becomes dry land (the water must not flood the trench).
                int ground = wet ? bed : top;
                BlockState grass = wet ? Blocks.GRASS_BLOCK.defaultBlockState() : topState;
                int highest = Math.max(top, target);
                if (target > ground) {
                    BlockState below = level.getBlockState(p.set(x, ground - 1, z));
                    BlockState filler = below.isAir() || !below.getFluidState().isEmpty() ? Blocks.DIRT.defaultBlockState() : below;
                    for (int y = ground + 1; y < target; y++) {
                        level.setBlock(p.set(x, y, z), filler, 2);
                    }
                    level.setBlock(p.set(x, target, z), grass, 2);
                    for (int y = target + 1; y <= highest; y++) {
                        level.setBlock(p.set(x, y, z), Blocks.AIR.defaultBlockState(), 2);
                    }
                } else {
                    for (int y = target + 1; y <= highest; y++) {
                        level.setBlock(p.set(x, y, z), Blocks.AIR.defaultBlockState(), 2);
                    }
                    level.setBlock(p.set(x, target, z), grass, 2);
                }
            }
        }
    }
}
