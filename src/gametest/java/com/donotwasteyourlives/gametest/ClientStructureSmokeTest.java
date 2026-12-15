package com.donotwasteyourlives.gametest;

import com.donotwasteyourlives.DoNotWasteYourLives;
import com.mojang.logging.LogUtils;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.slf4j.Logger;

/**
  * CLIENT script for the laboratory structure (development only; -Ddnwyl.smoke.structure=true):
  * creates a disposable world, levels the terrain, places the laboratory with the real command
  * {@code /place template donotwasteyourlives:abandoned_lab}, scans the world for containers and takes screenshots
  * from outside and inside (cameras looking where the chests and barrels used to be). Run: ./gradlew runSmokeStructureClient
 */
@EventBusSubscriber(modid = DoNotWasteYourLives.MOD_ID, value = Dist.CLIENT)
public final class ClientStructureSmokeTest {
    private static final Logger LOG = LogUtils.getLogger();
    private static final boolean ENABLED = Boolean.getBoolean("dnwyl.smoke.structure");
    private static final String TAG = "[SMOKE-STRUCT] ";

    // Size of the file (x, y, z) and ground layer (GY): the ground is at origin.y + 7.
    private static final int SX = 42, SY = 23, SZ = 36, GY = 7;

    /** name, camera (eye) and target, in the structure's coordinates. */
    private record Shot(String name, double cx, double cy, double cz, double tx, double ty, double tz) {}

    private static final Shot[] SHOTS = {
        new Shot("01_exterior_front", 21, 26, -10, 21, 8, 20),
        new Shot("02_exterior_diagonal", -8, 24, -8, 21, 9, 18),
        new Shot("03_basement_west_pair", 9.5, 3.6, 19.5, 5.5, 2.5, 19.7),
        new Shot("04_basement_stack", 23.5, 4.6, 20.5, 23.5, 3, 16.5),
        new Shot("05_basement_east", 32.5, 3.6, 17.5, 36.5, 2.5, 17.5),
        new Shot("06_ground_barrels", 28.5, 9.6, 26.5, 32.5, 8.5, 26.5),
        new Shot("07_ground_chest", 15.5, 9.6, 26.5, 15.5, 8.8, 30.5),
        new Shot("08_ground_chest_lab", 7.5, 9.6, 9.5, 11.5, 8.8, 9.5),
    };

    private enum State { CREATE_WORLD, IN_WORLD, PLACE, AFTER_PLACE, SHOTS, DONE }

    private static State state = State.CREATE_WORLD;
    private static int wait;
    private static int shotIdx;
    private static BlockPos origin;

