package com.donotwasteyourlives.gametest;

import com.donotwasteyourlives.DoNotWasteYourLives;
import com.donotwasteyourlives.worldgen.LabRelocation;
import com.donotwasteyourlives.worldgen.RaritySimulator;
import com.mojang.datafixers.util.Pair;
import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.SectionPos;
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
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.slf4j.Logger;

/**
 * CLIENT script (development only; -Ddnwyl.smoke.relocation=true): in a real world, finds labs whose normal spot was near a bunker and that
 * were moved (LabRelocation), generates both, and checks: lab start exists at the moved spot, bunker start exists at its spot, their boxes do not
 * overlap, and the nearest-structure search (the code behind /locate) returns the moved lab. Screenshots from above. Run: ./gradlew runSmokeRelocationClient
 */
@EventBusSubscriber(modid = DoNotWasteYourLives.MOD_ID, value = Dist.CLIENT)
public final class ClientRelocationSmokeTest {
    private static final Logger LOG = LogUtils.getLogger();
    private static final boolean ENABLED = Boolean.getBoolean("dnwyl.smoke.relocation");
    private static final String TAG = "[SMOKE-RELOCATE] ";
    private static final long SEED = 20261215L;
    private static final int CASES = 8;

    private record Shot(String name, double x, double y, double z) {}

    private static int state;
    private static int wait;
    private static int shotIdx;
    private static volatile boolean prepared;
    private static final List<Shot> SHOTS = new ArrayList<>();

