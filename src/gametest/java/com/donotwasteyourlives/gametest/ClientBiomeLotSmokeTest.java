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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.biome.Biomes;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.slf4j.Logger;


/**
  * CLIENT script for the terrain of the laboratory's lot per biome (development only; -Ddnwyl.smoke.biomelot=true):
  * finds the nearest biome of each kind, places the laboratory with /place structure (which ignores the biome, but the processor reads the real biome),
  * counts the lot's blocks and takes screenshots from above and diagonally. Run: ./gradlew runSmokeBiomeLotClient
 */
@EventBusSubscriber(modid = DoNotWasteYourLives.MOD_ID, value = Dist.CLIENT)
public final class ClientBiomeLotSmokeTest {
    private static final Logger LOG = LogUtils.getLogger();
    private static final boolean ENABLED = Boolean.getBoolean("dnwyl.smoke.biomelot");
    private static final String TAG = "[SMOKE-BIOMELOT] ";
    private static final long SEED = 20261203L;
    private static final ResourceLocation STRUCTURE_ID = ResourceLocation.fromNamespaceAndPath(DoNotWasteYourLives.MOD_ID, "abandoned_lab");

    private record Shot(String name, double cx, double cy, double cz, double tx, double ty, double tz) {}

    private enum State { CREATE_WORLD, IN_WORLD, PREPARE, WAIT_PREPARE, SHOTS, DONE }

    private static State state = State.CREATE_WORLD;
    private static int wait;
    private static int shotIdx;
    private static volatile boolean prepared;
    private static final List<Shot> SHOTS = new ArrayList<>();

