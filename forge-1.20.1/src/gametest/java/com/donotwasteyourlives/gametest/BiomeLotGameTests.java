package com.donotwasteyourlives.gametest;

import com.donotwasteyourlives.DoNotWasteYourLives;
import com.donotwasteyourlives.worldgen.LabBiomeProcessor;
import com.mojang.logging.LogUtils;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import org.slf4j.Logger;

/** Terrain of the laboratory's lot per biome (lab_biome processor): which biomes, which palette and that nothing is left "in the air". */
@GameTestHolder(DoNotWasteYourLives.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BiomeLotGameTests {
    private static final Logger LOG = LogUtils.getLogger();
    private static final String TEMPLATE = "empty";
    private static final ResourceLocation LAB = ResourceLocation.fromNamespaceAndPath(DoNotWasteYourLives.MOD_ID, "abandoned_lab");
    private static final ResourceLocation LAB_PROCESSORS = ResourceLocation.fromNamespaceAndPath(DoNotWasteYourLives.MOD_ID, "abandoned_lab_chests");
    private static final BoundingBox KEEP = new BoundingBox(4, 0, 8, 37, 22, 33);

    private BiomeLotGameTests() {}

    private static void check(GameTestHelper helper, boolean condition, String message) {
        if (!condition) {
            helper.fail(message);
        }
    }

    private static LabBiomeProcessor processor(ServerLevel level) {
        return level.registryAccess().registryOrThrow(Registries.PROCESSOR_LIST).getOptional(LAB_PROCESSORS).orElseThrow()
            .list().stream().filter(LabBiomeProcessor.class::isInstance).map(LabBiomeProcessor.class::cast).findFirst()
            .orElseThrow(() -> new AssertionError("lab_biome processor missing from the processor list"));
    }

    /** The laboratory only spawns where the bunker spawns: overworld without ocean, river and beach. */
    @GameTest(template = TEMPLATE)
    public static void labBiomeTagExcludesWater(GameTestHelper helper) {
        Registry<Biome> biomes = helper.getLevel().registryAccess().registryOrThrow(Registries.BIOME);
        TagKey<Biome> tag = TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(DoNotWasteYourLives.MOD_ID, "has_abandoned_lab"));
        for (ResourceKey<Biome> in : List.of(Biomes.PLAINS, Biomes.FOREST, Biomes.DESERT, Biomes.SNOWY_PLAINS, Biomes.SWAMP, Biomes.WINDSWEPT_HILLS, Biomes.CHERRY_GROVE)) {
            check(helper, biomes.getHolderOrThrow(in).is(tag), in.location() + " should be allowed");
        }
        for (ResourceKey<Biome> out : List.of(Biomes.OCEAN, Biomes.DEEP_OCEAN, Biomes.WARM_OCEAN, Biomes.FROZEN_OCEAN, Biomes.RIVER, Biomes.FROZEN_RIVER,
            Biomes.BEACH, Biomes.SNOWY_BEACH, Biomes.STONY_SHORE, Biomes.THE_END, Biomes.NETHER_WASTES)) {
            if (out == Biomes.STONY_SHORE) {
                continue; // the stony shore is not in the game's beach list; it stays allowed (it is land)
            }
            check(helper, !biomes.getHolderOrThrow(out).is(tag), out.location() + " should NOT be allowed");
        }
        helper.succeed();
    }

    /** Fixes the ORDER of the rules: the first tag that contains the biome wins (snowy_taiga is snowy, not taiga, and so on). */
    @GameTest(template = TEMPLATE)
    public static void biomesPickTheExpectedPalette(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Registry<Biome> biomes = level.registryAccess().registryOrThrow(Registries.BIOME);
        LabBiomeProcessor processor = processor(level);
        Map<ResourceKey<Biome>, String> expected = new LinkedHashMap<>();
        for (ResourceKey<Biome> k : List.of(Biomes.SNOWY_PLAINS, Biomes.SNOWY_TAIGA, Biomes.FROZEN_PEAKS, Biomes.JAGGED_PEAKS, Biomes.GROVE, Biomes.ICE_SPIKES, Biomes.SNOWY_SLOPES)) {
            expected.put(k, "snowy");
        }
        for (ResourceKey<Biome> k : List.of(Biomes.BADLANDS, Biomes.ERODED_BADLANDS, Biomes.WOODED_BADLANDS)) {
            expected.put(k, "badlands");
        }
        expected.put(Biomes.DESERT, "desert");
        expected.put(Biomes.CHERRY_GROVE, "cherry");
        expected.put(Biomes.MUSHROOM_FIELDS, "mushroom");
        expected.put(Biomes.SWAMP, "swamp");
        expected.put(Biomes.MANGROVE_SWAMP, "swamp");
        for (ResourceKey<Biome> k : List.of(Biomes.JUNGLE, Biomes.BAMBOO_JUNGLE, Biomes.SPARSE_JUNGLE)) {
            expected.put(k, "jungle");
        }
        expected.put(Biomes.SAVANNA, "savanna");
        expected.put(Biomes.SAVANNA_PLATEAU, "savanna");
        expected.put(Biomes.WINDSWEPT_SAVANNA, "savanna");
        for (ResourceKey<Biome> k : List.of(Biomes.TAIGA, Biomes.OLD_GROWTH_PINE_TAIGA, Biomes.OLD_GROWTH_SPRUCE_TAIGA)) {
            expected.put(k, "taiga");
        }
        for (ResourceKey<Biome> k : List.of(Biomes.STONY_PEAKS, Biomes.WINDSWEPT_HILLS, Biomes.WINDSWEPT_GRAVELLY_HILLS, Biomes.WINDSWEPT_FOREST)) {
            expected.put(k, "stony");
        }
        for (ResourceKey<Biome> k : List.of(Biomes.PLAINS, Biomes.SUNFLOWER_PLAINS, Biomes.FOREST, Biomes.DARK_FOREST, Biomes.BIRCH_FOREST, Biomes.FLOWER_FOREST, Biomes.MEADOW)) {
            expected.put(k, null);
        }
        StringBuilder log = new StringBuilder("[LABBIOME] palette per biome:");
        for (var entry : expected.entrySet()) {
            LabBiomeProcessor.Palette chosen = processor.paletteFor(biomes.getHolderOrThrow(entry.getKey()));
            String name = chosen == null ? null : chosen.name();
            log.append(' ').append(entry.getKey().location().getPath()).append("=").append(name);
            check(helper, java.util.Objects.equals(name, entry.getValue()),
                entry.getKey().location() + " should use palette " + entry.getValue() + " but uses " + name);
        }
        LOG.info(log.toString());
        helper.succeed();
    }

    /**
     * Fills the box and a 1-block margin around it with air, so the cells the template does not record, and the water next to the edge, look the same at every origin
     * (the test world has real terrain: caves, clay, deepslate, water; placing a template pushes water from a neighbour into a chain of waterloggable blocks).
     */
    private static void clearBox(ServerLevel level, BlockPos origin, net.minecraft.core.Vec3i size) {
        for (int x = -1; x <= size.getX(); x++) {
            for (int y = -1; y <= size.getY(); y++) {
                for (int z = -1; z <= size.getZ(); z++) {
                    level.setBlock(origin.offset(x, y, z), Blocks.AIR.defaultBlockState(), 2);
                }
            }
        }
    }

    /**
      * For each palette: places the template with it forced and compares with the pure template. The building (KEEP box) must not change, the lot must
      * change, the palette's expected effect appears, no top half of a tall plant is left without its bottom half and everything the palette
      * swapped must be able to exist where it ended up (a plant on a block that supports it). Places it like the real game (known shape + flags 18).
     */
    @GameTest(template = TEMPLATE, timeoutTicks = 600)
    public static void everyPaletteLeavesAValidLot(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        StructureTemplate lab = level.getStructureManager().get(LAB).orElseThrow();
        LabBiomeProcessor base = processor(level);
        BlockPos plainOrigin = new BlockPos(30000, 0, 31000);
        clearBox(level, plainOrigin, lab.getSize());
        lab.placeInWorld(level, plainOrigin, plainOrigin, new StructurePlaceSettings().setKnownShape(true), RandomSource.create(1), 18);
        int index = 0;
        for (LabBiomeProcessor.Palette palette : base.palettes()) {
            BlockPos origin = new BlockPos(30000 + (++index) * 100, 0, 31000);
            StructureProcessor forced = base.withForcedPalette(palette.name());
            clearBox(level, origin, lab.getSize());
            lab.placeInWorld(level, origin, origin, new StructurePlaceSettings().setKnownShape(true).addProcessor(forced), RandomSource.create(1), 18);
            int changed = 0;
            int absentExpected = 0;
            int supportChecked = 0;
            for (int x = 0; x < lab.getSize().getX(); x++) {
                for (int y = 0; y < lab.getSize().getY(); y++) {
                    for (int z = 0; z < lab.getSize().getZ(); z++) {
                        BlockPos rel = new BlockPos(x, y, z);
                        BlockPos pos = origin.offset(rel);
                        BlockState now = level.getBlockState(pos);
                        BlockState plain = level.getBlockState(plainOrigin.offset(rel));
                        if (KEEP.isInside(rel)) {
                            check(helper, now.equals(plain), palette.name() + ": the building changed at " + rel + ": " + plain + " -> " + now);
                            continue;
                        }
                        if (!now.equals(plain)) {
                            changed++;
                        }
                        Block block = now.getBlock();
                        // What changed (or sits on something that changed) must be able to exist there, if it already could in the pure template. As the real game
                        // (SinglePoolElement: known shape + flags 18) does NOT erase an unsupported plant when generating, it would stay there and fall at the first update.
                        if (!now.isAir()) {
                            BlockPos below = pos.below();
                            boolean belowChanged = !level.getBlockState(below).equals(level.getBlockState(plainOrigin.offset(rel).below()));
                            if (!now.equals(plain) || belowChanged) {
                                supportChecked++;
                                boolean plainOk = plain.isAir() || plain.canSurvive(level, plainOrigin.offset(rel));
                                if (plainOk && !now.canSurvive(level, pos)) {
                                    helper.fail(palette.name() + ": " + now + " at " + rel + " cannot survive on " + level.getBlockState(below));
                                }
                            }
                        }
                        if (block instanceof DoublePlantBlock && now.getValue(DoublePlantBlock.HALF) == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER) {
                            BlockState lower = level.getBlockState(pos.below());
                            check(helper, lower.is(block) && lower.getValue(DoublePlantBlock.HALF) == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER,
                                palette.name() + ": upper half without lower half at " + rel);
                        }
                    }
                }
            }
            // The expected effect of each palette on the lot (outside the building).
            Block gone = switch (palette.name()) {
                case "snowy", "badlands", "desert", "mushroom", "stony" -> Blocks.GRASS_BLOCK;
                case "taiga" -> Blocks.VINE;
                case "swamp" -> Blocks.PODZOL;
                default -> null;
            };
            if (gone != null) {
                for (int x = 0; x < lab.getSize().getX(); x++) {
                    for (int y = 7; y < lab.getSize().getY(); y++) {
                        for (int z = 0; z < lab.getSize().getZ(); z++) {
                            if (!KEEP.isInside(new BlockPos(x, y, z)) && level.getBlockState(origin.offset(x, y, z)).is(gone)) {
                                absentExpected++;
                            }
                        }
                    }
                }
                check(helper, absentExpected == 0, palette.name() + ": " + absentExpected + " x " + gone + " still in the lot");
            }
            check(helper, changed > 0, palette.name() + ": the palette changed nothing");
            LOG.info("[LABBIOME] palette {}: {} lot blocks changed ({} support checks), building untouched", palette.name(), changed, supportChecked);
        }
        helper.succeed();
    }
}
