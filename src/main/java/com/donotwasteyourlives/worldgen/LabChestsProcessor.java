package com.donotwasteyourlives.worldgen;

import com.donotwasteyourlives.ModStructures;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;

/**
  * Places 1 to 2 chests (with the given loot table) on free floors of the laboratory. Runs once per piece (chunk) of the
  * laboratory, always with the whole list of blocks; the choice uses a seed taken only from the structure's position,
  * so all the pieces choose the same spots.
 */
public final class LabChestsProcessor extends StructureProcessor {
    public static final MapCodec<LabChestsProcessor> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
        ResourceLocation.CODEC.fieldOf("loot_table").forGetter(p -> p.lootTable),
        Codec.intRange(1, 4).optionalFieldOf("min_chests", 1).forGetter(p -> p.minChests),
        Codec.intRange(1, 4).optionalFieldOf("max_chests", 2).forGetter(p -> p.maxChests),
        Vec3i.CODEC.fieldOf("footprint_min").forGetter(p -> new Vec3i(p.footprint.minX(), p.footprint.minY(), p.footprint.minZ())),
        Vec3i.CODEC.fieldOf("footprint_max").forGetter(p -> new Vec3i(p.footprint.maxX(), p.footprint.maxY(), p.footprint.maxZ())),
        Codec.INT.listOf().optionalFieldOf("floor_levels", List.of()).forGetter(p -> List.copyOf(p.floorLevels))
    ).apply(i, LabChestsProcessor::new));

    private static final long SALT = 0x4C41424348455354L; // "LABCHEST"

    private final ResourceLocation lootTable;
    private final int minChests;
    private final int maxChests;
    private final BoundingBox footprint;
    private final Set<Integer> floorLevels;

    public LabChestsProcessor(ResourceLocation lootTable, int minChests, int maxChests, Vec3i footprintMin, Vec3i footprintMax,
                              List<Integer> floorLevels) {
        this.lootTable = lootTable;
        this.minChests = Math.min(minChests, maxChests);
        this.maxChests = Math.max(minChests, maxChests);
        this.footprint = BoundingBox.fromCorners(footprintMin, footprintMax);
        this.floorLevels = Set.copyOf(floorLevels);
    }

    @Override
    protected StructureProcessorType<?> getType() {
        return ModStructures.LAB_CHESTS.get();
    }

    @Override
    public List<StructureBlockInfo> finalizeProcessing(ServerLevelAccessor level, BlockPos offset, BlockPos pos,
                                                       List<StructureBlockInfo> originals, List<StructureBlockInfo> processed,
                                                       StructurePlaceSettings settings) {
        // The two lists go together (same index = same block). The originals are in the file's coordinates.
        Map<BlockPos, BlockState> cells = new HashMap<>(originals.size() * 2);
        Map<BlockPos, Integer> index = new HashMap<>(originals.size() * 2);
        for (int i = 0; i < originals.size(); i++) {
            cells.put(originals.get(i).pos(), originals.get(i).state());
            index.put(originals.get(i).pos(), i);
        }
        // Xoroshiro mixes the seed well; the old generator gives almost the same first number for similar seeds.
        RandomSource random = new XoroshiroRandomSource(Mth.getSeed(offset) ^ SALT);
        List<LabChestPicker.Spot> spots = LabChestPicker.pick(cells, footprint, floorLevels, minChests, maxChests, random);
        if (spots.isEmpty()) {
            return processed;
        }
        List<StructureBlockInfo> result = new ArrayList<>(processed);
        for (LabChestPicker.Spot spot : spots) {
            int i = index.get(spot.pos());
            CompoundTag tag = new CompoundTag();
            tag.putString("id", "minecraft:chest");
            tag.putString("LootTable", lootTable.toString());
            BlockState chest = Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, spot.facing());
            result.set(i, new StructureBlockInfo(processed.get(i).pos(), chest, tag));
        }
        return result;
    }
}
