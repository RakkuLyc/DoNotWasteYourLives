package com.donotwasteyourlives.gametest;

import com.donotwasteyourlives.DoNotWasteYourLives;
import com.donotwasteyourlives.ModItems;
import com.donotwasteyourlives.worldgen.LabSpotPicker;
import com.donotwasteyourlives.worldgen.LabSpotsProcessor;
import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.level.levelgen.flat.FlatLayerInfo;
import net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings;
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
  * Tests of the underground bunker: structure file and its 36 chest markers, loot tables (the Glorified chest always holds
  * exactly 1 Glorified Heart), biome tag, the draw of 4-15 chests and placement with the JSON's processor (4 rotations, chunk by chunk). ./gradlew runGameTestServer
 */
@GameTestHolder(DoNotWasteYourLives.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BunkerGameTests {
    private static final Logger LOG = LogUtils.getLogger();
    private static final String TEMPLATE = "empty";
    private static final ResourceLocation BUNKER = ResourceLocation.fromNamespaceAndPath(DoNotWasteYourLives.MOD_ID, "underground_bunker");
    private static final ResourceLocation LOOT = ResourceLocation.fromNamespaceAndPath(DoNotWasteYourLives.MOD_ID, "chests/underground_bunker");
    /** The table of the chest that holds the Glorified Heart (it includes {@link #LOOT}). */
    private static final ResourceLocation GLORIFIED_LOOT = ResourceLocation.fromNamespaceAndPath(DoNotWasteYourLives.MOD_ID, "chests/underground_bunker_glorified");
    private static final ResourceLocation PROCESSORS = ResourceLocation.fromNamespaceAndPath(DoNotWasteYourLives.MOD_ID, "underground_bunker_chests");
    /** The items approved by the author (2026-12-15): the laboratory's list, plus diamond, enchanted book, ender pearl, netherite scrap and ingot, totem of undying. */
    private static final Set<net.minecraft.world.item.Item> ALLOWED = Set.of(
        Items.WHEAT_SEEDS, Items.BEETROOT_SEEDS, Items.MELON_SEEDS, Items.PUMPKIN_SEEDS, Items.BREAD, Items.APPLE, Items.CARROT,
        Items.BAKED_POTATO, Items.COOKED_CHICKEN, Items.DRIED_KELP,
        Items.GLASS_BOTTLE, Items.REDSTONE, Items.GLOWSTONE_DUST, Items.GUNPOWDER, Items.SUGAR, Items.SPIDER_EYE, Items.NETHER_WART,
        Items.SLIME_BALL, Items.FERMENTED_SPIDER_EYE, Items.BLAZE_POWDER, Items.POTION,
        Items.PAPER, Items.BOOK, Items.INK_SAC, Items.FEATHER, Items.WRITABLE_BOOK, Items.COMPASS, Items.CLOCK,
        Items.TORCH, Items.IRON_NUGGET, Items.COAL, Items.BONE_MEAL, Items.STRING, Items.ARROW, Items.LEATHER, Items.SHEARS,
        Items.FLINT_AND_STEEL, Items.BUCKET,
        Items.COPPER_INGOT, Items.IRON_INGOT, Items.GOLD_NUGGET, Items.LAPIS_LAZULI, Items.GOLD_INGOT, Items.EMERALD,
        Items.GOLDEN_CARROT, Items.GOLDEN_APPLE, Items.NAME_TAG, Items.EXPERIENCE_BOTTLE, Items.ENCHANTED_GOLDEN_APPLE,
        Items.DIAMOND, Items.ENCHANTED_BOOK, Items.ENDER_PEARL, Items.NETHERITE_SCRAP, Items.NETHERITE_INGOT, Items.TOTEM_OF_UNDYING);

    private BunkerGameTests() {}

    private static void check(GameTestHelper helper, boolean condition, String message) {
        if (!condition) {
            helper.fail(message);
        }
    }

    private static StructureTemplate bunker(GameTestHelper helper) {
        return helper.getLevel().getStructureManager().get(BUNKER).orElseThrow(() -> new AssertionError("bunker template missing"));
    }

    private static LabSpotsProcessor spots(GameTestHelper helper) {
        StructureProcessorList list = helper.getLevel().registryAccess().registryOrThrow(Registries.PROCESSOR_LIST)
            .getOrThrow(ResourceKey.create(Registries.PROCESSOR_LIST, PROCESSORS));
        return list.list().stream().filter(LabSpotsProcessor.class::isInstance).map(LabSpotsProcessor.class::cast).findFirst()
            .orElseThrow(() -> new AssertionError("the bunker processor list has no lab_spots processor"));
    }

    /**
     * The file holds 36 chest MARKERS (the author's hand-placed spots): exactly the 36 spots of the processor's data, with the same
     * facing, all single chests, and no other container.
     */
    @GameTest(template = TEMPLATE)
    public static void bunkerFileHasTheExpectedSizeAndTheMarkersOfTheData(GameTestHelper helper) {
        StructureTemplate t = bunker(helper);
        check(helper, t.getSize().getX() == 32 && t.getSize().getY() == 27 && t.getSize().getZ() == 44, "bunker size is " + t.getSize());
        for (net.minecraft.world.level.block.Block b : new net.minecraft.world.level.block.Block[] {
            Blocks.TRAPPED_CHEST, Blocks.ENDER_CHEST, Blocks.BARREL}) {
            int n = t.filterBlocks(BlockPos.ZERO, new StructurePlaceSettings(), b).size();
            check(helper, n == 0, "bunker file has " + n + " x " + b.getName().getString());
        }
        Map<BlockPos, BlockState> markers = new HashMap<>();
        for (StructureTemplate.StructureBlockInfo info : t.filterBlocks(BlockPos.ZERO, new StructurePlaceSettings(), Blocks.CHEST)) {
            markers.put(info.pos(), info.state());
            check(helper, info.nbt() == null, "marker at " + info.pos() + " carries block entity data");
            check(helper, info.state().getValue(ChestBlock.TYPE) == net.minecraft.world.level.block.state.properties.ChestType.SINGLE,
                "marker at " + info.pos() + " is half of a double chest");
        }
        LabSpotsProcessor proc = spots(helper);
        check(helper, markers.size() == 36 && proc.spots().size() == 36, "markers in the file: " + markers.size() + ", spots in the data: " + proc.spots().size());
        for (LabSpotsProcessor.Spot spot : proc.spots()) {
            BlockState st = markers.get(spot.pos());
            check(helper, st != null, "the data has a spot at " + spot.pos() + " but the file has no chest marker there");
            check(helper, st.getValue(ChestBlock.FACING) == spot.facing(), "spot " + spot.pos() + " faces " + spot.facing() + " in the data and "
                + st.getValue(ChestBlock.FACING) + " in the file");
        }
        // the ore wall: 10 markers, free cells in the file (the ore comes from the processor), none of them a chest spot
        check(helper, proc.oreMarkers().size() == 10, "ore markers in the data: " + proc.oreMarkers().size());
        for (BlockPos m : proc.oreMarkers()) {
            check(helper, !markers.containsKey(m), "ore marker " + m + " is also a chest spot");
            BlockState cell = t.filterBlocks(BlockPos.ZERO, new StructurePlaceSettings(), Blocks.CAVE_AIR).stream().anyMatch(i -> i.pos().equals(m))
                ? Blocks.CAVE_AIR.defaultBlockState() : Blocks.STONE.defaultBlockState();
            check(helper, cell.is(Blocks.CAVE_AIR), "ore marker " + m + " is not a free cell (cave air) in the file");
        }
        helper.succeed();
    }

    private static LootTable table(GameTestHelper helper, ResourceLocation id) {
        return helper.getLevel().getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, id));
    }

    private static LootParams chestParams(GameTestHelper helper) {
        return new LootParams.Builder(helper.getLevel()).withParameter(LootContextParams.ORIGIN, Vec3.ZERO).create(LootContextParamSets.CHEST);
    }

    /** Every stack must be an approved item and never a Heart of any kind. The separate enchanted golden apple roll is not counted as a stack of the 2-4 rolls. */
    private static int checkOthers(GameTestHelper helper, List<ItemStack> stacks, String table) {
        int counted = 0;
        for (ItemStack stack : stacks) {
            check(helper, !stack.is(ModItems.BEATING_HEART.get()), "plain Heart in " + table);
            check(helper, !stack.is(ModItems.GLORIFIED_HEART.get()), "Glorified Heart in " + table);
            check(helper, ALLOWED.contains(stack.getItem()), "unexpected item in " + table + ": " + stack);
            counted += stack.is(Items.ENCHANTED_GOLDEN_APPLE) ? 0 : 1;
        }
        return counted;
    }

    /** The common loot (every chest): no Heart of any kind, only approved items, 2 to 4 stacks plus at most one separate enchanted golden apple. */
    @GameTest(template = TEMPLATE)
    public static void bunkerLootHasNoHeartOnlyApprovedItemsAndTwoToFourStacks(GameTestHelper helper) {
        LootTable table = table(helper, LOOT);
        LootParams params = chestParams(helper);
        for (int i = 0; i < 2000; i++) {
            List<ItemStack> stacks = table.getRandomItems(params);
            int counted = checkOthers(helper, stacks, "bunker loot");
            check(helper, counted >= 2 && counted <= 4, "roll " + i + " had " + counted + " stacks");
            check(helper, stacks.size() - counted <= 1, "roll " + i + " had more than one enchanted golden apple");
        }
        helper.succeed();
    }

    /**
     * The odds of the common table (weights 238 in total, a separate 2% roll for the enchanted golden apple): 20,000 chests, about 60,000 draws. Each item must come out
     * within a wide band around its expected count (a bit over 4 standard deviations), so a wrong weight fails and normal luck does not.
     */
    @GameTest(template = TEMPLATE, timeoutTicks = 1200)
    public static void bunkerLootOddsMatchTheApprovedWeights(GameTestHelper helper) {
        LootTable table = table(helper, LOOT);
        LootParams params = chestParams(helper);
        int chests = 20000;
        Map<net.minecraft.world.item.Item, Integer> count = new HashMap<>();
        int draws = 0;
        int apples = 0;
        int enchantedBooks = 0;
        int booksWithoutEnchantment = 0;
        for (int i = 0; i < chests; i++) {
            for (ItemStack stack : table.getRandomItems(params)) {
                if (stack.is(Items.ENCHANTED_GOLDEN_APPLE)) {
                    apples++;
                    continue;
                }
                draws++;
                count.merge(stack.getItem(), 1, Integer::sum);
                if (stack.is(Items.ENCHANTED_BOOK)) {
                    enchantedBooks++;
                    var stored = stack.get(DataComponents.STORED_ENCHANTMENTS);
                    booksWithoutEnchantment += stored == null || stored.isEmpty() ? 1 : 0;
                }
            }
        }
        check(helper, booksWithoutEnchantment == 0, booksWithoutEnchantment + " enchanted books without an enchantment");
        // enchanted golden apple: 2% per chest = 400 expected
        check(helper, apples > 300 && apples < 500, "enchanted golden apples: " + apples + " of " + chests + " chests (expected about 400)");
        // weight / 238 of the draws: [item, weight]
        Object[][] expected = {{Items.DIAMOND, 4}, {Items.ENCHANTED_BOOK, 4}, {Items.ENDER_PEARL, 3}, {Items.NETHERITE_SCRAP, 2}, {Items.NETHERITE_INGOT, 1},
            {Items.TOTEM_OF_UNDYING, 1}, {Items.GOLDEN_APPLE, 4}, {Items.EXPERIENCE_BOTTLE, 4}, {Items.EMERALD, 4}, {Items.GOLD_INGOT, 5}, {Items.IRON_INGOT, 8},
            {Items.GOLDEN_CARROT, 4}, {Items.NAME_TAG, 2}};
        StringBuilder log = new StringBuilder("[BUNKER-LOOT] " + draws + " draws from " + chests + " chests; enchanted golden apple " + apples + ":");
        for (Object[] e : expected) {
            net.minecraft.world.item.Item item = (net.minecraft.world.item.Item) e[0];
            double p = (Integer) e[1] / 238.0;
            double mean = draws * p;
            double sigma = Math.sqrt(draws * p * (1 - p));
            int got = count.getOrDefault(item, 0);
            log.append(String.format(" %s %d (expected %.0f)", net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).getPath(), got, mean));
            check(helper, Math.abs(got - mean) <= 4.5 * sigma, net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item) + " came out " + got + " times, expected "
                + String.format("%.0f", mean) + " +- " + String.format("%.0f", 4.5 * sigma));
        }
        LOG.info(log.toString());
        helper.succeed();
    }

    /** The Glorified chest: always exactly 1 Glorified Heart, plus one roll of the common loot. */
    @GameTest(template = TEMPLATE)
    public static void bunkerGlorifiedLootHasExactlyOneGlorifiedHeartPlusTheCommonLoot(GameTestHelper helper) {
        LootTable table = table(helper, GLORIFIED_LOOT);
        LootParams params = chestParams(helper);
        for (int i = 0; i < 1000; i++) {
            int hearts = 0;
            List<ItemStack> others = new ArrayList<>();
            for (ItemStack stack : table.getRandomItems(params)) {
                if (stack.is(ModItems.GLORIFIED_HEART.get())) {
                    hearts += stack.getCount();
                } else {
                    others.add(stack);
                }
            }
            int counted = checkOthers(helper, others, "Glorified loot");
            check(helper, hearts == 1, "roll " + i + " gave " + hearts + " Glorified Hearts");
            check(helper, counted >= 2 && counted <= 4, "roll " + i + " had " + counted + " other stacks");
        }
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

    /**
     * Places the bunker with the JSON's processors, chunk by chunk like world generation, in the 4 rotations and at several positions,
     * and compares the world with the processor's own plan: the drawn chests (position, rotated facing, loot table), exactly one
     * Glorified chest, and every other marker turned into cave air (no chest left over, no block entity left over).
     */
    @GameTest(template = TEMPLATE, timeoutTicks = 3000)
    public static void bunkerPlacementFollowsThePlanInEveryRotation(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        StructureTemplate t = bunker(helper);
        LabSpotsProcessor proc = spots(helper);
        StructureProcessorList list = level.registryAccess().registryOrThrow(Registries.PROCESSOR_LIST)
            .getOrThrow(ResourceKey.create(Registries.PROCESSOR_LIST, PROCESSORS));
        int run = 0;
        int totalChests = 0;
        for (Rotation rotation : Rotation.values()) {
            for (int k = 0; k < 4; k++) {
                BlockPos origin = new BlockPos(60000 + 120 * run, 0, 60000 + 120 * k);
                run++;
                StructurePlaceSettings rot = new StructurePlaceSettings().setRotation(rotation);
                BoundingBox box = t.getBoundingBox(rot, origin);
                // the test world may have vanilla dungeons (with chests) in this spot: start from empty space
                for (BlockPos cell : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
                    level.setBlock(cell, Blocks.AIR.defaultBlockState(), 2);
                }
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
                String where = rotation + " at " + origin;
                LabSpotsProcessor.Plan plan = proc.plan(origin);
                Map<BlockPos, String> expected = new HashMap<>();   // world position -> facing + loot table
                int glorified = 0;
                for (LabSpotPicker.Chest c : plan.chests()) {
                    LabSpotsProcessor.Spot s = proc.spots().get(c.spot());
                    BlockPos world = origin.offset(StructureTemplate.calculateRelativePosition(rot, s.pos()));
                    expected.put(world, rotation.rotate(s.facing()) + " " + (c.heart() ? proc.heartLootTable() : proc.lootTable()));
                    glorified += c.heart() ? 1 : 0;
                }
                check(helper, plan.chests().size() >= 4 && plan.chests().size() <= 15, where + ": planned " + plan.chests().size() + " chests");
                check(helper, glorified == 1, where + ": planned " + glorified + " Glorified chests");
                Map<BlockPos, String> found = new HashMap<>();
                for (BlockPos p : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
                    if (level.getBlockState(p).is(Blocks.CHEST)) {
                        BlockEntity be = level.getBlockEntity(p);
                        check(helper, be instanceof ChestBlockEntity, where + ": no chest block entity at " + p);
                        found.put(p.immutable(), level.getBlockState(p).getValue(ChestBlock.FACING) + " " + ((ChestBlockEntity) be).getLootTable().location());
                    }
                }
                check(helper, found.equals(expected), where + ": chests in the world differ from the plan: expected " + expected.size()
                    + " found " + found.size());
                for (LabSpotsProcessor.Spot s : proc.spots()) {
                    BlockPos world = origin.offset(StructureTemplate.calculateRelativePosition(rot, s.pos()));
                    if (!expected.containsKey(world)) {
                        check(helper, level.getBlockState(world).is(Blocks.CAVE_AIR), where + ": undrawn spot " + world + " is " + level.getBlockState(world));
                        check(helper, level.getBlockEntity(world) == null, where + ": undrawn spot " + world + " kept a block entity");
                    }
                }
                // the ore wall: always all 10 markers, each one the block the plan says (the bunker also has decorative metal blocks, so no count of the whole box)
                check(helper, plan.ores().size() == 10 && plan.ores().stream().allMatch(java.util.Optional::isPresent), where + ": the plan does not hold 10 ores");
                for (int m = 0; m < proc.oreMarkers().size(); m++) {
                    BlockPos world = origin.offset(StructureTemplate.calculateRelativePosition(rot, proc.oreMarkers().get(m)));
                    check(helper, level.getBlockState(world).is(plan.ores().get(m).orElseThrow()), where + ": ore marker " + m + " at " + world + " is "
                        + level.getBlockState(world) + ", planned " + plan.ores().get(m).orElseThrow());
                }
                totalChests += found.size();
            }
        }
        LOG.info("[BUNKER] {} placements (4 rotations, chunk by chunk): {} chests, 1 Glorified chest each", run, totalChests);
        helper.succeed();
    }

    /** The data over thousands of positions: every count from 4 to 15, every spot used, exactly 1 Glorified chest. */
    @GameTest(template = TEMPLATE)
    public static void bunkerPlansHaveTheWantedDistribution(GameTestHelper helper) {
        LabSpotsProcessor proc = spots(helper);
        int[] counts = new int[16];
        int[] used = new int[proc.spots().size()];
        Map<net.minecraft.world.level.block.Block, Integer> oreCount = new HashMap<>();
        for (int i = 0; i < 6000; i++) {
            LabSpotsProcessor.Plan plan = proc.plan(new BlockPos(i * 37 - 90000, 0, i * 91 + 5));
            counts[plan.chests().size()]++;
            int hearts = 0;
            for (LabSpotPicker.Chest c : plan.chests()) {
                used[c.spot()]++;
                hearts += c.heart() ? 1 : 0;
            }
            check(helper, hearts == 1, "plan " + i + " has " + hearts + " Glorified chests");
            check(helper, plan.ores().size() == 10 && plan.ores().stream().allMatch(java.util.Optional::isPresent), "plan " + i + " does not hold 10 ores");
            for (java.util.Optional<net.minecraft.world.level.block.Block> o : plan.ores()) {
                oreCount.merge(o.orElseThrow(), 1, Integer::sum);
            }
        }
        double oreTotal = oreCount.values().stream().mapToInt(Integer::intValue).sum();
        double ironShare = oreCount.getOrDefault(Blocks.IRON_BLOCK, 0) / oreTotal;
        double goldShare = oreCount.getOrDefault(Blocks.GOLD_BLOCK, 0) / oreTotal;
        double diamondShare = oreCount.getOrDefault(Blocks.DIAMOND_BLOCK, 0) / oreTotal;
        LOG.info("[BUNKER] ore shares over 6000 plans: iron {} gold {} diamond {}", ironShare, goldShare, diamondShare);
        check(helper, Math.abs(ironShare - 50 / 175.0) < 0.02 && Math.abs(goldShare - 100 / 175.0) < 0.02 && Math.abs(diamondShare - 25 / 175.0) < 0.02,
            "ore shares " + ironShare + " / " + goldShare + " / " + diamondShare + ", wanted 0.286 / 0.571 / 0.143 (iron 50, gold 100, diamond 25)");
        for (int n = 0; n < 16; n++) {
            check(helper, (n >= 4) == (counts[n] > 0), "chest count " + n + " came out " + counts[n] + " times");
            if (n >= 4) {
                check(helper, counts[n] > 6000 / 12 / 2, "chest count " + n + " is too rare: " + counts[n]);
            }
        }
        for (int i = 0; i < used.length; i++) {
            check(helper, used[i] > 0, "spot " + i + " is never drawn");
        }
        LOG.info("[BUNKER] 6000 plans, chest counts 4..15: {}", java.util.Arrays.toString(java.util.Arrays.copyOfRange(counts, 4, 16)));
        helper.succeed();
    }

    /**
     * The author ACCEPTED (2026-12-15) that with the exclusion zone of EXCLUSION_CHUNKS = 4 chunks a lab and a bunker can touch at their outer edges in the worst case
     * (measured with runSmokeOverlapClient: about 1% of the blocks of the structure placed first, in the lab's lot and fence). Each building is placed at the corner of its
     * start chunk and rotated around it (JigsawPlacement), so it reaches up to its biggest horizontal side from the corner (the bunker also has the terrain pad: margin + blend).
     * Start chunks more than EXCLUSION_CHUNKS apart have corners at least (EXCLUSION_CHUNKS + 1) * 16 blocks apart. This test does NOT demand that this exceeds the two reaches; it fails
     * when the worst-case overlap grows beyond what was accepted (boxes 4 blocks, boxes with the terrain pad 32: 18 until the 16-block yard in front of the bunker's door, 2026-12-15), so a bigger template or a bigger pad forces a new decision.
     */
    @GameTest(template = TEMPLATE)
    public static void worstCaseTouchOfLabAndBunkerStaysWithinTheAcceptedAmount(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        StructureTemplate lab = level.getStructureManager().get(ResourceLocation.fromNamespaceAndPath(DoNotWasteYourLives.MOD_ID, "abandoned_lab")).orElseThrow();
        int labReach = reach(lab);
        var structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE)
            .get(ResourceLocation.fromNamespaceAndPath(DoNotWasteYourLives.MOD_ID, "underground_bunker"));
        check(helper, structure instanceof com.donotwasteyourlives.worldgen.AdaptedJigsawStructure, "bunker structure is " + structure);
        var adapted = (com.donotwasteyourlives.worldgen.AdaptedJigsawStructure) structure;
        int boxReach = reach(bunker(helper));
        int regionReach = boxReach + Math.max(adapted.padMargin(), adapted.frontMargin()) + adapted.blend(); // the yard in front of the door is the widest margin
        int gap = (com.donotwasteyourlives.worldgen.RaritySimulator.EXCLUSION_CHUNKS + 1) * 16;
        int boxOverlap = Math.max(0, labReach + boxReach - gap);
        int regionOverlap = Math.max(0, labReach + regionReach - gap);
        LOG.info("[BUNKER] lab reach {}, bunker box reach {}, with pad {} (front {}) + blend {}: {}; guaranteed corner gap {}; worst-case overlap: boxes {} blocks, with the terrain pad {} blocks (accepted: 4 and 32)",
            labReach, boxReach, adapted.padMargin(), adapted.frontMargin(), adapted.blend(), regionReach, gap, boxOverlap, regionOverlap);
        check(helper, boxOverlap <= 4 && regionOverlap <= 32, "the worst-case overlap of a lab and a bunker grew beyond the accepted amount: boxes " + boxOverlap
            + " (accepted 4), with the terrain pad " + regionOverlap + " (accepted 32)");
        helper.succeed();
    }

    /** The farthest a template's box goes from the corner it is placed at, over the 4 rotations (blocks, to the last block). */
    private static int reach(StructureTemplate t) {
        int reach = 0;
        for (Rotation rotation : Rotation.values()) {
            BoundingBox box = t.getBoundingBox(new StructurePlaceSettings().setRotation(rotation), BlockPos.ZERO);
            reach = Math.max(reach, Math.max(Math.max(Math.abs(box.minX()), Math.abs(box.maxX())), Math.max(Math.abs(box.minZ()), Math.abs(box.maxZ()))));
        }
        return reach;
    }

    /** Inside the pad the surface is exactly the level; outside it nothing is cut (higher terrain stays) and lower terrain is filled flat up to the level. */
    @GameTest(template = TEMPLATE)
    public static void terrainPadIsExactInsideAndOnlyFillsOutside(GameTestHelper helper) {
        for (int natural = 40; natural <= 90; natural++) {
            check(helper, com.donotwasteyourlives.worldgen.TerrainPadPiece.targetSurface(natural, 64, 0) == 64,
                "inside the pad the surface must be exactly the ground level (natural " + natural + ")");
        }
        for (int d = 1; d <= 12; d++) {
            check(helper, com.donotwasteyourlives.worldgen.TerrainPadPiece.targetSurface(80, 64, d) == 80, "higher terrain outside the pad must not be cut (distance " + d + ")");
            check(helper, com.donotwasteyourlives.worldgen.TerrainPadPiece.targetSurface(50, 64, d) == 64, "lower terrain outside the pad must be filled flat to the level (distance " + d + ")");
            check(helper, com.donotwasteyourlives.worldgen.TerrainPadPiece.targetSurface(66, 64, d) == 66, "slightly higher terrain is untouched (distance " + d + ")");
            check(helper, com.donotwasteyourlives.worldgen.TerrainPadPiece.targetSurface(64, 64, d) == 64, "terrain already at the level is untouched (distance " + d + ")");
        }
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

    /**
     * A cave or ravine that opens at the surface (the generator says there is ground, the world has none) must still end at the level: solid blocks left
     * above it inside the pad are cut, and the hole gets a solid cap at the level, in the surface material of the terrain around it, while the cave
     * below stays. Outside the pad nothing is cut.
     */
    @GameTest(template = TEMPLATE)
    public static void terrainPadCapsCarvedColumns(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        int x0 = origin.getX(), z = origin.getZ(), s = 100;
        // columns: 0..2 inside the pad, 3..5 outside it; in each group: whole, hole 2 deep, hole 20 deep
        int[] depth = {0, 2, 20, 0, 2, 20};
        for (int natural : new int[] {s + 8, s, s - 6}) {
            var generator = flatGenerator(level, natural);
            var piece = new com.donotwasteyourlives.worldgen.TerrainPadPiece(new BoundingBox(x0, 0, z, x0 + 5, 200, z), s,
                new BoundingBox(x0, 0, z, x0 + 2, 200, z));
            List<List<BlockState>> results = new ArrayList<>();
            for (boolean split : new boolean[] {false, true}) {
                carvedColumns(level, x0, z, natural, depth);
                List<BoundingBox> chunks = split
                    ? List.of(new BoundingBox(x0 + 3, 0, z, x0 + 5, 200, z), new BoundingBox(x0, 0, z, x0 + 2, 200, z))
                    : List.of(new BoundingBox(x0, 0, z, x0 + 5, 200, z));
                for (BoundingBox chunk : chunks) {
                    piece.postProcess(level, level.structureManager(), generator, level.getRandom(), chunk, new ChunkPos(origin), origin);
                }
                List<BlockState> snapshot = new ArrayList<>();
                for (int i = 0; i < depth.length; i++) {
                    for (int y = s - 30; y <= s + 12; y++) {
                        snapshot.add(level.getBlockState(new BlockPos(x0 + i, y, z)));
                    }
                }
                results.add(snapshot);
            }
            check(helper, results.get(0).equals(results.get(1)), "natural " + natural + ": the result depends on how the piece is split into chunks");

            for (int i = 0; i < depth.length; i++) {
                String where = "natural " + natural + ", column " + i + " (" + (i < 3 ? "pad" : "outside") + ", hole " + depth[i] + ")";
                boolean inPad = i < 3;
                int floor = natural - depth[i]; // highest solid block before the piece ran
                boolean reachesLevel = depth[i] > 0 && floor < s;
                if (!inPad && natural > s) {
                    for (int y = s + 1; y <= natural; y++) {
                        boolean air = level.getBlockState(new BlockPos(x0 + i, y, z)).isAir();
                        check(helper, air == (y > floor), where + ": terrain above the level outside the pad changed at y " + y);
                    }
                } else {
                    for (int y = s + 1; y <= s + 12; y++) {
                        check(helper, level.getBlockState(new BlockPos(x0 + i, y, z)).isAir(), where + ": something is left above the level at y " + y);
                    }
                }
                if (!inPad && natural > s && !reachesLevel) {
                    continue; // nothing to do there: the column keeps its own blocks
                }
                check(helper, level.getBlockState(new BlockPos(x0 + i, s, z)).is(Blocks.SAND), where + ": surface is "
                    + level.getBlockState(new BlockPos(x0 + i, s, z)) + ", expected the sand around it");
                for (int y = s - 1; y >= s - 2; y--) {
                    BlockState below = level.getBlockState(new BlockPos(x0 + i, y, z));
                    check(helper, !below.isAir() && !(below.getBlock() instanceof net.minecraft.world.level.block.FallingBlock),
                        where + ": no solid support at y " + y + " (" + below + ")");
                }
                if (depth[i] == 20) {
                    // the cap is 3 blocks, measured from the level or from the old surface, whichever is lower; the cave below stays
                    int underCap = Math.min(natural, s) - 3;
                    check(helper, level.getBlockState(new BlockPos(x0 + i, underCap, z)).isAir(), where + ": the cave was filled below y " + underCap);
                }
            }

            // a chunk with no whole column to copy from: grass over dirt
            carvedColumns(level, x0, z, natural, new int[] {20});
            piece.postProcess(level, level.structureManager(), generator, level.getRandom(), new BoundingBox(x0, 0, z, x0, 200, z),
                new ChunkPos(origin), origin);
            check(helper, level.getBlockState(new BlockPos(x0, s, z)).is(Blocks.GRASS_BLOCK), "natural " + natural + ": lone hole has no grass on top");
            check(helper, level.getBlockState(new BlockPos(x0, s - 1, z)).is(Blocks.DIRT), "natural " + natural + ": lone hole has no dirt under the grass");
        }
        carvedColumns(level, x0, z, s - 40, depth); // leave nothing behind
        helper.succeed();
    }

    /**
     * A structure generated under water must not soak it up: the waterlogged blocks are only the ones the file itself has, the same as in air.
     * (NeoForge: {@code liquid_settings} of the structure; Forge 1.20.1 has no such option.)
     */
    @GameTest(template = TEMPLATE)
    public static void structuresGeneratedInWaterAreNotWaterlogged(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var generator = flatGenerator(level, 150);
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        for (String name : new String[] {"abandoned_lab", "underground_bunker"}) {
            var structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE)
                .get(ResourceLocation.fromNamespaceAndPath(DoNotWasteYourLives.MOD_ID, name));
            var start = structure.generate(level.registryAccess(), generator, generator.getBiomeSource(), level.getChunkSource().randomState(),
                level.getStructureManager(), 1L, new ChunkPos(origin), 0, level, biome -> true);
            check(helper, start.isValid(), name + " did not generate");
            var building = start.getPieces().stream()
                .filter(net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece.class::isInstance).findFirst().orElseThrow();
            BoundingBox box = building.getBoundingBox();
            int[] waterlogged = new int[2];
            int waterloggable = 0;
            for (int run = 0; run < 2; run++) {
                BlockState around = run == 0 ? Blocks.AIR.defaultBlockState() : Blocks.WATER.defaultBlockState();
                for (BlockPos p : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
                    level.setBlock(p, around, 2);
                }
                building.postProcess(level, level.structureManager(), generator, RandomSource.create(1L), box, new ChunkPos(origin), origin);
                waterloggable = 0;
                for (BlockPos p : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
                    BlockState state = level.getBlockState(p);
                    if (state.hasProperty(BlockStateProperties.WATERLOGGED)) {
                        waterloggable++;
                        if (state.getValue(BlockStateProperties.WATERLOGGED)) {
                            waterlogged[run]++;
                        }
                    }
                }
            }
            for (BlockPos p : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
                level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
            }
            LOG.info("[WATER] {}: {} waterloggable blocks, waterlogged in air {}, in water {}", name, waterloggable, waterlogged[0], waterlogged[1]);
            check(helper, waterloggable > 100, name + ": only " + waterloggable + " waterloggable blocks, the test proves nothing");
            check(helper, waterlogged[1] == waterlogged[0], name + ": " + waterlogged[1] + " waterlogged blocks in water, " + waterlogged[0] + " in air");
        }
        helper.succeed();
    }

    private static FlatLevelSource flatGenerator(ServerLevel level, int top) {
        var plains = level.registryAccess().registryOrThrow(Registries.BIOME).getHolderOrThrow(Biomes.PLAINS);
        var settings = new FlatLevelGeneratorSettings(java.util.Optional.empty(), plains, List.of());
        settings.getLayersInfo().add(new FlatLayerInfo(top - level.getMinBuildHeight() + 1, Blocks.STONE));
        settings.updateLayers();
        return new FlatLevelSource(settings);
    }

    /** Stone up to {@code natural} with sand on top, then an open hole {@code depth[i]} deep in column i. */
    private static void carvedColumns(ServerLevel level, int x0, int z, int natural, int[] depth) {
        for (int i = 0; i < depth.length; i++) {
            for (int y = 60; y <= 150; y++) {
                BlockState state = y > natural - depth[i] || y < 66 ? Blocks.AIR.defaultBlockState()
                    : y == natural ? Blocks.SAND.defaultBlockState() : Blocks.STONE.defaultBlockState();
                level.setBlock(new BlockPos(x0 + i, y, z), state, 2);
            }
        }
    }
}
