package com.donotwasteyourlives.worldgen;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
  * Chooses where the laboratory's chests go. Works in the coordinates of the structure's FILE (without rotation): the
  * game rotates the chest together with everything else when it places the structure, so the direction chosen here is already right in all 4 rotations.
 *
  * A spot is valid if it is a free floor on one of the allowed floors (storeys of the building and of the basement; not on counters, shelves
  * and other furniture), inside the building's outline, covered by a roof, with a full wall behind
  * the chest and free space in front and above, away from doors, stairs and ladders.
 */
public final class LabChestPicker {
    /** A chest: position (file coordinates) and the direction its front faces. */
    public record Spot(BlockPos pos, Direction facing) {}

    private static final Direction[] HORIZONTAL = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
    /** How many blocks upward to look for a roof; with no roof in that reach, the spot counts as open air. */
    private static final int ROOF_SCAN = 10;
    /** Minimum distance (in X or Z) between the two chests, or the difference in floor. */
    public static final int MIN_DISTANCE = 10;
    private static final int MIN_FLOOR_DIFFERENCE = 4;

    private LabChestPicker() {}

    private static boolean isAir(BlockState state) {
        return state != null && state.isAir();
    }

    private static boolean isSolid(BlockState state) {
        return state != null && state.isSolidRender(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
    }

    /** Door, trapdoor, stairs, ladder, fence gate or bed: the chest must not sit right next to these. */
    private static boolean isBlocker(BlockState state) {
        return state != null && (state.is(BlockTags.DOORS) || state.is(BlockTags.TRAPDOORS) || state.is(BlockTags.STAIRS)
            || state.is(BlockTags.CLIMBABLE) || state.is(BlockTags.FENCE_GATES) || state.is(BlockTags.BEDS));
    }

    private static boolean nearBlocker(Map<BlockPos, BlockState> cells, BlockPos pos) {
        for (int dy = 0; dy <= 1; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if ((dx != 0 || dz != 0 || dy != 0) && isBlocker(cells.get(pos.offset(dx, dy, dz)))) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static boolean covered(Map<BlockPos, BlockState> cells, BlockPos pos) {
        for (int dy = 2; dy <= ROOF_SCAN; dy++) {
            BlockState above = cells.get(pos.above(dy));
            if (isSolid(above)) {
                return true;
            }
        }
        return false;
    }

    /** All possible fronts for a chest at that position (empty = the spot is no good). */
    private static List<Direction> validFacings(Map<BlockPos, BlockState> cells, BlockPos pos) {
        List<Direction> facings = new ArrayList<>(4);
        for (Direction d : HORIZONTAL) {
            BlockPos front = pos.relative(d);
            if (isSolid(cells.get(pos.relative(d.getOpposite())))
                && isAir(cells.get(front)) && isAir(cells.get(front.above()))
                && cells.get(front.below()) != null && !isAir(cells.get(front.below()))) {
                facings.add(d);
            }
        }
        return facings;
    }

    /** All valid spots, in a fixed order (by position), each with its possible fronts. */
    public static Map<BlockPos, List<Direction>> candidates(Map<BlockPos, BlockState> cells, BoundingBox footprint,
                                                            Set<Integer> floorLevels) {
        Map<BlockPos, List<Direction>> result = new TreeMap<>(Comparator.comparingLong(BlockPos::asLong));
        for (int x = footprint.minX(); x <= footprint.maxX(); x++) {
            for (int y = footprint.minY(); y <= footprint.maxY(); y++) {
                if (!floorLevels.isEmpty() && !floorLevels.contains(y)) {
                    continue;
                }
                for (int z = footprint.minZ(); z <= footprint.maxZ(); z++) {
                    BlockPos pos = new BlockPos(x, y, z);
                    if (!isAir(cells.get(pos)) || !isAir(cells.get(pos.above())) || !isSolid(cells.get(pos.below()))
                        || nearBlocker(cells, pos) || !covered(cells, pos)) {
                        continue;
                    }
                    List<Direction> facings = validFacings(cells, pos);
                    if (!facings.isEmpty()) {
                        result.put(pos, facings);
                    }
                }
            }
        }
        return result;
    }

    private static boolean farApart(BlockPos a, BlockPos b) {
        return Math.max(Math.abs(a.getX() - b.getX()), Math.abs(a.getZ() - b.getZ())) >= MIN_DISTANCE
            || Math.abs(a.getY() - b.getY()) >= MIN_FLOOR_DIFFERENCE;
    }

    /**
      * Draws from minChests to maxChests chests in different spots. The result depends only on the cells and the seed,
      * so all the pieces (chunks) of the laboratory reach the same choice.
     */
    public static List<Spot> pick(Map<BlockPos, BlockState> cells, BoundingBox footprint, Set<Integer> floorLevels,
                                  int minChests, int maxChests, RandomSource random) {
        Map<BlockPos, List<Direction>> candidates = candidates(cells, footprint, floorLevels);
        List<BlockPos> positions = new ArrayList<>(candidates.keySet());
        List<Spot> spots = new ArrayList<>(2);
        if (positions.isEmpty()) {
            return spots;
        }
        int wanted = minChests + random.nextInt(maxChests - minChests + 1);
        while (spots.size() < wanted && !positions.isEmpty()) {
            BlockPos chosen = positions.get(random.nextInt(positions.size()));
            List<Direction> facings = candidates.get(chosen);
            spots.add(new Spot(chosen, facings.get(random.nextInt(facings.size()))));
            positions.removeIf(p -> !farApart(p, chosen));
        }
        return spots;
    }
}
