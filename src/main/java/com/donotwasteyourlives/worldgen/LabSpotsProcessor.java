package com.donotwasteyourlives.worldgen;

import com.donotwasteyourlives.ModStructures;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;

/**
 * The laboratory's chests and ores, on spots the author placed by hand (data in the processor's JSON, in the file's coordinates):
 * a random number of chests (min..max) is placed on that many different chest spots, 1 or 2 of them hold a Heart (their own loot
 * table), and every ore marker becomes an iron, gold or diamond ore by weight. Runs once per piece (chunk) of the laboratory,
 * always with the whole list of blocks; every draw uses a seed taken only from the structure's position, so all the pieces agree.
 * Optionally ({@code unchosen_become}) a chest spot that was not drawn is replaced by a block (the bunker's file holds a chest marker on
 * every spot); without it, such a spot keeps what the template has (the laboratory's file has no chests).
 */
public final class LabSpotsProcessor extends StructureProcessor {
    /** A chest spot: position in the template file and the direction the chest faces (in file coordinates; the game rotates it). */
    public record Spot(BlockPos pos, Direction facing) {
        static final Codec<Spot> CODEC = RecordCodecBuilder.create(i -> i.group(
            BlockPos.CODEC.fieldOf("pos").forGetter(Spot::pos),
            Direction.CODEC.validate(d -> d.getAxis().isHorizontal() ? DataResult.success(d)
                : DataResult.error(() -> "a chest faces north, south, east or west, not " + d)).fieldOf("facing").forGetter(Spot::facing)
        ).apply(i, Spot::new));
    }

    /** An ore a marker can become and its weight. */
    public record Ore(Block block, int weight) {
        static final Codec<Ore> CODEC = RecordCodecBuilder.create(i -> i.group(
            BuiltInRegistries.BLOCK.byNameCodec().fieldOf("block").forGetter(Ore::block),
            Codec.intRange(1, 10000).fieldOf("weight").forGetter(Ore::weight)
        ).apply(i, Ore::new));
    }

    /** What one laboratory gets: the chosen chests and the ore of each marker (in the data's marker order). */
    public record Plan(List<LabSpotPicker.Chest> chests, List<Block> ores) {}

    public static final MapCodec<LabSpotsProcessor> CODEC = RecordCodecBuilder.<LabSpotsProcessor>mapCodec(i -> i.group(
        ResourceLocation.CODEC.fieldOf("loot_table").forGetter(p -> p.lootTable),
        ResourceLocation.CODEC.fieldOf("heart_loot_table").forGetter(p -> p.heartLootTable),
        Codec.intRange(1, 1000).fieldOf("min_chests").forGetter(p -> p.minChests),
        Codec.intRange(1, 1000).fieldOf("max_chests").forGetter(p -> p.maxChests),
        Codec.intRange(0, 1000).fieldOf("min_hearts").forGetter(p -> p.minHearts),
        Codec.intRange(0, 1000).fieldOf("max_hearts").forGetter(p -> p.maxHearts),
        Spot.CODEC.listOf().fieldOf("chests").forGetter(p -> p.spots),
        BlockPos.CODEC.listOf().optionalFieldOf("ore_markers", List.of()).forGetter(p -> p.oreMarkers),
        Ore.CODEC.listOf().optionalFieldOf("ores", List.of()).forGetter(p -> p.ores),
        BuiltInRegistries.BLOCK.byNameCodec().optionalFieldOf("unchosen_become").forGetter(p -> p.unchosenBecome)
    ).apply(i, LabSpotsProcessor::new)).validate(p -> {
        if (p.minChests > p.maxChests || p.minHearts > p.maxHearts) {
            return DataResult.error(() -> "min is above max");
        }
        if (p.maxChests > p.spots.size()) {
            return DataResult.error(() -> "max_chests " + p.maxChests + " is more than the " + p.spots.size() + " chest spots");
        }
        if (p.maxHearts > p.minChests) {
            return DataResult.error(() -> "max_hearts is more than min_chests: a lab with the fewest chests could not hold them");
        }
        if (!p.oreMarkers.isEmpty() && p.ores.isEmpty()) {
            return DataResult.error(() -> "ore markers without ores");
        }
        return DataResult.success(p);
    });

