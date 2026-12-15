package com.donotwasteyourlives.gametest;

import com.donotwasteyourlives.DoNotWasteYourLives;
import com.donotwasteyourlives.ModItems;
import com.mojang.datafixers.util.Pair;
import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.slf4j.Logger;

/**
  * CLIENT script for the natural generation of the laboratory (development only; -Ddnwyl.smoke.worldgen=true).
  * Creates a world with a fixed seed, looks for the laboratories the game generated on its own, checks chests and hearts,
  * compares the street height with the terrain, tests placement in ocean and mountain and takes screenshots.
  * Run: ./gradlew runSmokeWorldgenClient
 */
@EventBusSubscriber(modid = DoNotWasteYourLives.MOD_ID, value = Dist.CLIENT)
public final class ClientWorldgenSmokeTest {
    private static final Logger LOG = LogUtils.getLogger();
    private static final boolean ENABLED = Boolean.getBoolean("dnwyl.smoke.worldgen");
    private static final String TAG = "[SMOKE-WORLDGEN] ";
    private static final long SEED = 20261203L;
    private static final ResourceLocation STRUCTURE_ID = ResourceLocation.fromNamespaceAndPath(DoNotWasteYourLives.MOD_ID, "abandoned_lab");

    /** name, camera (eye) and target, in the world's coordinates. */
    private record Shot(String name, double cx, double cy, double cz, double tx, double ty, double tz) {}

    private enum State { CREATE_WORLD, IN_WORLD, PREPARE, WAIT_PREPARE, SHOTS, DONE }

    private static State state = State.CREATE_WORLD;
    private static int wait;
    private static int shotIdx;
    private static volatile boolean prepared;
    private static final List<Shot> SHOTS = new ArrayList<>();

    private ClientWorldgenSmokeTest() {}

    private static void go(State next) {
        state = next;
        wait = 0;
    }