    private ClientRelocationSmokeTest() {}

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
            case 0 -> {
                if (!playing && mc.screen instanceof TitleScreen && ++wait > 40) {
                    LevelSettings settings = new LevelSettings("relocate" + System.currentTimeMillis(), GameType.CREATIVE,
                        false, Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT);
                    mc.createWorldOpenFlows().createFreshLevel(settings.levelName(), settings,
                        new WorldOptions(SEED, true, false), WorldPresets::createNormalWorldDimensions, mc.screen);
                    state = 1;
                    wait = 0;
                }
            }
            case 1 -> {
                if (playing && mc.screen == null && ++wait > 100) {
                    onServer(mc, ClientRelocationSmokeTest::prepare);
                    state = 2;
                    wait = 0;
                }
            }
            case 2 -> {
                if (prepared) {
                    mc.options.hideGui = true;
                    mc.options.pauseOnLostFocus = false;
                    state = 3;
                    wait = 0;
                }
            }
            case 3 -> shots(mc);
            default -> {
                if (++wait == 20) {
                    LOG.info(TAG + "DONE");
                    mc.stop();
                }
            }
        }
    }

    private static void shots(Minecraft mc) {
        if (shotIdx >= SHOTS.size()) {
            state = 4;
            wait = 0;
            return;
        }
        Shot s = SHOTS.get(shotIdx);
        if (wait == 0) {
            onServer(mc, p -> {
                if (shotIdx == 0) {
                    cmd(p, "gamemode spectator");
                    cmd(p, "time set noon");
                    cmd(p, "gamerule doDaylightCycle false");
                    cmd(p, "weather clear");
                }
                cmd(p, String.format(Locale.ROOT, "tp @s %.2f %.2f %.2f 0 90", s.x(), s.y(), s.z()));
            });
        }
        if (mc.screen != null) {
            mc.setScreen(null); // a pause menu (window lost focus) would cover the picture
        }
        if (wait == 300) {
            Screenshot.grab(mc.gameDirectory, "relocate_" + s.name() + ".png", mc.getMainRenderTarget(), msg -> {});
            LOG.info(TAG + "screenshot {}", s.name());
        }
        if (++wait > 310) {
            shotIdx++;
            wait = 0;
        }
    }

    private static StructureStart start(ServerLevel level, ChunkPos c, Structure structure) {
        LevelChunk chunk = (LevelChunk) level.getChunk(c.x, c.z, ChunkStatus.FULL, true);
        return level.structureManager().getStartForStructure(SectionPos.bottomOf(chunk), structure, chunk);
    }

    /** Biome at the chunk's centre, at the surface (the generation check uses the start position, roughly here). */
    private static String biome(ServerLevel level, ChunkPos c) {
        level.getChunk(c.x, c.z, ChunkStatus.FULL, true);
        BlockPos top = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG, c.getMiddleBlockPosition(0));
        return level.getBiome(top).unwrapKey().map(k -> k.location().getPath()).orElse("?");
    }

    private static void prepare(ServerPlayer p) {
        try {
            ServerLevel level = p.serverLevel();
            long seed = level.getSeed();
            var registry = level.registryAccess();
            StructureSet labSet = registry.registryOrThrow(Registries.STRUCTURE_SET)
                .get(ResourceLocation.fromNamespaceAndPath(DoNotWasteYourLives.MOD_ID, "abandoned_lab"));
            RandomSpreadStructurePlacement lab = (RandomSpreadStructurePlacement) labSet.placement();
            RandomSpreadStructurePlacement bunker = (RandomSpreadStructurePlacement) registry.registryOrThrow(Registries.STRUCTURE_SET)
                .get(ResourceLocation.fromNamespaceAndPath(DoNotWasteYourLives.MOD_ID, "underground_bunker")).placement();
            RandomSpreadStructurePlacement plain = new RandomSpreadStructurePlacement(lab.spacing(), lab.separation(), RandomSpreadType.LINEAR,
                RaritySimulator.LAB_SALT);
            Holder<Structure> labHolder = registry.registryOrThrow(Registries.STRUCTURE)
                .getHolderOrThrow(ResourceKey.create(Registries.STRUCTURE, ResourceLocation.fromNamespaceAndPath(DoNotWasteYourLives.MOD_ID, "abandoned_lab")));
            Structure labStructure = labHolder.value();
            Structure bunkerStructure = registry.registryOrThrow(Registries.STRUCTURE)
                .get(ResourceLocation.fromNamespaceAndPath(DoNotWasteYourLives.MOD_ID, "underground_bunker"));

            // moved labs, nearest to 0,0 first
            List<int[]> moved = new ArrayList<>();
            int ls = lab.spacing();
            for (int rx = -30; rx < 30; rx++) {
                for (int rz = -30; rz < 30; rz++) {
                    ChunkPos o = plain.getPotentialStructureChunk(seed, rx * ls, rz * ls);
                    ChunkPos m = lab.getPotentialStructureChunk(seed, rx * ls, rz * ls);
                    if (!o.equals(m)) {
                        moved.add(new int[] {o.x, o.z, m.x, m.z});
                    }
                }
            }
            moved.sort(Comparator.comparingLong(a -> (long) a[2] * a[2] + (long) a[3] * a[3]));
            LOG.info(TAG + "seed {}: {} moved lab spots in 60 x 60 regions", seed, moved.size());

            int checked = 0, bothGenerated = 0, overlaps = 0, locateOk = 0;
            for (int[] a : moved) {
                if (checked >= CASES) {
                    break;
                }
                checked++;
                ChunkPos orig = new ChunkPos(a[0], a[1]), now = new ChunkPos(a[2], a[3]);
                // the bunker spot that forced the move
                ChunkPos b = null;
                int bs = bunker.spacing();
                int e = RaritySimulator.EXCLUSION_CHUNKS;
                for (int qx = Math.floorDiv(orig.x - e, bs); qx <= Math.floorDiv(orig.x + e, bs) && b == null; qx++) {
                    for (int qz = Math.floorDiv(orig.z - e, bs); qz <= Math.floorDiv(orig.z + e, bs) && b == null; qz++) {
                        ChunkPos c = bunker.getPotentialStructureChunk(seed, qx * bs, qz * bs);
                        if (Math.abs(c.x - orig.x) <= e && Math.abs(c.z - orig.z) <= e) {
                            b = c;
                        }
                    }
                }
                StructureStart ls1 = start(level, now, labStructure);
                StructureStart bs1 = start(level, b, bunkerStructure);
                boolean labOk = ls1 != null && ls1.isValid(), bunkerOk = bs1 != null && bs1.isValid();
                String overlap = "n/a";
                if (labOk && bunkerOk) {
                    bothGenerated++;
                    BoundingBox lb = ls1.getBoundingBox(), bb = bs1.getBoundingBox();
                    boolean hit = lb.intersects(bb);
                    overlaps += hit ? 1 : 0;
                    int gapX = Math.max(lb.minX() - bb.maxX(), bb.minX() - lb.maxX()) - 1;
                    int gapZ = Math.max(lb.minZ() - bb.maxZ(), bb.minZ() - lb.maxZ()) - 1;
                    overlap = hit ? "OVERLAP" : "gap " + Math.max(gapX, gapZ) + " blocks";
                    if (SHOTS.size() < 3) {
                        double mx = (lb.getCenter().getX() + bb.getCenter().getX()) / 2.0, mz = (lb.getCenter().getZ() + bb.getCenter().getZ()) / 2.0;
                        SHOTS.add(new Shot("pair" + checked, mx, Math.max(lb.maxY(), bb.maxY()) + 70, mz));
                    }
                }
                if (!bunkerOk) {
                    // the game checks the biome at the centre of the rotated building, up to ~25 blocks from the chunk corner in any direction
                    StringBuilder around = new StringBuilder();
                    for (int dx = -24; dx <= 24; dx += 12) {
                        for (int dz = -24; dz <= 24; dz += 12) {
                            BlockPos q = new BlockPos(b.getMinBlockX() + dx, 0, b.getMinBlockZ() + dz);
                            level.getChunk(q.getX() >> 4, q.getZ() >> 4, ChunkStatus.FULL, true);
                            BlockPos top = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG, q);
                            around.append(level.getBiome(top).unwrapKey().map(k -> k.location().getPath()).orElse("?").replace("_", "")).append(dz == 24 ? " | " : ",");
                        }
                    }
                    LOG.info(TAG + "case {}: bunker {} not generated; biomes around its corner (x -24..24 rows, z -24..24): {}", checked, b, around);
                }
                // nearest-structure search from the lab's old spot must return the moved lab (or another lab even closer)
                BlockPos from = orig.getMiddleBlockPosition(64);
                Pair<BlockPos, Holder<Structure>> hit = level.getChunkSource().getGenerator()
                    .findNearestMapStructure(level, HolderSet.direct(labHolder), from, 20, false);
                boolean locate = hit != null && new ChunkPos(hit.getFirst()).equals(now);
                locateOk += locate ? 1 : 0;
                LOG.info(TAG + "case {}: biome at moved lab {} = {}, at the lab's old spot = {}, at bunker = {}", checked, now, biome(level, now), biome(level, orig), biome(level, b));
                LOG.info(TAG + "case {}: lab spot {} -> moved to {} ({} blocks); bunker {}; lab generated={} bunker generated={}; {}; /locate from old spot -> {}{}",
                    checked, orig, now, Math.round(16 * Math.hypot(now.x - orig.x, now.z - orig.z)), b, labOk, bunkerOk, overlap,
                    hit == null ? "none" : new ChunkPos(hit.getFirst()), locate ? " (the moved lab)" : "");
            }
            LOG.info(TAG + "summary: {} cases, both generated in {}, overlaps {}, /locate found the moved lab in {}", checked, bothGenerated, overlaps, locateOk);
        } catch (Exception e) {
            LOG.error(TAG + "failed", e);
        }
        prepared = true;
    }
}