    private ClientStructureSmokeTest() {}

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
                    LevelSettings settings = new LevelSettings("struct" + System.currentTimeMillis(), GameType.CREATIVE,
                        false, Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT);
                    mc.createWorldOpenFlows().createFreshLevel(settings.levelName(), settings,
                        WorldOptions.defaultWithRandomSeed(), WorldPresets::createNormalWorldDimensions, mc.screen);
                    go(State.IN_WORLD);
                }
            }
            case IN_WORLD -> {
                if (playing && mc.screen == null && ++wait > 100) {
                    go(State.PLACE);
                }
            }
            case PLACE -> {
                onServer(mc, SmokePlace::run);
                go(State.AFTER_PLACE);
            }
            case AFTER_PLACE -> {
                if (++wait > 200) {
                    onServer(mc, ClientStructureSmokeTest::scan);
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
        if (shotIdx >= SHOTS.length) {
            go(State.DONE);
            return;
        }
        Shot s = SHOTS[shotIdx];
        if (wait == 0) {
            onServer(mc, p -> {
                if (shotIdx == 0 || !p.isSpectator()) {
                    cmd(p, "gamemode spectator");
                    cmd(p, "effect give @s minecraft:night_vision infinite 0 true");
                    cmd(p, "time set noon");
                }
                double x = origin.getX() + s.cx(), y = origin.getY() + s.cy() - 1.62, z = origin.getZ() + s.cz();
                double dx = s.tx() - s.cx(), dy = s.ty() - s.cy(), dz = s.tz() - s.cz();
                double yaw = Math.toDegrees(Math.atan2(-dx, dz));
                double pitch = -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)));
                cmd(p, String.format(Locale.ROOT, "tp @s %.2f %.2f %.2f %.1f %.1f", x, y, z, yaw, pitch));
            });
        }
        // The client has to rebuild the mesh of the new blocks: waits longer on the first screenshot.
        int shotAt = shotIdx == 0 ? 220 : 90;
        if (wait == shotAt) {
            onServer(mc, p -> {
                BlockPos eye = BlockPos.containing(p.getEyePosition());
                BlockPos target = origin.offset((int) Math.floor(s.tx()), (int) Math.floor(s.ty()), (int) Math.floor(s.tz()));
                LOG.info(TAG + "{}: eye at structure coords ({}, {}, {}), wanted ({}, {}, {}); eye block={}, target block={}, yaw={} pitch={}",
                    s.name(), String.format(Locale.ROOT, "%.1f", p.getEyePosition().x - origin.getX()),
                    String.format(Locale.ROOT, "%.1f", p.getEyePosition().y - origin.getY()),
                    String.format(Locale.ROOT, "%.1f", p.getEyePosition().z - origin.getZ()),
                    s.cx(), s.cy(), s.cz(), p.level().getBlockState(eye).getBlock().getName().getString(),
                    p.level().getBlockState(target).getBlock().getName().getString(),
                    String.format(Locale.ROOT, "%.1f", p.getYRot()), String.format(Locale.ROOT, "%.1f", p.getXRot()));
            });
            Screenshot.grab(mc.gameDirectory, "struct_" + s.name() + ".png", mc.getMainRenderTarget(), msg -> {});
            LOG.info(TAG + "screenshot {}", s.name());
        }
        if (++wait > shotAt + 10) {
            shotIdx++;
            wait = 0;
        }
    }

    /** Levels the terrain around and places the laboratory with the real command. */
    private static final class SmokePlace {
        static void run(ServerPlayer p) {
            ServerLevel level = p.serverLevel();
            int px = p.blockPosition().getX() + 8, pz = p.blockPosition().getZ() + 8;
            int base = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, px, pz) - 1; // ground block
            origin = new BlockPos(px, base - GY, pz);
            int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
            BlockState stone = Blocks.STONE.defaultBlockState();
            BlockState grass = Blocks.GRASS_BLOCK.defaultBlockState();
            BlockState air = Blocks.AIR.defaultBlockState();
            int m = 12;
            for (int x = px - m; x < px + SX + m; x++) {
                for (int z = pz - m; z < pz + SZ + m; z++) {
                    for (int y = base - 16; y <= base + 34; y++) {
                        BlockState st = y < base ? stone : (y == base ? grass : air);
                        level.setBlock(new BlockPos(x, y, z), st, flags);
                    }
                }
            }
            LOG.info(TAG + "terrain flattened, ground y={}, origin={}", base, origin);
            cmd(p, String.format(Locale.ROOT, "place template %s:abandoned_lab %d %d %d",
                DoNotWasteYourLives.MOD_ID, origin.getX(), origin.getY(), origin.getZ()));
            cmd(p, "gamerule doDaylightCycle false");
            cmd(p, "weather clear");
        }
    }

    /** Counts, in the real world, blocks and block entities of the laboratory's box. */
    private static void scan(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        Map<String, Integer> containerEntities = new TreeMap<>();
        Map<String, Integer> blocks = new TreeMap<>();
        int placed = 0;
        for (int x = 0; x < SX; x++) {
            for (int y = 0; y < SY; y++) {
                for (int z = 0; z < SZ; z++) {
                    BlockPos pos = origin.offset(x, y, z);
                    BlockState st = level.getBlockState(pos);
                    if (!st.isAir()) {
                        placed++;
                    }
                    if (st.is(Blocks.CHEST) || st.is(Blocks.TRAPPED_CHEST) || st.is(Blocks.BARREL)
                        || st.is(Blocks.BREWING_STAND) || st.is(Blocks.SMOKER) || st.is(Blocks.FURNACE)
                        || st.is(Blocks.BLAST_FURNACE) || st.is(Blocks.LECTERN) || st.is(Blocks.BOOKSHELF)) {
                        blocks.merge(st.getBlock().getName().getString(), 1, Integer::sum);
                    }
                    BlockEntity be = level.getBlockEntity(pos);
                    if (be instanceof BaseContainerBlockEntity) {
                        containerEntities.merge(be.getClass().getSimpleName(), 1, Integer::sum);
                    }
                }
            }
        }
        LOG.info(TAG + "non-air blocks in the lab box: {}", placed);
        LOG.info(TAG + "storage/furniture blocks in the box: {}", blocks);
        LOG.info(TAG + "container block entities in the box: {}", containerEntities);
        LOG.info(TAG + "CHEST/BARREL block entities: chest={} barrel={}",
            containerEntities.getOrDefault("ChestBlockEntity", 0), containerEntities.getOrDefault("BarrelBlockEntity", 0));
    }
}
