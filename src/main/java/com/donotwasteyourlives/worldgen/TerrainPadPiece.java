package com.donotwasteyourlives.worldgen;

import com.donotwasteyourlives.ModStructures;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.VineBlock;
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
 * <p>Where a cave or ravine opens at the surface the column still ends at the level: what stands above it is cut as usual and the hole gets
 * a solid cap {@value #CAVE_CAP} blocks thick, in the material of the terrain around it; the cave below the cap stays (author decision 2026-12-22).
 */
public class TerrainPadPiece extends StructurePiece {
    /** Vegetation or anything else left above the new surface (spilled in from a neighbouring chunk) is cleared up to this many blocks over it. */
    private static final int CLEAR_ABOVE = 40;
    /** When a tree trunk is removed, leaves, logs and vines left without a way down to the ground are cleared this far around it (a canopy reaches that far from its trunk). */
    private static final int CANOPY_REACH = 8;
    /** Thickness of the solid layer that closes a cave or ravine opening at the level. */
    private static final int CAVE_CAP = 3;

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
        List<BlockPos> cutLogs = new ArrayList<>(); // tree trunks this piece is about to remove or bury: their canopies may be left in the air
        // All columns are read before any is changed: a hole takes its material from a whole column near it.
        List<Column> columns = new ArrayList<>();
        List<Column> whole = new ArrayList<>(); // dry columns with a solid block at the surface
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                int top = generator.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, randomState) - 1;
                BlockState topState = level.getBlockState(p.set(x, top, z));
                // the floor under the water is only needed in wet columns, and asking the generator is the slow part of this piece
                int bed = topState.getFluidState().isEmpty() ? top
                    : generator.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, randomState) - 1;
                Column column = new Column(x, z, top, bed, topState);
                columns.add(column);
                if (topState.getFluidState().isEmpty() && !topState.is(BlockTags.LEAVES) && !topState.is(BlockTags.LOGS)
                    && topState.isCollisionShapeFullBlock(level, p)) {
                    whole.add(column);
                }
            }
        }
        for (Column column : columns) {
            int x = column.x(), z = column.z(), top = column.top(), bed = column.bed();
            BlockState topState = column.topState();
            int d = Math.max(outside(x, pad.minX(), pad.maxX()), outside(z, pad.minZ(), pad.maxZ()));
            int target = targetSurface(top, surface, d);
            boolean wet = !topState.getFluidState().isEmpty();
            if (wet && d > 0) {
                continue; // only the water under the pad is removed; rivers, lakes and sea around it stay as they are
            }
            if (topState.isAir()) {
                capHole(level, x, z, top, d, material(x, z, whole), cutLogs);
                continue;
            }
            if (target == top && !wet) {
                continue;
            }
            // Lake or shallow water: the surface becomes dry land (the water must not flood the trench).
            int ground = wet ? bed : top;
            BlockState grass = wet ? Blocks.GRASS_BLOCK.defaultBlockState() : topState;
            int highest = Math.max(top, target);
            int scanTo = Math.min(highest + CLEAR_ABOVE, level.getMaxBuildHeight() - 1);
            collectLogs(level, x, z, Math.min(target, ground) + 1, scanTo, cutLogs);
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
            // Anything still above the new surface (grass, leaves, logs that a neighbouring chunk put here before this piece ran) would float: clear it.
            clearAir(level, x, z, highest + 1, scanTo);
        }
        removeFloating(level, cutLogs);
    }

    /** What a column looked like before this piece changed anything: {@code top} and {@code bed} are the generator's heights. */
    private record Column(int x, int z, int top, int bed, BlockState topState) {}

    /**
     * A column where the generator says there is ground at {@code top} but a cave or ravine left air there. Inside the pad everything above
     * the level is cut; outside it nothing is. In both, the last {@link #CAVE_CAP} blocks under the level (or under the old surface, when that
     * is lower, and everything from there up) are made solid; deeper holes stay.
     */
    private void capHole(WorldGenLevel level, int x, int z, int top, int d, BlockState material, List<BlockPos> cutLogs) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        boolean clearAbove = d == 0 || top < surface;
        int bottom = Math.min(top, surface) - CAVE_CAP + 1;
        int scanTo = Math.min(Math.max(top, surface) + CLEAR_ABOVE, level.getMaxBuildHeight() - 1);
        collectLogs(level, x, z, clearAbove ? bottom : surface, scanTo, cutLogs);
        BlockState under = under(material);
        for (int y = bottom; y < surface; y++) {
            if (isHole(level.getBlockState(p.set(x, y, z)))) {
                level.setBlock(p, under, 2);
            }
        }
        if (clearAbove || isHole(level.getBlockState(p.set(x, surface, z)))) {
            level.setBlock(p.set(x, surface, z), material, 2);
        }
        if (clearAbove) {
            clearAir(level, x, z, surface + 1, scanTo);
        }
    }

    private static boolean isHole(BlockState st) {
        return st.canBeReplaced() || st.is(BlockTags.LEAVES) || st.is(BlockTags.LOGS);
    }

    /** The surface block of the nearest whole column (of this chunk), or grass if the chunk has none. */
    private static BlockState material(int x, int z, List<Column> whole) {
        BlockState best = Blocks.GRASS_BLOCK.defaultBlockState();
        int bestDistance = Integer.MAX_VALUE;
        for (Column c : whole) {
            int distance = (c.x() - x) * (c.x() - x) + (c.z() - z) * (c.z() - z);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = c.topState();
            }
        }
        return best;
    }

    /** What goes under a surface block, never one that falls. */
    private static BlockState under(BlockState surfaceBlock) {
        if (surfaceBlock.is(Blocks.SAND)) {
            return Blocks.SANDSTONE.defaultBlockState();
        }
        if (surfaceBlock.is(Blocks.RED_SAND)) {
            return Blocks.RED_SANDSTONE.defaultBlockState();
        }
        if (surfaceBlock.is(BlockTags.DIRT)) {
            return Blocks.DIRT.defaultBlockState();
        }
        return surfaceBlock.getBlock() instanceof FallingBlock ? Blocks.STONE.defaultBlockState() : surfaceBlock;
    }

    private static void collectLogs(WorldGenLevel level, int x, int z, int fromY, int toY, List<BlockPos> cutLogs) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int y = fromY; y <= toY; y++) {
            if (level.getBlockState(p.set(x, y, z)).is(BlockTags.LOGS)) {
                cutLogs.add(p.immutable());
            }
        }
    }

    private static void clearAir(WorldGenLevel level, int x, int z, int fromY, int toY) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int y = fromY; y <= toY; y++) {
            if (!level.getBlockState(p.set(x, y, z)).isAir()) {
                level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
            }
        }
    }

    /** 0 air, 1 ground (any solid block or fluid), 2 vegetation (leaves, logs, plants, vines). */
    private static byte kind(BlockState st) {
        if (st.isAir()) {
            return 0;
        }
        if (!st.getFluidState().isEmpty()) {
            return 1;
        }
        return st.is(BlockTags.LEAVES) || st.is(BlockTags.LOGS) || st.getBlock() instanceof BushBlock || st.getBlock() instanceof VineBlock ? (byte) 2 : (byte) 1;
    }

    /**
     * A tree whose trunk was cut or buried here can leave its canopy in the air over columns this piece does not touch (and a canopy that a neighbouring chunk's trees
     * put over a column that was changed has the same problem). Around every removed log, within {@link #CANOPY_REACH}, vegetation that has no path (touching at a face, an edge or a corner) through other blocks down to
     * the ground is cleared. The path is searched in a bigger box than the one cleared, and vegetation at the edge of the searched box counts as held (the trunk may be farther),
     * so this step does not take a canopy that is still held. Every chunk checks the surroundings of what it removes.
     * <p>Known limit, only visual: the columns the piece shapes are cleared of everything above the level, so the part of a tree that an already decorated neighbouring chunk
     * put over them is removed, which can leave its canopy cut flat at the chunk border. What the trees look like there depends on the order the chunks were generated in.
     */
    private static void removeFloating(WorldGenLevel level, List<BlockPos> cutLogs) {
        if (cutLogs.isEmpty()) {
            return;
        }
        int minX = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, minZ = Integer.MAX_VALUE, maxZ = Integer.MIN_VALUE, minY = Integer.MAX_VALUE, maxY = Integer.MIN_VALUE;
        for (BlockPos l : cutLogs) {
            minX = Math.min(minX, l.getX());
            maxX = Math.max(maxX, l.getX());
            minZ = Math.min(minZ, l.getZ());
            maxZ = Math.max(maxZ, l.getZ());
            minY = Math.min(minY, l.getY());
            maxY = Math.max(maxY, l.getY());
        }
        int m = CANOPY_REACH;
        int fx0 = minX - 2 * m, fx1 = maxX + 2 * m, fz0 = minZ - 2 * m, fz1 = maxZ + 2 * m;
        int fy0 = Math.max(level.getMinBuildHeight(), minY - 10), fy1 = Math.min(level.getMaxBuildHeight() - 1, maxY + 16);
        int sx = fx1 - fx0 + 1, sz = fz1 - fz0 + 1, sy = fy1 - fy0 + 1;
        byte[] kind = new byte[sx * sz * sy];
        byte[] tag = new byte[kind.length]; // for vegetation: 1 leaves, 2 log, 0 anything else (grass, vines...)
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int ix = 0; ix < sx; ix++) {
            for (int iz = 0; iz < sz; iz++) {
                for (int iy = 0; iy < sy; iy++) {
                    BlockState st = level.getBlockState(p.set(fx0 + ix, fy0 + iy, fz0 + iz));
                    int i = (ix * sz + iz) * sy + iy;
                    kind[i] = kind(st);
                    tag[i] = (byte) (st.is(BlockTags.LEAVES) ? 1 : st.is(BlockTags.LOGS) ? 2 : 0);
                }
            }
        }
        boolean[] held = new boolean[kind.length];
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        for (int ix = 0; ix < sx; ix++) {
            for (int iz = 0; iz < sz; iz++) {
                for (int iy = 0; iy < sy; iy++) {
                    int i = (ix * sz + iz) * sy + iy;
                    boolean edge = ix == 0 || iz == 0 || iy == 0 || ix == sx - 1 || iz == sz - 1 || iy == sy - 1;
                    if (kind[i] == 1 || (kind[i] == 2 && edge)) {
                        held[i] = true;
                        queue.add(i);
                    }
                }
            }
        }
        // 26 neighbours, corners included: an acacia's trunk climbs diagonally, one log touching the next only by an edge, and it is one healthy tree
        while (!queue.isEmpty()) {
            int i = queue.poll();
            int iy = i % sy, iz = (i / sy) % sz, ix = i / (sy * sz);
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    for (int dy = -1; dy <= 1; dy++) {
                        int nx = ix + dx, nz = iz + dz, ny = iy + dy;
                        if ((dx | dz | dy) == 0 || nx < 0 || nz < 0 || ny < 0 || nx >= sx || nz >= sz || ny >= sy) {
                            continue;
                        }
                        int n = (nx * sz + nz) * sy + ny;
                        if (kind[n] == 2 && !held[n]) {
                            held[n] = true;
                            queue.add(n);
                        }
                    }
                }
            }
        }
        // clear only inside the canopy reach of the removed logs (the rest of the box was only searched)
        for (int ix = m; ix < sx - m; ix++) {
            for (int iz = m; iz < sz - m; iz++) {
                for (int iy = 0; iy < sy; iy++) {
                    int i = (ix * sz + iz) * sy + iy;
                    if (kind[i] == 2 && !held[i]) {
                        level.setBlock(p.set(fx0 + ix, fy0 + iy, fz0 + iz), Blocks.AIR.defaultBlockState(), 2);
                    }
                }
            }
        }
        // A canopy whose trunk was cut can also LIE on the ground (held by the ground, so not floating, but a tree head with no trunk). A group of touching leaves and logs (grass is not part of it) that has leaves,
        // no log and does not reach the edge of the searched box (the trunk could be farther) is a canopy without a trunk: cleared when part of it is inside the reach.
        boolean[] seen = new boolean[kind.length];
        for (int start = 0; start < kind.length; start++) {
            if (tag[start] == 0 || seen[start]) {
                continue;
            }
            List<Integer> cells = new ArrayList<>();
            ArrayDeque<Integer> q = new ArrayDeque<>();
            q.add(start);
            seen[start] = true;
            boolean leaves = false, log = false, edge = false, inReach = false;
            while (!q.isEmpty()) {
                int i = q.poll();
                cells.add(i);
                int iy = i % sy, iz = (i / sy) % sz, ix = i / (sy * sz);
                leaves |= tag[i] == 1;
                log |= tag[i] == 2;
                edge |= ix == 0 || iz == 0 || iy == 0 || ix == sx - 1 || iz == sz - 1 || iy == sy - 1;
                inReach |= ix >= m && ix < sx - m && iz >= m && iz < sz - m;
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        for (int dy = -1; dy <= 1; dy++) {
                            int nx = ix + dx, nz = iz + dz, ny = iy + dy;
                            if ((dx | dz | dy) == 0 || nx < 0 || nz < 0 || ny < 0 || nx >= sx || nz >= sz || ny >= sy) {
                                continue;
                            }
                            int n = (nx * sz + nz) * sy + ny;
                            if (tag[n] != 0 && !seen[n]) {
                                seen[n] = true;
                                q.add(n);
                            }
                        }
                    }
                }
            }
            if (leaves && !log && !edge && inReach) {
                for (int i : cells) {
                    level.setBlock(p.set(fx0 + i / (sy * sz), fy0 + i % sy, fz0 + (i / sy) % sz), Blocks.AIR.defaultBlockState(), 2);
                }
            }
        }
    }
}
