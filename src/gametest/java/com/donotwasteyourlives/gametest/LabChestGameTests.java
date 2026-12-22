package com.donotwasteyourlives.gametest;

import com.donotwasteyourlives.DoNotWasteYourLives;
import com.donotwasteyourlives.ModItems;
import com.donotwasteyourlives.worldgen.LabSpotPicker;
import com.donotwasteyourlives.worldgen.LabSpotsProcessor;
import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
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
  * Tests of the laboratory chest draw (loot table, choice of spots and placement with the processor
  * loaded from the mod's JSON, in the 4 rotations and chunk by chunk as the game generates). Run with: ./gradlew runGameTestServer
 */
@GameTestHolder(DoNotWasteYourLives.MOD_ID)
@PrefixGameTestTemplate(false)
public final class LabChestGameTests {
    private static final Logger LOG = LogUtils.getLogger();
    private static final String TEMPLATE = "empty";
    private static final ResourceLocation LAB = ResourceLocation.fromNamespaceAndPath(DoNotWasteYourLives.MOD_ID, "abandoned_lab");
    private static final ResourceLocation LAB_LOOT = ResourceLocation.fromNamespaceAndPath(DoNotWasteYourLives.MOD_ID, "chests/abandoned_lab");
    /** The table of a chest that also holds a Heart (it includes {@link #LAB_LOOT}). */
    private static final ResourceLocation LAB_HEART_LOOT = ResourceLocation.fromNamespaceAndPath(DoNotWasteYourLives.MOD_ID, "chests/abandoned_lab_heart");
    private static final ResourceLocation LAB_PROCESSORS = ResourceLocation.fromNamespaceAndPath(DoNotWasteYourLives.MOD_ID, "abandoned_lab_chests");
    private static final BoundingBox FOOTPRINT = new BoundingBox(4, 0, 8, 37, 22, 33);
    private static final Set<Integer> LEVELS = Set.of(2, 8);
    /** The loot list approved by the author (2026-12-15): food and seeds as before, plus the laboratory-themed items. */
    private static final Set<net.minecraft.world.item.Item> ALLOWED = Set.of(
        Items.WHEAT_SEEDS, Items.BEETROOT_SEEDS, Items.MELON_SEEDS, Items.PUMPKIN_SEEDS, Items.BREAD, Items.APPLE, Items.CARROT,
        Items.BAKED_POTATO, Items.COOKED_CHICKEN, Items.DRIED_KELP,
        Items.GLASS_BOTTLE, Items.REDSTONE, Items.GLOWSTONE_DUST, Items.GUNPOWDER, Items.SUGAR, Items.SPIDER_EYE, Items.NETHER_WART,
        Items.SLIME_BALL, Items.FERMENTED_SPIDER_EYE, Items.BLAZE_POWDER, Items.POTION,
        Items.PAPER, Items.BOOK, Items.INK_SAC, Items.FEATHER, Items.WRITABLE_BOOK, Items.COMPASS, Items.CLOCK,
        Items.TORCH, Items.IRON_NUGGET, Items.COAL, Items.BONE_MEAL, Items.STRING, Items.ARROW, Items.LEATHER, Items.SHEARS,
        Items.FLINT_AND_STEEL, Items.BUCKET,
        Items.COPPER_INGOT, Items.IRON_INGOT, Items.GOLD_NUGGET, Items.LAPIS_LAZULI, Items.GOLD_INGOT, Items.EMERALD,
        Items.GOLDEN_CARROT, Items.GOLDEN_APPLE, Items.NAME_TAG, Items.EXPERIENCE_BOTTLE, Items.ENCHANTED_GOLDEN_APPLE);
    private static final Set<String> POTIONS = Set.of("minecraft:regeneration", "minecraft:healing", "minecraft:night_vision",
        "minecraft:water_breathing", "minecraft:swiftness");

    private LabChestGameTests() {}

    private static void check(GameTestHelper helper, boolean condition, String message) {
        if (!condition) {
            helper.fail(message);
        }
    }

    private static StructureTemplate lab(GameTestHelper helper) {
        return helper.getLevel().getStructureManager().get(LAB).orElseThrow(() -> new AssertionError("lab template missing"));
    }

    private static LootTable table(GameTestHelper helper, ResourceLocation id) {
        return helper.getLevel().getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, id));
    }

    private static LootParams chestParams(GameTestHelper helper) {
        return new LootParams.Builder(helper.getLevel()).withParameter(LootContextParams.ORIGIN, Vec3.ZERO).create(LootContextParamSets.CHEST);
    }

    /**
     * A chest without a Heart: 2 to 4 stacks (plus the enchanted golden apple, a separate 0.5% roll per chest), only items of the
     * approved list, and every item (and every potion) does come up.
     */
    @GameTest(template = TEMPLATE)
    public static void labLootHasNoHeartAndOnlyApprovedItems(GameTestHelper helper) {
        LootTable table = table(helper, LAB_LOOT);
        LootParams params = chestParams(helper);
        Set<net.minecraft.world.item.Item> seen = new java.util.HashSet<>();
        Set<String> potions = new java.util.HashSet<>();
        int apples = 0;
        for (int i = 0; i < 6000; i++) {
            List<ItemStack> stacks = table.getRandomItems(params);
            long apple = stacks.stream().filter(s -> s.is(Items.ENCHANTED_GOLDEN_APPLE)).count();
            apples += (int) apple;
            check(helper, apple <= 1, "roll " + i + " gave " + apple + " enchanted golden apples");
            check(helper, stacks.size() - apple >= 2 && stacks.size() - apple <= 4, "roll " + i + " gave " + stacks.size() + " stacks");
            for (ItemStack stack : stacks) {
                check(helper, !stack.is(ModItems.BEATING_HEART.get()), "a Heart came out of the plain lab loot");
                check(helper, ALLOWED.contains(stack.getItem()), "unexpected item in lab loot: " + stack);
                seen.add(stack.getItem());
                if (stack.is(Items.POTION)) {
                    var contents = stack.get(DataComponents.POTION_CONTENTS);
                    check(helper, contents != null && contents.potion().isPresent(), "a potion without a type: " + stack);
                    contents.potion().ifPresent(h -> potions.add(h.unwrapKey().orElseThrow().location().toString()));
                }
            }
        }
        Set<net.minecraft.world.item.Item> never = new java.util.HashSet<>(ALLOWED);
        never.removeAll(seen);
        check(helper, never.isEmpty(), "items that never came up in 6000 rolls: " + never);
        check(helper, potions.equals(POTIONS), "potions seen: " + potions);
        // 0.5% of 6000 chests = 30 expected (standard deviation 5.5): the rarest item, rarer than any weighted one
        check(helper, apples >= 10 && apples <= 60, "enchanted golden apples in 6000 chests: " + apples + " (expected about 30)");
        LOG.info("[LABLOOT] enchanted golden apples in 6000 plain chests: {}", apples);
        helper.succeed();
    }

    /** A Heart chest: exactly 1 Heart plus the same 2 to 4 stacks of the plain table. */
    @GameTest(template = TEMPLATE)
    public static void labHeartLootHasExactlyOneHeartPlusTheWideLoot(GameTestHelper helper) {
        LootTable table = table(helper, LAB_HEART_LOOT);
        LootParams params = chestParams(helper);
        for (int i = 0; i < 1000; i++) {
            int hearts = 0;
            int others = 0;
            int apples = 0;
            for (ItemStack stack : table.getRandomItems(params)) {
                if (stack.is(ModItems.BEATING_HEART.get())) {
                    hearts += stack.getCount();
                } else if (stack.is(Items.ENCHANTED_GOLDEN_APPLE)) {
                    apples++; // the rare roll of the plain table also applies to a Heart chest
                } else {
                    others++;
                    check(helper, ALLOWED.contains(stack.getItem()), "unexpected item in lab loot: " + stack);
                }
            }
            check(helper, hearts == 1, "roll " + i + " gave " + hearts + " hearts");
            check(helper, apples <= 1, "roll " + i + " gave " + apples + " enchanted golden apples");
            check(helper, others >= 2 && others <= 4, "roll " + i + " had " + others + " other stacks");
        }
        helper.succeed();
    }

    private static LabSpotsProcessor spots(GameTestHelper helper) {
        StructureProcessorList list = helper.getLevel().registryAccess().registryOrThrow(Registries.PROCESSOR_LIST)
            .getOrThrow(ResourceKey.create(Registries.PROCESSOR_LIST, LAB_PROCESSORS));
        return list.list().stream().filter(LabSpotsProcessor.class::isInstance).map(LabSpotsProcessor.class::cast).findFirst()
            .orElseThrow(() -> new AssertionError("the lab processor list has no lab_spots processor"));
    }

    /** The data (spots and ore markers) must fit the template: every spot is on a free cell and nothing is listed twice. */
    @GameTest(template = TEMPLATE)
    public static void labSpotDataMatchesTheTemplate(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        StructureTemplate lab = lab(helper);
        LabSpotsProcessor proc = spots(helper);
        BlockPos origin = new BlockPos(30000, 0, 30000);
        lab.placeInWorld(level, origin, origin, new StructurePlaceSettings(), RandomSource.create(1), 2);
        Set<BlockPos> seen = new HashSet<>();
        List<String> blockedAbove = new ArrayList<>();
        List<String> blockedFront = new ArrayList<>();
        for (LabSpotsProcessor.Spot s : proc.spots()) {
            BlockPos p = s.pos();
            check(helper, p.getX() >= 0 && p.getY() >= 0 && p.getZ() >= 0 && p.getX() < 42 && p.getY() < 23 && p.getZ() < 36,
                "chest spot " + p + " is outside the template");
            check(helper, seen.add(p), "chest spot " + p + " is listed twice");
            BlockState cell = level.getBlockState(origin.offset(p));
            check(helper, !cell.isCollisionShapeFullBlock(level, origin.offset(p)), "chest spot " + p + " is inside a solid block: " + cell);
            if (level.getBlockState(origin.offset(p).above()).isRedstoneConductor(level, origin.offset(p).above())) {
                blockedAbove.add(p.toShortString());
            }
            if (!level.getBlockState(origin.offset(p).relative(s.facing())).getCollisionShape(level, origin.offset(p).relative(s.facing())).isEmpty()) {
                blockedFront.add(p.toShortString() + " " + s.facing());
            }
        }
        for (BlockPos m : proc.oreMarkers()) {
            check(helper, seen.add(m), "ore marker " + m + " is also a chest spot or is listed twice");
            BlockState cell = level.getBlockState(origin.offset(m));
            check(helper, !cell.isCollisionShapeFullBlock(level, origin.offset(m)), "ore marker " + m + " is inside a solid block: " + cell);
        }
        check(helper, proc.spots().size() == 61 && proc.oreMarkers().size() == 8,
            "expected 61 chest spots and 8 ore markers, found " + proc.spots().size() + " and " + proc.oreMarkers().size());
        LOG.info("[LABSPOTS] chest spots with a solid block above (the chest cannot be opened): {} {}", blockedAbove.size(), blockedAbove);
        LOG.info("[LABSPOTS] chest spots with a solid block in front: {} {}", blockedFront.size(), blockedFront);
        check(helper, blockedAbove.isEmpty(), "chests that cannot be opened (solid block above): " + blockedAbove);
        helper.succeed();
    }

    /**
     * Places the laboratory with the JSON's processors, chunk by chunk like world generation, in the 4 rotations and at several
     * positions, and compares the world with the processor's own plan: the chests (position, rotated facing, loot table), the Heart
     * chests, the ores and nothing else.
     */
    @GameTest(template = TEMPLATE, timeoutTicks = 3000)
    public static void labPlacementFollowsThePlanInEveryRotation(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        StructureTemplate lab = lab(helper);
        LabSpotsProcessor proc = spots(helper);
        StructureProcessorList list = level.registryAccess().registryOrThrow(Registries.PROCESSOR_LIST)
            .getOrThrow(ResourceKey.create(Registries.PROCESSOR_LIST, LAB_PROCESSORS));
        int run = 0;
        int totalChests = 0;
        int totalHearts = 0;
        for (Rotation rotation : Rotation.values()) {
            for (int k = 0; k < 6; k++) {
                BlockPos origin = new BlockPos(40000 + 120 * run, 0, 40000 + 120 * k);
                run++;
                StructurePlaceSettings probe = new StructurePlaceSettings().setRotation(rotation);
                BoundingBox box = lab.getBoundingBox(probe, origin);
                // the test world may have vanilla dungeons (with chests) in this spot: start from empty space
                for (BlockPos cell : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
                    level.setBlock(cell, Blocks.AIR.defaultBlockState(), 2);
                }
                for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++) { // chunk by chunk, like world generation
                    for (int cz = box.minZ() >> 4; cz <= box.maxZ() >> 4; cz++) {
                        ChunkPos chunk = new ChunkPos(cx, cz);
                        BoundingBox part = new BoundingBox(chunk.getMinBlockX(), box.minY(), chunk.getMinBlockZ(),
                            chunk.getMaxBlockX(), box.maxY(), chunk.getMaxBlockZ());
                        StructurePlaceSettings settings = new StructurePlaceSettings().setRotation(rotation).setBoundingBox(part);
                        for (StructureProcessor p : list.list()) {
                            settings.addProcessor(p);
                        }
                        lab.placeInWorld(level, origin, origin, settings, RandomSource.create(cx * 31L + cz), 2);
                    }
                }
                String where = rotation + " at " + origin;
                LabSpotsProcessor.Plan plan = proc.plan(origin);
                StructurePlaceSettings rot = new StructurePlaceSettings().setRotation(rotation);
                Map<BlockPos, String> expected = new HashMap<>();   // world position -> facing + loot table
                int hearts = 0;
                for (LabSpotPicker.Chest c : plan.chests()) {
                    LabSpotsProcessor.Spot s = proc.spots().get(c.spot());
                    BlockPos world = origin.offset(StructureTemplate.calculateRelativePosition(rot, s.pos()));
                    expected.put(world, rotation.rotate(s.facing()) + " " + (c.heart() ? proc.heartLootTable() : proc.lootTable()));
                    hearts += c.heart() ? 1 : 0;
                }
                check(helper, plan.chests().size() >= 7 && plan.chests().size() <= 25, where + ": planned " + plan.chests().size() + " chests");
                check(helper, hearts == 1 || hearts == 2, where + ": planned " + hearts + " Heart chests");
                Map<BlockPos, String> found = new HashMap<>();
                int ores = 0;
                for (BlockPos p : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
                    BlockState st = level.getBlockState(p);
                    if (st.is(Blocks.CHEST)) {
                        BlockEntity be = level.getBlockEntity(p);
                        check(helper, be instanceof ChestBlockEntity, where + ": no chest block entity at " + p);
                        found.put(p.immutable(), st.getValue(ChestBlock.FACING) + " " + ((ChestBlockEntity) be).getLootTable().location());
                    }
                    if (st.is(Blocks.IRON_BLOCK) || st.is(Blocks.GOLD_BLOCK) || st.is(Blocks.DIAMOND_BLOCK)) {
                        ores++;
                    }
                }
                check(helper, found.equals(expected), where + ": chests in the world differ from the plan: expected " + expected.size()
                    + " found " + found.size() + (found.size() < 40 ? " " + found + " vs " + expected : ""));
                int plannedOres = 0;
                for (int m = 0; m < proc.oreMarkers().size(); m++) {
                    BlockPos world = origin.offset(StructureTemplate.calculateRelativePosition(rot, proc.oreMarkers().get(m)));
                    java.util.Optional<net.minecraft.world.level.block.Block> planned = plan.ores().get(m);
                    if (planned.isPresent()) {
                        check(helper, level.getBlockState(world).is(planned.get()), where + ": ore marker " + m + " at " + world + " is "
                            + level.getBlockState(world) + ", planned " + planned.get());
                        plannedOres++;
                    } else {
                        check(helper, level.getBlockState(world).isAir(), where + ": ore marker " + m + " at " + world + " was not drawn but holds "
                            + level.getBlockState(world));
                    }
                }
                check(helper, plannedOres >= 4 && plannedOres <= 8, where + ": planned " + plannedOres + " ore blocks, wanted 4 to 8");
                check(helper, ores == plannedOres, where + ": " + ores + " ore blocks in the world, planned " + plannedOres);
                totalChests += found.size();
                totalHearts += hearts;
            }
        }
        LOG.info("[LABSPOTS] {} placements (4 rotations, chunk by chunk): {} chests, {} Heart chests", run, totalChests, totalHearts);
        helper.succeed();
    }

    /** The plan over thousands of positions: every count from 7 to 25, every spot used, the Heart split and the ore shares. */
    @GameTest(template = TEMPLATE)
    public static void labPlansHaveTheWantedDistribution(GameTestHelper helper) {
        LabSpotsProcessor proc = spots(helper);
        int labs = 4000;
        Map<Integer, Integer> counts = new TreeMap<>();
        Set<Integer> used = new HashSet<>();
        int oneHeart = 0;
        Map<net.minecraft.world.level.block.Block, Integer> ores = new HashMap<>();
        Map<Integer, Integer> oreCounts = new TreeMap<>();
        for (int i = 0; i < labs; i++) {
            LabSpotsProcessor.Plan plan = proc.plan(new BlockPos(i * 977, 64, i * 1531 - 5000));
            counts.merge(plan.chests().size(), 1, Integer::sum);
            plan.chests().forEach(c -> used.add(c.spot()));
            oneHeart += plan.chests().stream().filter(LabSpotPicker.Chest::heart).count() == 1 ? 1 : 0;
            int drawn = 0;
            for (int m = 0; m < plan.ores().size(); m++) {
                if (plan.ores().get(m).isPresent()) {
                    ores.merge(plan.ores().get(m).get(), 1, Integer::sum);
                    drawn++;
                    // a block needs a drawn block right under it (when the marker below exists)
                    BlockPos at = proc.oreMarkers().get(m);
                    int below = proc.oreMarkers().indexOf(at.below());
                    check(helper, below < 0 || plan.ores().get(below).isPresent(), "an ore block floats at " + at);
                } else if (proc.oreMarkers().get(m).getY() == 2) {
                    check(helper, false, "a bottom-row marker " + proc.oreMarkers().get(m) + " was not drawn");
                }
            }
            oreCounts.merge(drawn, 1, Integer::sum);
        }
        check(helper, counts.keySet().equals(Set.copyOf(java.util.stream.IntStream.rangeClosed(7, 25).boxed().toList())),
            "chest counts seen: " + counts.keySet());
        check(helper, oreCounts.keySet().equals(Set.of(4, 5, 6, 7, 8)), "ore block counts seen: " + oreCounts);
        check(helper, used.size() == proc.spots().size(), "only " + used.size() + " of " + proc.spots().size() + " chest spots were ever used");
        check(helper, Math.abs(oneHeart / (double) labs - 0.5) < 0.05, "labs with 1 Heart chest: " + oneHeart + " of " + labs);
        double total = ores.values().stream().mapToInt(Integer::intValue).sum();
        double iron = ores.getOrDefault(Blocks.IRON_BLOCK, 0) / total;
        double gold = ores.getOrDefault(Blocks.GOLD_BLOCK, 0) / total;
        double diamond = ores.getOrDefault(Blocks.DIAMOND_BLOCK, 0) / total;
        LOG.info("[LABSPOTS] {} labs: ore shares iron {} gold {} diamond {}; labs with 1 Heart chest {}; chest counts {}; ore block counts {}", labs, iron, gold, diamond, oneHeart, counts, oreCounts);
        check(helper, Math.abs(iron - 50 / 175.0) < 0.02 && Math.abs(gold - 100 / 175.0) < 0.02 && Math.abs(diamond - 25 / 175.0) < 0.02,
            "ore shares " + iron + " / " + gold + " / " + diamond + ", wanted 0.286 / 0.571 / 0.143 (iron 50, gold 100, diamond 25)");
        helper.succeed();
    }
}
