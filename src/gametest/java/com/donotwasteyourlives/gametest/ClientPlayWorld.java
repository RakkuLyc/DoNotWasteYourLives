package com.donotwasteyourlives.gametest;

import com.donotwasteyourlives.DoNotWasteYourLives;
import com.mojang.logging.LogUtils;
import java.nio.file.Path;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.slf4j.Logger;

/**
 * Development only (-Ddnwyl.play=true): creates a disposable world with commands allowed and leaves the game open.
 * With -Ddnwyl.play.lab=true the world is creative, the terrain around the spawn is levelled and the BARE laboratory
 * (no chests: the template has none) is placed in front of the player, so chests can be placed by hand.
 * With -Ddnwyl.play.lab.nbt=PATH the template is read from that file instead of the mod's own (to look at a candidate
 * template without replacing the active one); it is placed like the real generation does (flags 18).
 * With -Ddnwyl.play.lab.real=true the laboratory is generated for real with /place structure (processors, chests, ores), on the natural terrain.
 * With -Ddnwyl.play.bunker=true the same is done with the BARE underground bunker (its 36 chest markers are in the template), to build in it.
 */
@EventBusSubscriber(modid = DoNotWasteYourLives.MOD_ID, value = Dist.CLIENT)
public final class ClientPlayWorld {
    private static final Logger LOG = LogUtils.getLogger();
    private static final boolean LAB = Boolean.getBoolean("dnwyl.play.lab");
    private static final boolean LAB_REAL = Boolean.getBoolean("dnwyl.play.lab.real");
    private static final String LAB_NBT = System.getProperty("dnwyl.play.lab.nbt", "");
    private static final boolean BUNKER = Boolean.getBoolean("dnwyl.play.bunker");
    private static final boolean ENABLED = Boolean.getBoolean("dnwyl.play") || LAB || BUNKER;
    private static final String STRUCTURE = BUNKER ? "underground_bunker" : "abandoned_lab";
    /** Size of the template file (x, z) and its ground layer: the laboratory 42x36 with the ground at file y 7, the bunker 32x44 with it at 19. */
    private static final int SX = BUNKER ? 32 : 42, SZ = BUNKER ? 44 : 36, GY = BUNKER ? 19 : 7;
    private static boolean created;
    private static boolean placed;
    private static int wait;

    private ClientPlayWorld() {}

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (ENABLED && (LAB || BUNKER) && created && !placed && mc.player != null && mc.level != null && mc.screen == null && ++wait > 100) {
            placed = true;
            MinecraftServer server = mc.getSingleplayerServer();
            server.execute(() -> placeLab(server.getPlayerList().getPlayers().get(0)));
            return;
        }
        if (!ENABLED || created || mc.level != null || !(mc.screen instanceof TitleScreen) || ++wait < 40) {
            return;
        }
        created = true;
        wait = 0;
        LevelSettings settings = new LevelSettings((BUNKER ? "bunker-play" : LAB ? "lab-chests" : "test") + System.currentTimeMillis(),
            LAB || BUNKER ? GameType.CREATIVE : GameType.SURVIVAL,
            false, Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT);
        mc.createWorldOpenFlows().createFreshLevel(settings.levelName(), settings,
            WorldOptions.defaultWithRandomSeed(), WorldPresets::createNormalWorldDimensions, mc.screen);
    }

    /** Levels the terrain around the player, places the bare laboratory with the real command and puts the player in front of it. */
    private static void placeLab(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        int px = p.blockPosition().getX() + 8, pz = p.blockPosition().getZ() + 8;
        int base = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, px, pz) - 1; // ground block
        BlockPos origin = new BlockPos(px, base - GY, pz);
        int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
        if (LAB_REAL) {
            cmd(p, String.format(Locale.ROOT, "place structure %s:%s %d %d %d", DoNotWasteYourLives.MOD_ID, STRUCTURE, px, base, pz));
            cmd(p, "gamerule doDaylightCycle false");
            cmd(p, "gamerule doMobSpawning false");
            cmd(p, "time set day");
            cmd(p, "weather clear");
            cmd(p, String.format(Locale.ROOT, "tp @s %d %d %d 0 20", px + 20, base + 12, pz - 6));
            LOG.info("[PLAY-LAB] real structure generated at {} {} {} (random rotation; fly around, the player was put 12 blocks above the ground)", px, base, pz);
            return;
        }
        BlockState stone = Blocks.STONE.defaultBlockState();
        BlockState grass = Blocks.GRASS_BLOCK.defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();
        int m = 12;
        for (int x = px - m; x < px + SX + m; x++) {
            for (int z = pz - m; z < pz + SZ + m; z++) {
                for (int y = base - GY - 2; y <= base + 34; y++) {
                    BlockState st = y < base ? stone : (y == base ? grass : air);
                    level.setBlock(new BlockPos(x, y, z), st, flags);
                }
            }
        }
        if (LAB_NBT.isEmpty()) {
            cmd(p, String.format(Locale.ROOT, "place template %s:%s %d %d %d",
                DoNotWasteYourLives.MOD_ID, STRUCTURE, origin.getX(), origin.getY(), origin.getZ()));
        } else {
            try {
                StructureTemplate template = new StructureTemplate();
                template.load(level.holderLookup(Registries.BLOCK), NbtIo.readCompressed(Path.of(LAB_NBT), NbtAccounter.unlimitedHeap()));
                template.placeInWorld(level, origin, origin, new StructurePlaceSettings(), RandomSource.create(1), flags);
                LOG.info("[PLAY-LAB] template read from {}", LAB_NBT);
            } catch (java.io.IOException e) {
                LOG.error("[PLAY-LAB] cannot read {}", LAB_NBT, e);
            }
        }
        cmd(p, "gamerule doDaylightCycle false");
        cmd(p, "gamerule doMobSpawning false");
        cmd(p, "time set day");
        cmd(p, "weather clear");
        // in front of the building (the lab file z < 8; the bunker's entrance trench is at x 15, file z 0..9), looking at it (yaw 0 = south)
        if (BUNKER) {
            cmd(p, String.format(Locale.ROOT, "tp @s %d %d %d 0 10", origin.getX() + 15, base + 1, origin.getZ() - 4));
        } else {
            cmd(p, String.format(Locale.ROOT, "tp @s %d %d %d 0 10", origin.getX() + 21, base + 1, origin.getZ() + 3));
        }
        LOG.info("[PLAY-LAB] {}: ground y={}, ORIGIN (file cell 0,0,0) = {} {} {}, rotation none: world = origin + file cell, ground layer = file y {}",
            STRUCTURE, base, origin.getX(), origin.getY(), origin.getZ(), GY);
    }

    private static void cmd(ServerPlayer p, String command) {
        p.server.getCommands().performPrefixedCommand(p.createCommandSourceStack(), command);
    }
}
