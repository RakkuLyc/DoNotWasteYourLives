package com.donotwasteyourlives.gametest;

import com.donotwasteyourlives.DoNotWasteYourLives;
import com.donotwasteyourlives.ModItems;
import com.donotwasteyourlives.worldgen.LabChestPicker;
import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorList;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.slf4j.Logger;

/**
  * Tests of the underground bunker: structure file, loot table (always 1 Glorified Heart), biome tag,
  * draw of the single chest and placement with the JSON's processor (4 rotations, chunk by chunk). ./gradlew runGameTestServer
 */
@GameTestHolder(DoNotWasteYourLives.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BunkerGameTests {
    private static final Logger LOG = LogUtils.getLogger();
    private static final String TEMPLATE = "empty";
    private static final ResourceLocation BUNKER = ResourceLocation.fromNamespaceAndPath(DoNotWasteYourLives.MOD_ID, "underground_bunker");
    private static final ResourceLocation LOOT = ResourceLocation.fromNamespaceAndPath(DoNotWasteYourLives.MOD_ID, "chests/underground_bunker");
    private static final ResourceLocation PROCESSORS = ResourceLocation.fromNamespaceAndPath(DoNotWasteYourLives.MOD_ID, "underground_bunker_chests");
    private static final BoundingBox FOOTPRINT = new BoundingBox(1, 0, 11, 18, 16, 24);
    private static final Set<Integer> LEVELS = Set.of(2);
    private static final Set<net.minecraft.world.item.Item> SEEDS =
        Set.of(Items.WHEAT_SEEDS, Items.BEETROOT_SEEDS, Items.MELON_SEEDS, Items.PUMPKIN_SEEDS);

    private BunkerGameTests() {}

    private static void check(GameTestHelper helper, boolean condition, String message) {
        if (!condition) {
            helper.fail(message);
        }
    }

    private static StructureTemplate bunker(GameTestHelper helper) {
        return helper.getLevel().getStructureManager().get(BUNKER).orElseThrow(() -> new AssertionError("bunker template missing"));
    }

    @GameTest(template = TEMPLATE)
    public static void bunkerFileHasExpectedSizeAndNoContainers(GameTestHelper helper) {
        StructureTemplate t = bunker(helper);
        check(helper, t.getSize().getX() == 20 && t.getSize().getY() == 17 && t.getSize().getZ() == 26, "bunker size is " + t.getSize());
        for (net.minecraft.world.level.block.Block b : new net.minecraft.world.level.block.Block[] {
            Blocks.CHEST, Blocks.TRAPPED_CHEST, Blocks.ENDER_CHEST, Blocks.BARREL}) {
            int n = t.filterBlocks(BlockPos.ZERO, new StructurePlaceSettings(), b).size();
            check(helper, n == 0, "bunker file has " + n + " x " + b.getName().getString());
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void bunkerLootHasExactlyOneGlorifiedHeartAndFoodOrSeeds(GameTestHelper helper) {
        LootTable table = helper.getLevel().getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, LOOT));
        LootParams params = new LootParams.Builder(helper.getLevel())
            .withParameter(LootContextParams.ORIGIN, Vec3.ZERO).create(LootContextParamSets.CHEST);
        int minOthers = Integer.MAX_VALUE;
        for (int i = 0; i < 500; i++) {
            int hearts = 0;
            int others = 0;
            for (ItemStack stack : table.getRandomItems(params)) {
                if (stack.is(ModItems.GLORIFIED_HEART.get())) {
                    hearts += stack.getCount();
                } else {
                    others += stack.getCount();
                    check(helper, !stack.is(ModItems.BEATING_HEART.get()), "plain Heart in bunker loot");
                    check(helper, SEEDS.contains(stack.getItem()) || stack.has(DataComponents.FOOD), "unexpected item: " + stack);
                }
            }
            check(helper, hearts == 1, "roll " + i + " gave " + hearts + " Glorified Hearts");
            minOthers = Math.min(minOthers, others);
        }
        check(helper, minOthers >= 2, "a roll had only " + minOthers + " other items");
        helper.succeed();
    }

    /** The bunker tag is "overworld minus ocean, river and beach". */
    @GameTest(template = TEMPLATE)
    public static void bunkerBiomeTagExcludesWater(GameTestHelper helper) {
        var biomes = helper.getLevel().registryAccess().registryOrThrow(Registries.BIOME);
        var tag = net.minecraft.tags.TagKey.create(Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath(DoNotWasteYourLives.MOD_ID, "has_underground_bunker"));
        for (ResourceKey<Biome> in : List.of(Biomes.PLAINS, Biomes.FOREST, Biomes.DESERT, Biomes.SNOWY_PLAINS, Biomes.SWAMP, Biomes.WINDSWEPT_HILLS)) {
            check(helper, biomes.getHolderOrThrow(in).is(tag), in.location() + " should be allowed");
        }
        for (ResourceKey<Biome> out : List.of(Biomes.OCEAN, Biomes.DEEP_OCEAN, Biomes.WARM_OCEAN, Biomes.RIVER, Biomes.FROZEN_RIVER,
            Biomes.BEACH, Biomes.SNOWY_BEACH, Biomes.THE_END, Biomes.NETHER_WASTES)) {
            check(helper, !biomes.getHolderOrThrow(out).is(tag), out.location() + " should NOT be allowed");
        }
        helper.succeed();
    }

    private static Map<BlockPos, BlockState> plainCells(GameTestHelper helper, StructureTemplate t, BlockPos origin) {
        ServerLevel level = helper.getLevel();
        t.placeInWorld(level, origin, origin, new StructurePlaceSettings(), RandomSource.create(1), 2);
        Map<BlockPos, BlockState> cells = new HashMap<>();
        for (int x = 0; x < t.getSize().getX(); x++) {
            for (int y = 0; y < t.getSize().getY(); y++) {
                for (int z = 0; z < t.getSize().getZ(); z++) {
                    cells.put(new BlockPos(x, y, z), level.getBlockState(origin.offset(x, y, z)));
                }
            }
        }
        return cells;
    }

    @GameTest(template = TEMPLATE)
    public static void bunkerChestSpotIsAlwaysExactlyOne(GameTestHelper helper) {
        Map<BlockPos, BlockState> cells = plainCells(helper, bunker(helper), new BlockPos(50000, 0, 50000));
        Map<BlockPos, List<Direction>> candidates = LabChestPicker.candidates(cells, FOOTPRINT, LEVELS);
        StringBuilder map = new StringBuilder("[BUNKER] candidates on file y=2: " + candidates.size()
            + " (C = candidate, # = solid, . = air, o = other; x across, z down)\n");
        for (int z = 10; z <= 25; z++) {
            map.append(String.format("z=%2d ", z));
            for (int x = 0; x <= 19; x++) {
                BlockPos p = new BlockPos(x, 2, z);
                BlockState st = cells.get(p);
                map.append(candidates.containsKey(p) ? 'C' : st.isAir() ? '.'
                    : st.isSolidRender(EmptyBlockGetter.INSTANCE, BlockPos.ZERO) ? '#' : 'o');
            }
            map.append('\n');
        }
        LOG.info(map.toString());
        check(helper, candidates.size() >= 5, "only " + candidates.size() + " candidate spots");
        Map<BlockPos, Integer> usage = new HashMap<>();
        for (int seed = 0; seed < 2000; seed++) {
            List<LabChestPicker.Spot> spots = LabChestPicker.pick(cells, FOOTPRINT, LEVELS, 1, 1, new XoroshiroRandomSource(seed));
            check(helper, spots.size() == 1, "seed " + seed + " gave " + spots.size() + " chests");
            LabChestPicker.Spot s = spots.get(0);
            check(helper, candidates.containsKey(s.pos()) && candidates.get(s.pos()).contains(s.facing()), "spot outside candidates: " + s);
            usage.merge(s.pos(), 1, Integer::sum);
        }
        LOG.info("[BUNKER] 2000 seeds: {} different spots used of {} candidates", usage.size(), candidates.size());
        check(helper, usage.size() >= Math.min(candidates.size(), 5), "too few spots ever used: " + usage.size());
        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void bunkerPlacementGivesOneValidChestInEveryRotation(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        StructureTemplate t = bunker(helper);
        StructureProcessorList list = level.registryAccess().registryOrThrow(Registries.PROCESSOR_LIST)
            .getOrThrow(ResourceKey.create(Registries.PROCESSOR_LIST, PROCESSORS));
        int run = 0;
        for (Rotation rotation : Rotation.values()) {
            for (int k = 0; k < 3; k++) {
                BlockPos origin = new BlockPos(60000 + 100 * run, 0, 60000 + 100 * k);
                run++;
                BoundingBox box = t.getBoundingBox(new StructurePlaceSettings().setRotation(rotation), origin);
                for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++) {
                    for (int cz = box.minZ() >> 4; cz <= box.maxZ() >> 4; cz++) {
                        ChunkPos chunk = new ChunkPos(cx, cz);
                        BoundingBox part = new BoundingBox(chunk.getMinBlockX(), box.minY(), chunk.getMinBlockZ(),
                            chunk.getMaxBlockX(), box.maxY(), chunk.getMaxBlockZ());
                        StructurePlaceSettings settings = new StructurePlaceSettings().setRotation(rotation).setBoundingBox(part);
                        for (StructureProcessor p : list.list()) {
                            settings.addProcessor(p);
                        }
                        t.placeInWorld(level, origin, origin, settings, RandomSource.create(cx * 31L + cz), 2);
                    }
                }
                List<BlockPos> chests = new ArrayList<>();
                BlockPos.betweenClosedStream(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())
                    .forEach(p -> {
                        if (level.getBlockState(p).is(Blocks.CHEST)) {
                            chests.add(p.immutable());
                        }
                    });
                String where = rotation + " at " + origin;
                check(helper, chests.size() == 1, where + ": " + chests.size() + " chests, expected exactly 1");
                BlockPos p = chests.get(0);
                BlockState st = level.getBlockState(p);
                Direction f = st.getValue(ChestBlock.FACING);
                check(helper, level.getBlockState(p.relative(f.getOpposite())).isSolidRender(EmptyBlockGetter.INSTANCE, BlockPos.ZERO),
                    where + ": no solid wall behind the chest");
                check(helper, level.getBlockState(p.relative(f)).isAir() && level.getBlockState(p.above()).isAir(), where + ": chest blocked");
                check(helper, p.getY() - origin.getY() == 2, where + ": chest not on the floor level (y offset " + (p.getY() - origin.getY()) + ")");
                ChestBlockEntity chest = (ChestBlockEntity) level.getBlockEntity(p);
                check(helper, chest != null && chest.getLootTable() != null && chest.getLootTable().location().equals(LOOT),
                    where + ": wrong loot table");
                chest.unpackLootTable(null);
                int glorified = 0;
                for (int i = 0; i < chest.getContainerSize(); i++) {
                    if (chest.getItem(i).is(ModItems.GLORIFIED_HEART.get())) {
                        glorified += chest.getItem(i).getCount();
                    }
                }
                check(helper, glorified == 1, where + ": chest holds " + glorified + " Glorified Hearts");
            }
        }
        LOG.info("[BUNKER] {} placements (4 rotations x 3, chunk by chunk): exactly 1 chest with 1 Glorified Heart each", run);
        helper.succeed();
    }

    /** The final height is the natural terrain limited to "level ± distance to the pad": steps of 1 block, never a cliff. */
    @GameTest(template = TEMPLATE)
    public static void terrainPadTargetsAreSlopedAndExactInsideThePad(GameTestHelper helper) {
        for (int natural = 40; natural <= 90; natural++) {
            check(helper, com.donotwasteyourlives.worldgen.TerrainPadPiece.targetSurface(natural, 64, 0) == 64,
                "inside the pad the surface must be exactly the ground level (natural " + natural + ")");
        }
        check(helper, com.donotwasteyourlives.worldgen.TerrainPadPiece.targetSurface(80, 64, 3) == 67, "cut slope should be 1:1");
        check(helper, com.donotwasteyourlives.worldgen.TerrainPadPiece.targetSurface(50, 64, 3) == 61, "fill slope should be 1:1");
        check(helper, com.donotwasteyourlives.worldgen.TerrainPadPiece.targetSurface(66, 64, 3) == 66, "terrain within the slope is untouched");
        helper.succeed();
    }

    /** The game writes the pieces to disk and reads them back: the terrain piece must survive that. */
    @GameTest(template = TEMPLATE)
    public static void terrainPadPieceSurvivesSaveAndLoad(GameTestHelper helper) {
        var piece = new com.donotwasteyourlives.worldgen.TerrainPadPiece(new BoundingBox(1, 2, 3, 40, 90, 50), 61,
            new BoundingBox(10, 3, 12, 31, 80, 39));
        var context = net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext.fromLevel(helper.getLevel());
        var tag = piece.createTag(context);
        var loaded = new com.donotwasteyourlives.worldgen.TerrainPadPiece(tag);
        check(helper, loaded.getBoundingBox().equals(piece.getBoundingBox()), "bounding box changed after reload");
        check(helper, loaded.createTag(context).equals(tag), "piece data changed after reload");
        var structure = helper.getLevel().registryAccess().registryOrThrow(Registries.STRUCTURE)
            .get(ResourceLocation.fromNamespaceAndPath(DoNotWasteYourLives.MOD_ID, "underground_bunker"));
        check(helper, structure instanceof com.donotwasteyourlives.worldgen.AdaptedJigsawStructure, "bunker structure is " + structure);
        helper.succeed();
    }
}