    private ClientBiomeLotSmokeTest() {}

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
                    LevelSettings settings = new LevelSettings("biomelot" + System.currentTimeMillis(), GameType.CREATIVE,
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
                onServer(mc, ClientBiomeLotSmokeTest::prepare);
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
        int shotAt = 240;
        if (wait == shotAt) {
            Screenshot.grab(mc.gameDirectory, "biomelot_" + s.name() + ".png", mc.getMainRenderTarget(), msg -> {});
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

    private static void prepare(ServerPlayer p) {
        try {
            ServerLevel level = p.serverLevel();
            var generator = level.getChunkSource().getGenerator();
            var sampler = level.getChunkSource().randomState().sampler();
            var biomeSource = generator.getBiomeSource();
            record Probe(String name, ResourceKey<Biome> key) {}
            Probe[] probes = {new Probe("plains", Biomes.PLAINS), new Probe("desert", Biomes.DESERT), new Probe("badlands", Biomes.BADLANDS),
                new Probe("snowy_plains", Biomes.SNOWY_PLAINS), new Probe("jungle", Biomes.JUNGLE), new Probe("cherry_grove", Biomes.CHERRY_GROVE),
                new Probe("swamp", Biomes.SWAMP)};
            // Scans a grid (from the centre outwards) and stores, for each biome, the first point where it covers +-70 blocks AT GROUND HEIGHT
            // (the laboratory reads the biome at the centre of the lot; the "nearest" point of a biome is on its edge and is no use).
            var randomState = level.getChunkSource().randomState();
            java.util.function.BiFunction<Integer, Integer, ResourceKey<Biome>> biomeAt = (x, z) -> {
                int h = generator.getBaseHeight(x, z, net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG, level, randomState);
                return biomeSource.getNoiseBiome(x >> 2, (h - 2) >> 2, z >> 2, sampler).unwrapKey().orElse(null);
            };
            java.util.Map<ResourceKey<Biome>, BlockPos> spots = new java.util.HashMap<>();
            List<int[]> grid = new ArrayList<>();
            for (int gx = -4000; gx <= 4000; gx += 128) {
                for (int gz = -4000; gz <= 4000; gz += 128) {
                    grid.add(new int[] {gx, gz});
                }
            }
            grid.sort(java.util.Comparator.comparingLong(c -> (long) c[0] * c[0] + (long) c[1] * c[1]));
            for (int[] c : grid) {
                ResourceKey<Biome> centre = biomeAt.apply(c[0], c[1]);
                boolean wanted = false;
                for (Probe pr : probes) {
                    wanted |= pr.key().equals(centre) && !spots.containsKey(centre);
                }
                if (!wanted) {
                    continue;
                }
                boolean uniform = true;
                for (int dx = -70; dx <= 70 && uniform; dx += 35) {
                    for (int dz = -70; dz <= 70 && uniform; dz += 35) {
                        uniform = centre.equals(biomeAt.apply(c[0] + dx, c[1] + dz));
                    }
                }
                if (uniform) {
                    spots.put(centre, new BlockPos(c[0], 64, c[1]));
                }
                if (spots.size() == probes.length) {
                    break;
                }
            }
            for (Probe probe : probes) {
                BlockPos spot = spots.get(probe.key());
                if (spot == null) {
                    LOG.info(TAG + "{}: no spot found in a 8000x8000 grid where the biome covers +-70 blocks", probe.name());
                    continue;
                }
                Pair<BlockPos, Holder<Biome>> found = Pair.of(spot, null);
                BlockPos at = new BlockPos(found.getFirst().getX() >> 4 << 4, 64, found.getFirst().getZ() >> 4 << 4);
                loadArea(level, at, 110);
                cmd(p, String.format(Locale.ROOT, "place structure %s %d %d %d", STRUCTURE_ID, at.getX(), at.getY(), at.getZ()));
                // The real laboratory: box of the building's concrete blocks in the area.
                int minX = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, minZ = Integer.MAX_VALUE, maxZ = Integer.MIN_VALUE, groundY = level.getMinBuildHeight();
                BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
                for (int x = at.getX() - 60; x <= at.getX() + 60; x++) {
                    for (int z = at.getZ() - 60; z <= at.getZ() + 60; z++) {
                        for (int y = level.getMinBuildHeight(); y < level.getMaxBuildHeight(); y++) {
                            var st = level.getBlockState(m.set(x, y, z));
                            if (st.is(Blocks.LIGHT_GRAY_CONCRETE) || st.is(Blocks.WHITE_CONCRETE)) {
                                minX = Math.min(minX, x); maxX = Math.max(maxX, x); minZ = Math.min(minZ, z); maxZ = Math.max(maxZ, z);
                                groundY = Math.max(groundY, y);
                            }
                        }
                    }
                }
                if (minX == Integer.MAX_VALUE) {
                    LOG.info(TAG + "{}: lab not found after /place structure near {}", probe.name(), at);
                    continue;
                }
                int cx = (minX + maxX) / 2, cz = (minZ + maxZ) / 2;
                int surface = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG, minX - 4, minZ - 4);
                // Blocks of the lot (outside the building: 4 blocks beyond the concrete box), from the ground to the top of the lot.
                java.util.Map<String, Integer> counts = new java.util.TreeMap<>();
                for (int x = minX - 4; x <= maxX + 4; x++) {
                    for (int z = minZ - 4; z <= maxZ + 4; z++) {
                        if (x >= minX && x <= maxX && z >= minZ && z <= maxZ) {
                            continue;
                        }
                        for (int y = surface - 1; y <= surface + 4; y++) {
                            var st = level.getBlockState(m.set(x, y, z));
                            if (!st.isAir()) {
                                counts.merge(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(st.getBlock()).getPath(), 1, Integer::sum);
                            }
                        }
                    }
                }
                String top = counts.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(10)
                    .map(e -> e.getKey() + "=" + e.getValue()).collect(java.util.stream.Collectors.joining(" "));
                String biome = level.getBiome(new BlockPos(cx, surface, cz)).unwrapKey().map(k -> k.location().toString()).orElse("?");
                LOG.info(TAG + "{}: lab box x {}..{} z {}..{}, centre ({}, {}), surface y {}, biome at centre {}; most common blocks around the building: {}",
                    probe.name(), minX, maxX, minZ, maxZ, cx, cz, surface, biome, top);
                SHOTS.add(new Shot(probe.name() + "_top", cx, surface + 85, cz, cx, surface, cz));
                SHOTS.add(new Shot(probe.name() + "_oblique", minX - 34, surface + 30, minZ - 34, cx, surface + 4, cz));
            }
        } catch (Throwable t) {
            LOG.error(TAG + "prepare failed", t);
        } finally {
            prepared = true;
        }
    }
}
