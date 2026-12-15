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
import java.util.TreeMap;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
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

    /** Places the pure template (no processor) far away, to read the real laboratory from the world. */
    private static Map<BlockPos, BlockState> plainLabCells(GameTestHelper helper, StructureTemplate lab, BlockPos origin) {
        ServerLevel level = helper.getLevel();
        lab.placeInWorld(level, origin, origin, new StructurePlaceSettings(), RandomSource.create(1), 2);
        Map<BlockPos, BlockState> cells = new HashMap<>();
        for (int x = 0; x < lab.getSize().getX(); x++) {
            for (int y = 0; y < lab.getSize().getY(); y++) {
                for (int z = 0; z < lab.getSize().getZ(); z++) {
                    cells.put(new BlockPos(x, y, z), level.getBlockState(origin.offset(x, y, z)));
                }
            }
        }
        return cells;
    }

    @GameTest(template = TEMPLATE)
    public static void labChestSpotsAreSensibleAndRandom(GameTestHelper helper) {
        Map<BlockPos, BlockState> cells = plainLabCells(helper, lab(helper), new BlockPos(30000, 0, 30000));
        Map<BlockPos, List<Direction>> candidates = LabChestPicker.candidates(cells, FOOTPRINT, LEVELS);

        Map<Integer, Integer> perFloor = new TreeMap<>();
        candidates.keySet().forEach(p -> perFloor.merge(p.getY(), 1, Integer::sum));
        LOG.info("[LABCHEST] candidates: {} in total, per file y: {}", candidates.size(), perFloor);
        for (int y : perFloor.keySet()) {
            StringBuilder map = new StringBuilder("[LABCHEST] map of file y=" + y + " (C = candidate, # = solid, . = air, o = other; x across, z down)\n");
            for (int z = 8; z <= 33; z++) {
                map.append(String.format("z=%2d ", z));
                for (int x = 4; x <= 37; x++) {
                    BlockPos p = new BlockPos(x, y, z);
                    BlockState st = cells.get(p);
                    map.append(candidates.containsKey(p) ? 'C' : st.isAir() ? '.'
                        : st.isSolidRender(EmptyBlockGetter.INSTANCE, BlockPos.ZERO) ? '#' : 'o');
                }
                map.append('\n');
            }
            LOG.info(map.toString());
        }
        check(helper, candidates.size() >= 20, "only " + candidates.size() + " candidate spots");

        int ones = 0;
        int twos = 0;
        Map<BlockPos, Integer> usage = new HashMap<>();
        for (int seed = 0; seed < 2000; seed++) {
            List<LabChestPicker.Spot> spots = LabChestPicker.pick(cells, FOOTPRINT, LEVELS, 1, 2, new XoroshiroRandomSource(seed));
            check(helper, spots.size() == 1 || spots.size() == 2, "seed " + seed + " gave " + spots.size() + " chests");
            if (spots.size() == 1) {
                ones++;
            } else {
                twos++;
                BlockPos a = spots.get(0).pos();
                BlockPos b = spots.get(1).pos();
                check(helper, Math.max(Math.abs(a.getX() - b.getX()), Math.abs(a.getZ() - b.getZ())) >= LabChestPicker.MIN_DISTANCE
                    || Math.abs(a.getY() - b.getY()) >= 4, "chests too close: " + a + " " + b);
            }
            for (LabChestPicker.Spot s : spots) {
                check(helper, candidates.containsKey(s.pos()) && candidates.get(s.pos()).contains(s.facing()),
                    "spot outside the candidates: " + s);
                usage.merge(s.pos(), 1, Integer::sum);
            }
            // same seed, same choice (this is what keeps all the chunks in agreement)
            check(helper, spots.equals(LabChestPicker.pick(cells, FOOTPRINT, LEVELS, 1, 2, new XoroshiroRandomSource(seed))),
                "seed " + seed + " is not deterministic");
        }
        LOG.info("[LABCHEST] 2000 seeds: {} with 1 chest, {} with 2 chests, {} different spots used", ones, twos, usage.size());
        check(helper, ones > 600 && twos > 600, "1/2 chest split looks wrong: " + ones + "/" + twos);
        check(helper, usage.size() >= candidates.size() / 2, "only " + usage.size() + " of " + candidates.size() + " spots ever used");
        helper.succeed();
    }

    /** Places the laboratory with the JSON's processor, chunk by chunk, and checks each chest in the world. */
    @GameTest(template = TEMPLATE)
    public static void labPlacementGivesValidChestsInEveryRotation(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        StructureTemplate lab = lab(helper);
        StructureProcessorList list = level.registryAccess().registryOrThrow(Registries.PROCESSOR_LIST)
            .getOrThrow(ResourceKey.create(Registries.PROCESSOR_LIST, LAB_PROCESSORS));
        Rotation[] rotations = Rotation.values();
        int run = 0;
        int totalChests = 0;
        int twoChestRuns = 0;
        for (Rotation rotation : rotations) {
            for (int k = 0; k < 3; k++) {
                BlockPos origin = new BlockPos(40000 + 120 * run, 0, 40000 + 120 * k);
                run++;
                StructurePlaceSettings probe = new StructurePlaceSettings().setRotation(rotation);
                BoundingBox box = lab.getBoundingBox(probe, origin);
                // chunk by chunk, like world generation
                for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++) {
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
                List<BlockPos> chests = new ArrayList<>();
                BlockPos.betweenClosedStream(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())
                    .forEach(p -> {
                        if (level.getBlockState(p).is(Blocks.CHEST)) {
                            chests.add(p.immutable());
                        }
                    });
                String where = rotation + " at " + origin;
                check(helper, chests.size() == 1 || chests.size() == 2, where + ": " + chests.size() + " chests");
                totalChests += chests.size();
                if (chests.size() == 2) {
                    twoChestRuns++;
                }
                for (BlockPos p : chests) {
                    BlockState st = level.getBlockState(p);
                    Direction f = st.getValue(ChestBlock.FACING);
                    check(helper, st.getValue(ChestBlock.TYPE) == net.minecraft.world.level.block.state.properties.ChestType.SINGLE,
                        where + ": chest at " + p + " merged into a double chest");
                    check(helper, level.getBlockState(p.relative(f.getOpposite())).isSolidRender(EmptyBlockGetter.INSTANCE, BlockPos.ZERO),
                        where + ": no solid wall behind chest " + p + " facing " + f);
                    check(helper, level.getBlockState(p.relative(f)).isAir() && level.getBlockState(p.above()).isAir()
                        && level.getBlockState(p.relative(f).above()).isAir(), where + ": chest " + p + " is blocked in front/above");
                    BlockEntity be = level.getBlockEntity(p);
                    check(helper, be instanceof ChestBlockEntity, where + ": no chest block entity at " + p);
                    ChestBlockEntity chest = (ChestBlockEntity) be;
                    check(helper, chest.getLootTable() != null && chest.getLootTable().location().equals(LAB_HEART_LOOT),
                        where + ": chest " + p + " has loot table " + chest.getLootTable());
                    chest.unpackLootTable(null);
                    int hearts = 0;
                    for (int i = 0; i < chest.getContainerSize(); i++) {
                        if (chest.getItem(i).is(ModItems.BEATING_HEART.get())) {
                            hearts += chest.getItem(i).getCount();
                        }
                    }
                    check(helper, hearts == 1, where + ": chest " + p + " holds " + hearts + " hearts");
                }
            }
        }
        LOG.info("[LABCHEST] {} placements (4 rotations x 3, chunk by chunk): {} chests, {} placements with 2 chests", run, totalChests, twoChestRuns);
        helper.succeed();
    }
}