    private static final long CHEST_SALT = 0x4C41425350544C31L; // "LABSPTL1"
    private static final long ORE_SALT = 0x4C41425350544C32L;   // "LABSPTL2"

    private final ResourceLocation lootTable;
    private final ResourceLocation heartLootTable;
    private final int minChests;
    private final int maxChests;
    private final int minHearts;
    private final int maxHearts;
    private final List<Spot> spots;
    private final List<BlockPos> oreMarkers;
    private final List<Ore> ores;
    private final Optional<Block> unchosenBecome;

    public LabSpotsProcessor(ResourceLocation lootTable, ResourceLocation heartLootTable, int minChests, int maxChests, int minHearts,
                             int maxHearts, List<Spot> spots, List<BlockPos> oreMarkers, List<Ore> ores,
                             Optional<Block> unchosenBecome) {
        this.lootTable = lootTable;
        this.heartLootTable = heartLootTable;
        this.minChests = minChests;
        this.maxChests = maxChests;
        this.minHearts = minHearts;
        this.maxHearts = maxHearts;
        this.spots = List.copyOf(spots);
        this.oreMarkers = List.copyOf(oreMarkers);
        this.ores = List.copyOf(ores);
        this.unchosenBecome = unchosenBecome;
    }

    @Override
    protected StructureProcessorType<?> getType() {
        return ModStructures.LAB_SPOTS.get();
    }

    public List<Spot> spots() {
        return spots;
    }

    public List<BlockPos> oreMarkers() {
        return oreMarkers;
    }

    public ResourceLocation lootTable() {
        return lootTable;
    }

    public ResourceLocation heartLootTable() {
        return heartLootTable;
    }

    /** What the laboratory placed at {@code offset} gets. Depends only on the position (and the data), never on the chunk. */
    public Plan plan(BlockPos offset) {
        RandomSource chestRandom = new XoroshiroRandomSource(Mth.getSeed(offset) ^ CHEST_SALT);
        List<LabSpotPicker.Chest> chests = LabSpotPicker.pickChests(spots.size(), minChests, maxChests, minHearts, maxHearts, chestRandom::nextInt);
        RandomSource oreRandom = new XoroshiroRandomSource(Mth.getSeed(offset) ^ ORE_SALT);
        int[] weights = ores.stream().mapToInt(Ore::weight).toArray();
        List<Block> result = new ArrayList<>(oreMarkers.size());
        for (int m = 0; m < oreMarkers.size(); m++) {
            result.add(ores.get(LabSpotPicker.pickWeighted(weights, oreRandom::nextInt)).block());
        }
        return new Plan(chests, result);
    }

    @Override
    public List<StructureBlockInfo> finalizeProcessing(ServerLevelAccessor level, BlockPos offset, BlockPos pos,
                                                       List<StructureBlockInfo> originals, List<StructureBlockInfo> processed,
                                                       StructurePlaceSettings settings) {
        Plan plan = plan(offset);
        // what to put where, by position in the file; the two lists go together (same index = same block), the originals are in file coordinates
        Map<BlockPos, BlockState> states = new HashMap<>();
        Map<BlockPos, CompoundTag> tags = new HashMap<>();
        unchosenBecome.ifPresent(block -> spots.forEach(s -> states.put(s.pos(), block.defaultBlockState()))); // overwritten below by the drawn ones
        for (LabSpotPicker.Chest c : plan.chests()) {
            Spot spot = spots.get(c.spot());
            CompoundTag tag = new CompoundTag();
            tag.putString("id", "minecraft:chest");
            tag.putString("LootTable", (c.heart() ? heartLootTable : lootTable).toString());
            states.put(spot.pos(), Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, spot.facing()));
            tags.put(spot.pos(), tag);
        }
        for (int m = 0; m < oreMarkers.size(); m++) {
            states.put(oreMarkers.get(m), plan.ores().get(m).defaultBlockState());
        }
        if (states.isEmpty()) {
            return processed;
        }
        List<StructureBlockInfo> result = new ArrayList<>(processed);
        for (int i = 0; i < originals.size(); i++) {
            BlockPos at = originals.get(i).pos();
            BlockState state = states.get(at);
            if (state != null) { // a spot that is not a cell of the template is skipped, not an error
                result.set(i, new StructureBlockInfo(processed.get(i).pos(), state, tags.get(at)));
            }
        }
        return result;
    }
}
