package com.donotwasteyourlives.gametest;

import com.donotwasteyourlives.DoNotWasteYourLives;
import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.slf4j.Logger;

/**
 * CLIENT script (development only; -Ddnwyl.smoke.overlap=true): the WORST CASE of a laboratory next to a bunker, built with the game's own structure generation.
 * Bunker start chunk 5 chunks east of the lab start chunk (what an exclusion zone of 4 chunks allows), with the rotations that push the two buildings toward each other.
 * Two sites, one per placement order (lab first, then bunker; and the reverse), because the order decides which structure overwrites the other.
 * Measures what changed in the overlap area after the second structure was placed, and takes screenshots. Run: ./gradlew runSmokeOverlapClient
 */
@EventBusSubscriber(modid = DoNotWasteYourLives.MOD_ID, value = Dist.CLIENT)
public final class ClientOverlapSmokeTest {
    private static final Logger LOG = LogUtils.getLogger();
    private static final boolean ENABLED = Boolean.getBoolean("dnwyl.smoke.overlap");
    private static final String TAG = "[SMOKE-OVERLAP] ";
    private static final long SEED = 20261216L;
    private static final ResourceLocation LAB = ResourceLocation.fromNamespaceAndPath(DoNotWasteYourLives.MOD_ID, "abandoned_lab");
    private static final ResourceLocation BUNKER = ResourceLocation.fromNamespaceAndPath(DoNotWasteYourLives.MOD_ID, "underground_bunker");

    private record Shot(String name, double cx, double cy, double cz, double tx, double ty, double tz) {}

    private enum State { CREATE_WORLD, IN_WORLD, PREPARE, WAIT_PREPARE, SHOTS, DONE }

    private static State state = State.CREATE_WORLD;
    private static int wait;
    private static int shotIdx;
    private static volatile boolean prepared;
    private static final List<Shot> SHOTS = new ArrayList<>();

    private ClientOverlapSmokeTest() {}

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
                    LevelSettings settings = new LevelSettings("overlap" + System.currentTimeMillis(), GameType.CREATIVE,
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
                onServer(mc, ClientOverlapSmokeTest::prepare);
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
        if (wait == 260) {
            Screenshot.grab(mc.gameDirectory, "overlap_" + s.name() + ".png", mc.getMainRenderTarget(), msg -> {});
            LOG.info(TAG + "screenshot {}", s.name());
        }
        if (++wait > 270) {
            shotIdx++;
            wait = 0;
        }
    }

    private static void loadArea(ServerLevel level, BoundingBox box, int margin) {
        for (int cx = (box.minX() - margin) >> 4; cx <= (box.maxX() + margin) >> 4; cx++) {
            for (int cz = (box.minZ() - margin) >> 4; cz <= (box.maxZ() + margin) >> 4; cz++) {
                level.getChunk(cx, cz, ChunkStatus.FULL, true);
            }
        }
    }

    private static StructureStart generate(ServerLevel level, ChunkGenerator generator, RandomState randomState, Structure structure, ChunkPos chunk) {
        return structure.generate(level.registryAccess(), generator, generator.getBiomeSource(), randomState,
            level.getServer().getStructureManager(), level.getSeed(), chunk, 0, level, b -> true);
    }

    private static PoolElementStructurePiece mainPiece(StructureStart start) {
        for (StructurePiece piece : start.getPieces()) {
            if (piece instanceof PoolElementStructurePiece pool) {
                return pool;
            }
        }
        return null;
    }

    /** Places every chunk of the start the way the game does after generation (one chunk box at a time). */
    private static void place(ServerLevel level, ChunkGenerator generator, StructureStart start) {
        BoundingBox bb = start.getBoundingBox();
        for (int cx = bb.minX() >> 4; cx <= bb.maxX() >> 4; cx++) {
            for (int cz = bb.minZ() >> 4; cz <= bb.maxZ() >> 4; cz++) {
                ChunkPos cp = new ChunkPos(cx, cz);
                start.placeInChunk(level, level.structureManager(), generator, level.getRandom(),
                    new BoundingBox(cp.getMinBlockX(), level.getMinBuildHeight(), cp.getMinBlockZ(), cp.getMaxBlockX(), level.getMaxBuildHeight() - 1, cp.getMaxBlockZ()), cp);
            }
        }
    }