    private static void onServer(Minecraft mc, java.util.function.Consumer<ServerPlayer> action) {
        MinecraftServer server = mc.getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayers().get(0)));
    }

    private static void cmd(ServerPlayer p, String command) {
        p.server.getCommands().performPrefixedCommand(p.createCommandSourceStack(), command);
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        if (!ENABLED) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        boolean playing = mc.player != null && mc.level != null;
        switch (state) {
            case CREATE_WORLD -> {
                if (!playing && mc.screen instanceof TitleScreen && ++wait > 40) {
                    LevelSettings settings = new LevelSettings("worldgen" + System.currentTimeMillis(), GameType.CREATIVE,
                        false, Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT);
                    mc.createWorldOpenFlows().createFreshLevel(settings.levelName(), settings,
                        new WorldOptions(SEED, true, false), WorldPresets::createNormalWorldDimensions, mc.screen);
                    go(State.IN_WORLD);
                }
            }
            case IN_WORLD -> {
                if (playing && mc.screen == null && ++wait > 100) {
                    go(State.PREPARE);
                }
            }
            case PREPARE -> {
                onServer(mc, ClientWorldgenSmokeTest::prepare);
                go(State.WAIT_PREPARE);
            }
            case WAIT_PREPARE -> {
                if (prepared) {
                    mc.options.hideGui = true;
                    go(State.SHOTS);
                }
            }
            case SHOTS -> shots(mc);
            case DONE -> {
                if (++wait == 20) {
                    LOG.info(TAG + "DONE");
                    mc.stop();
                }
            }
        }
    }

    private static void shots(Minecraft mc) {
        if (shotIdx >= SHOTS.size()) {
            go(State.DONE);
            return;
        }
        Shot s = SHOTS.get(shotIdx);
        if (wait == 0) {
            onServer(mc, p -> {
                if (shotIdx == 0) {
                    cmd(p, "gamemode spectator");
                    cmd(p, "effect give @s minecraft:night_vision infinite 0 true");
                    cmd(p, "time set noon");
                    cmd(p, "gamerule doDaylightCycle false");
                    cmd(p, "weather clear");
                }
                double dx = s.tx() - s.cx(), dy = s.ty() - s.cy(), dz = s.tz() - s.cz();
                double yaw = Math.toDegrees(Math.atan2(-dx, dz));
                double pitch = -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)));
                cmd(p, String.format(Locale.ROOT, "tp @s %.2f %.2f %.2f %.1f %.1f", s.cx(), s.cy() - 1.62, s.cz(), yaw, pitch));
            });
        }
        int shotAt = 260; // the client has to load and build the chunks of the new place
        if (wait == shotAt) {
            Screenshot.grab(mc.gameDirectory, "worldgen_" + s.name() + ".png", mc.getMainRenderTarget(), msg -> {});
            LOG.info(TAG + "screenshot {}", s.name());
        }
        if (++wait > shotAt + 10) {
            shotIdx++;
            wait = 0;
        }
    }

    // ---- server side ----

    private static void loadArea(ServerLevel level, BlockPos center, int radiusBlocks) {
        for (int cx = (center.getX() - radiusBlocks) >> 4; cx <= (center.getX() + radiusBlocks) >> 4; cx++) {
            for (int cz = (center.getZ() - radiusBlocks) >> 4; cz <= (center.getZ() + radiusBlocks) >> 4; cz++) {
                level.getChunk(cx, cz, ChunkStatus.FULL, true);
            }
        }
    }

    /** Chests inside the box (by block entities of the chunks): position, front, hearts and other items. */
    private static List<BlockPos> scanChests(ServerLevel level, BoundingBox box, String label) {
        List<BlockPos> found = new ArrayList<>();
        for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++) {
            for (int cz = box.minZ() >> 4; cz <= box.maxZ() >> 4; cz++) {
                LevelChunk chunk = level.getChunk(cx, cz);
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    if (be instanceof ChestBlockEntity chest && box.isInside(be.getBlockPos())) {
                        chest.unpackLootTable(null);
                        int hearts = 0;
                        int others = 0;
                        for (int i = 0; i < chest.getContainerSize(); i++) {
                            if (chest.getItem(i).is(ModItems.BEATING_HEART.get())) {
                                hearts += chest.getItem(i).getCount();
                            } else {
                                others += chest.getItem(i).getCount();
                            }
                        }
                        Direction f = chest.getBlockState().getValue(ChestBlock.FACING);
                        boolean waterlogged = chest.getBlockState().getValue(ChestBlock.WATERLOGGED);
                        BlockPos c = be.getBlockPos();
                        // Water connected to the chest's room: search over air/water cells (without crossing walls), up to 3 blocks above the chest.
                        int water = 0;
                        int roomCells = 0;
                        java.util.ArrayDeque<BlockPos> queue = new java.util.ArrayDeque<>();
                        java.util.HashSet<BlockPos> seen = new java.util.HashSet<>();
                        queue.add(c);
                        seen.add(c);
                        while (!queue.isEmpty() && roomCells < 6000) {
                            BlockPos cur = queue.poll();
                            roomCells++;
                            if (level.getFluidState(cur).is(FluidTags.WATER)) {
                                water++;
                            }
                            for (Direction d : Direction.values()) {
                                BlockPos n = cur.relative(d);
                                if (n.getY() > c.getY() + 3 || !box.isInside(n) || !seen.add(n)) {
                                    continue;
                                }
                                BlockState st = level.getBlockState(n);
                                if (st.isAir() || st.getFluidState().is(FluidTags.WATER) || !st.blocksMotion()) {
                                    queue.add(n);
                                }
                            }
                        }
                        LOG.info(TAG + "{}: chest at {} facing {} -> hearts={} other items={} waterlogged={} room cells={} water in the room={}",
                            label, c, f, hearts, others, waterlogged, roomCells, water);
                        found.add(be.getBlockPos().immutable());
                    }
                }
            }
        }
        LOG.info(TAG + "{}: {} chests in the box", label, found.size());
        int heartChests = 0;
        for (BlockPos c : found) {
            if (level.getBlockEntity(c) instanceof ChestBlockEntity chest) {
                for (int i = 0; i < chest.getContainerSize(); i++) {
                    if (chest.getItem(i).is(ModItems.BEATING_HEART.get())) {
                        heartChests++;
                        break;
                    }
                }
            }
        }
        // the ore blocks of the markers are checked exactly by the GameTests; here only a count, as a sign that the processor ran
        int oreBlocks = 0;
        for (BlockPos p : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            net.minecraft.world.level.block.state.BlockState st = level.getBlockState(p);
            oreBlocks += st.is(net.minecraft.world.level.block.Blocks.IRON_BLOCK) || st.is(net.minecraft.world.level.block.Blocks.GOLD_BLOCK)
                || st.is(net.minecraft.world.level.block.Blocks.DIAMOND_BLOCK) ? 1 : 0;
        }
        LOG.info(TAG + "{}: SUMMARY chests={} heartChests={} oreBlocks={}", label, found.size(), heartChests, oreBlocks);
        return found;
    }

    private static void addShots(String name, BoundingBox box, List<BlockPos> chests, ServerLevel level) {
        double cx = (box.minX() + box.maxX()) / 2.0, cz = (box.minZ() + box.maxZ()) / 2.0;
        double cy = box.minY() + 8;
        SHOTS.add(new Shot(name + "_exterior", cx + 48, box.maxY() + 34, cz + 48, cx, cy, cz));
        if (!chests.isEmpty()) {
            BlockPos c = chests.get(0);
            Direction f = level.getBlockState(c).getValue(ChestBlock.FACING);
            BlockPos eye = c.relative(f, 3);
            SHOTS.add(new Shot(name + "_chest", eye.getX() + 0.5, c.getY() + 1.7, eye.getZ() + 0.5, c.getX() + 0.5, c.getY() + 0.4, c.getZ() + 0.5));
        }
    }

    private static void prepare(ServerPlayer p) {
        try {
            ServerLevel level = p.serverLevel();
            var generator = level.getChunkSource().getGenerator();
            var randomState = level.getChunkSource().randomState();
            ResourceKey<Structure> key = ResourceKey.create(Registries.STRUCTURE, STRUCTURE_ID);
            Holder<Structure> holder = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getHolderOrThrow(key);
            HolderSet<Structure> set = HolderSet.direct(holder);

            // 1) naturally generated laboratories, from 5 points far apart
            BlockPos[] origins = {BlockPos.ZERO, new BlockPos(3000, 0, 0), new BlockPos(0, 0, 3000), new BlockPos(-3000, 0, 0), new BlockPos(0, 0, -3000)};
            List<BlockPos> labs = new ArrayList<>();
            for (BlockPos origin : origins) {
                Pair<BlockPos, Holder<Structure>> hit = generator.findNearestMapStructure(level, set, origin, 100, false);
                if (hit == null) {
                    LOG.info(TAG + "from {}: no lab within 100 chunks", origin);
                    continue;
                }
                BlockPos pos = hit.getFirst();
                String biome = level.getBiome(new BlockPos(pos.getX(), 64, pos.getZ())).unwrapKey().map(k -> k.location().toString()).orElse("?");
                LOG.info(TAG + "from {}: nearest lab at {} (distance {} blocks), biome {}", origin, pos,
                    (int) Math.sqrt(origin.distSqr(new BlockPos(pos.getX(), 0, pos.getZ()))), biome);
                if (labs.stream().noneMatch(l -> l.distSqr(pos) < 100)) {
                    labs.add(pos);
                }
            }
            LOG.info(TAG + "{} distinct natural labs found", labs.size());
            int index = 0;
            for (BlockPos pos : labs) {
                index++;
                loadArea(level, pos, 64);
                StructureStart start = level.structureManager().getStructureAt(new BlockPos(pos.getX(), 64, pos.getZ()), holder.value());
                if (!start.isValid()) {
                    // the returned point is only a reference; searches for the structure around it
                    for (int dx = -48; dx <= 48 && !start.isValid(); dx += 16) {
                        for (int dz = -48; dz <= 48 && !start.isValid(); dz += 16) {
                            start = level.structureManager().getStructureAt(new BlockPos(pos.getX() + dx, 64, pos.getZ() + dz), holder.value());
                        }
                    }
                }
                if (!start.isValid()) {
                    LOG.info(TAG + "natural lab {} at {}: structure start not found", index, pos);
                    continue;
                }
                BoundingBox box = start.getBoundingBox();
                int cx = (box.minX() + box.maxX()) / 2, cz = (box.minZ() + box.maxZ()) / 2;
                int ground = generator.getBaseHeight(cx, cz, Heightmap.Types.WORLD_SURFACE_WG, level, randomState) - 1;
                int street = box.minY() + 7;
                String biome = level.getBiome(new BlockPos(cx, ground, cz)).unwrapKey().map(k -> k.location().toString()).orElse("?");
                LOG.info(TAG + "natural lab {}: box {} size {}x{}x{}, street y={}, terrain y at centre={} (street minus terrain = {}), biome {}",
                    index, box, box.getXSpan(), box.getYSpan(), box.getZSpan(), street, ground, street - ground, biome);
                List<BlockPos> chests = scanChests(level, box, "natural lab " + index);
                if (index <= 2) {
                    addShots("natural" + index, box, chests, level);
                }
            }

            // 2) placement by hand in ocean and in mountain (same generation code: /place structure)
            var biomeSource = generator.getBiomeSource();
            var sampler = randomState.sampler();
            record Probe(String name, java.util.function.Predicate<Holder<Biome>> test) {}
            for (Probe probe : new Probe[] {new Probe("ocean", b -> b.is(BiomeTags.IS_OCEAN)), new Probe("mountain", b -> b.is(BiomeTags.IS_MOUNTAIN))}) {
                Pair<BlockPos, Holder<Biome>> found = biomeSource.findClosestBiome3d(new BlockPos(0, 64, 0), 6000, 32, 64, probe.test(), sampler, level);
                if (found == null) {
                    LOG.info(TAG + "{}: no matching biome within 6000 blocks", probe.name());
                    continue;
                }
                BlockPos at = new BlockPos(found.getFirst().getX() >> 4 << 4, 64, found.getFirst().getZ() >> 4 << 4);
                loadArea(level, at, 80);
                cmd(p, String.format(Locale.ROOT, "place structure %s %d %d %d", STRUCTURE_ID, at.getX(), at.getY(), at.getZ()));
                BoundingBox area = new BoundingBox(at.getX() - 60, level.getMinBuildHeight(), at.getZ() - 60, at.getX() + 60, level.getMaxBuildHeight() - 1, at.getZ() + 60);
                String biome = found.getSecond().unwrapKey().map(k -> k.location().toString()).orElse("?");
                LOG.info(TAG + "{}: placed with /place structure near {} (biome {})", probe.name(), at, biome);
                List<BlockPos> chests = scanChests(level, area, probe.name());
                if (!chests.isEmpty()) {
                    BlockPos first = chests.get(0);
                    BoundingBox around = new BoundingBox(first.getX() - 30, first.getY() - 12, first.getZ() - 30, first.getX() + 30, first.getY() + 18, first.getZ() + 30);
                    addShots(probe.name(), around, chests, level);
                }
            }
        } catch (Throwable t) {
            LOG.error(TAG + "prepare failed", t);
        } finally {
            prepared = true;
        }
    }
}