    /** The blocks of the box between minY and maxY, in the order x, y, z. */
    private static BlockState[] snapshot(ServerLevel level, BoundingBox box, int minY, int maxY) {
        int dy = maxY - minY + 1, dz = box.getZSpan();
        BlockState[] out = new BlockState[box.getXSpan() * dy * dz];
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = box.minX(); x <= box.maxX(); x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = box.minZ(); z <= box.maxZ(); z++) {
                    out[((x - box.minX()) * dy + (y - minY)) * dz + (z - box.minZ())] = level.getBlockState(p.set(x, y, z));
                }
            }
        }
        return out;
    }

    private static int overlapLength(int aMin, int aMax, int bMin, int bMax) {
        return Math.min(aMax, bMax) - Math.max(aMin, bMin) + 1;
    }

    private static void scenario(ServerLevel level, ChunkGenerator generator, RandomState randomState, Structure lab, Structure bunker,
                                 BlockPos from, boolean labFirst, String name) {
        var hit = generator.getBiomeSource().findClosestBiome3d(from, 6000, 32, 64, b -> b.is(Biomes.PLAINS), randomState.sampler(), level);
        if (hit == null) {
            LOG.info(TAG + "{}: no plains found", name);
            return;
        }
        int baseX = hit.getFirst().getX() >> 4, baseZ = hit.getFirst().getZ() >> 4;
        StructureStart labStart = null, bunkerStart = null;
        PoolElementStructurePiece labMain = null, bunkerMain = null;
        int tries = 0;
        search:
        for (int k = 0; k < 600; k++) {
            ChunkPos b = new ChunkPos(baseX + 7 * (k % 12), baseZ + 7 * (k / 12));
            ChunkPos l = new ChunkPos(b.x - 5, b.z); // the lab is 5 chunks WEST of the bunker: exactly what a 4-chunk zone allows
            tries++;
            StructureStart ls = generate(level, generator, randomState, lab, l);
            StructureStart bs = generate(level, generator, randomState, bunker, b);
            if (!ls.isValid() || !bs.isValid()) {
                continue;
            }
            PoolElementStructurePiece lm = mainPiece(ls), bm = mainPiece(bs);
            if (lm == null || bm == null) {
                continue;
            }
            BoundingBox lb = lm.getBoundingBox(), bb = bm.getBoundingBox();
            if (overlapLength(lb.minX(), lb.maxX(), bb.minX(), bb.maxX()) >= 3 && overlapLength(lb.minZ(), lb.maxZ(), bb.minZ(), bb.maxZ()) >= 10) {
                labStart = ls;
                bunkerStart = bs;
                labMain = lm;
                bunkerMain = bm;
                break search;
            }
        }
        if (labStart == null) {
            LOG.info(TAG + "{}: no worst-case pair found in {} tries", name, tries);
            return;
        }
        BoundingBox lb = labMain.getBoundingBox(), bb = bunkerMain.getBoundingBox();
        BoundingBox lr = labStart.getBoundingBox(), br = bunkerStart.getBoundingBox();
        LOG.info(TAG + "{}: found after {} tries. lab chunk {} rotation {} box {} | bunker chunk {} rotation {} box {} | start boxes (with the terrain pad): lab {} bunker {}",
            name, tries, new ChunkPos(labMain.getPosition()), labMain.getRotation(), lb, new ChunkPos(bunkerMain.getPosition()), bunkerMain.getRotation(), bb, lr, br);
        LOG.info(TAG + "{}: BUILDING boxes overlap by {} blocks in x and {} in z; the lab's box and the bunker's terrain region overlap by {} in x and {} in z",
            name, overlapLength(lb.minX(), lb.maxX(), bb.minX(), bb.maxX()), overlapLength(lb.minZ(), lb.maxZ(), bb.minZ(), bb.maxZ()),
            overlapLength(lb.minX(), lb.maxX(), br.minX(), br.maxX()), overlapLength(lb.minZ(), lb.maxZ(), br.minZ(), br.maxZ()));

        BoundingBox all = new BoundingBox(Math.min(lr.minX(), br.minX()), 0, Math.min(lr.minZ(), br.minZ()), Math.max(lr.maxX(), br.maxX()), 0, Math.max(lr.maxZ(), br.maxZ()));
        loadArea(level, all, 24);

        StructureStart first = labFirst ? labStart : bunkerStart, second = labFirst ? bunkerStart : labStart;
        PoolElementStructurePiece firstMain = labFirst ? labMain : bunkerMain;
        // three pictures of the world inside the FIRST structure's box: before anything, after the first, after the second.
        // "own blocks of the first" = what changed when it was placed; "destroyed" = of those, what the second one changed afterwards.
        BoundingBox fbox = first.getBoundingBox();
        int minY = Math.max(level.getMinBuildHeight(), fbox.minY()), maxY = Math.min(level.getMaxBuildHeight() - 1, fbox.maxY());
        int dx = fbox.getXSpan(), dy = maxY - minY + 1, dz = fbox.getZSpan();
        BlockState[] s0 = snapshot(level, fbox, minY, maxY);
        place(level, generator, first);
        BlockState[] s1 = snapshot(level, fbox, minY, maxY);
        place(level, generator, second);
        BlockState[] s2 = snapshot(level, fbox, minY, maxY);
        BoundingBox fb = firstMain.getBoundingBox();
        int ownTotal = 0, ownInBuilding = 0, destroyed = 0, destroyedInBuilding = 0, destroyedToAir = 0, secondChangedInFirstBox = 0;
        Map<String, Integer> kinds = new HashMap<>();
        for (int i = 0; i < s0.length; i++) {
            int x = fbox.minX() + i / (dy * dz), y = minY + (i / dz) % dy, z = fbox.minZ() + i % dz;
            boolean inBuilding = fb.isInside(x, y, z);
            boolean own = !s0[i].equals(s1[i]);
            boolean changedBySecond = !s1[i].equals(s2[i]);
            ownTotal += own ? 1 : 0;
            ownInBuilding += own && inBuilding ? 1 : 0;
            secondChangedInFirstBox += changedBySecond && inBuilding ? 1 : 0;
            if (own && changedBySecond) {
                destroyed++;
                destroyedInBuilding += inBuilding ? 1 : 0;
                destroyedToAir += s2[i].isAir() ? 1 : 0;
                kinds.merge(s1[i].getBlock().getDescriptionId().replace("block.minecraft.", "") + " -> " + s2[i].getBlock().getDescriptionId().replace("block.minecraft.", ""), 1, Integer::sum);
            }
        }
        List<Map.Entry<String, Integer>> top = new ArrayList<>(kinds.entrySet());
        top.sort((x, y) -> y.getValue() - x.getValue());
        LOG.info(TAG + "{}: placement order = {} first. The first structure placed {} blocks ({} inside its building box). The second one then changed {} of those ({} of them inside the building box, {} turned into air) "
                + "and {} cells of the building box in all. Top changes: {}",
            name, labFirst ? "lab" : "bunker", ownTotal, ownInBuilding, destroyed, destroyedInBuilding, destroyedToAir, secondChangedInFirstBox, top.subList(0, Math.min(8, top.size())));

        // red wool pillars at the corners of the area where the two BUILDING boxes overlap, so the pictures show it
        int ox0 = Math.max(lb.minX(), bb.minX()), ox1 = Math.min(lb.maxX(), bb.maxX()), oz0 = Math.max(lb.minZ(), bb.minZ()), oz1 = Math.min(lb.maxZ(), bb.maxZ());
        for (int[] corner : new int[][] {{ox0, oz0}, {ox0, oz1}, {ox1, oz0}, {ox1, oz1}}) {
            int top0 = level.getHeight(Heightmap.Types.WORLD_SURFACE, corner[0], corner[1]);
            for (int y = top0; y < top0 + 30; y++) {
                level.setBlock(new BlockPos(corner[0], y, corner[1]), net.minecraft.world.level.block.Blocks.RED_WOOL.defaultBlockState(), 2);
            }
        }
        LOG.info(TAG + "{}: building overlap area x {}..{} z {}..{} (red wool pillars at its corners)", name, ox0, ox1, oz0, oz1);

        double cx = (Math.max(lb.minX(), bb.minX()) + Math.min(lb.maxX(), bb.maxX())) / 2.0 + 0.5, cz = (Math.max(lb.minZ(), bb.minZ()) + Math.min(lb.maxZ(), bb.maxZ())) / 2.0 + 0.5;
        double gy = level.getHeight(Heightmap.Types.WORLD_SURFACE, (int) cx, (int) cz);
        SHOTS.add(new Shot(name + "_top", cx, gy + 60, cz, cx, gy, cz));
        SHOTS.add(new Shot(name + "_east", cx + 55, gy + 28, cz, cx, gy, cz));
        SHOTS.add(new Shot(name + "_north", cx, gy + 28, cz - 55, cx, gy, cz));
        SHOTS.add(new Shot(name + "_close", cx + 22, gy + 14, cz + 22, cx, gy - 2, cz));
    }

    private static void prepare(ServerPlayer p) {
        try {
            ServerLevel level = p.serverLevel();
            var generator = level.getChunkSource().getGenerator();
            var randomState = level.getChunkSource().randomState();
            Structure lab = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getHolderOrThrow(ResourceKey.create(Registries.STRUCTURE, LAB)).value();
            Structure bunker = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getHolderOrThrow(ResourceKey.create(Registries.STRUCTURE, BUNKER)).value();
            scenario(level, generator, randomState, lab, bunker, new BlockPos(0, 64, 0), true, "labfirst");
            scenario(level, generator, randomState, lab, bunker, new BlockPos(0, 64, 4000), false, "bunkerfirst");
        } catch (Throwable t) {
            LOG.error(TAG + "prepare failed", t);
        } finally {
            prepared = true;
        }
    }
}
