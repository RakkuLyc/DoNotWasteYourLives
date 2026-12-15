package com.donotwasteyourlives.gametest;

import com.donotwasteyourlives.DoNotWasteYourLives;
import com.donotwasteyourlives.ModAttachments;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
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
  * Automatic CLIENT script (development only; switched on by -Ddnwyl.smoke=true):
  * creates a disposable world, dies until lives run out, respawns, takes screenshots and tries to change mode by command.
  * Run with: ./gradlew runSmokeClient   (screenshots in run/smoke/screenshots, result in the log with "[SMOKE]")
 */
@EventBusSubscriber(modid = DoNotWasteYourLives.MOD_ID, value = Dist.CLIENT)
public final class ClientSmokeTest {
    private static final Logger LOG = LogUtils.getLogger();
    private static final boolean ENABLED = Boolean.getBoolean("dnwyl.smoke");
    /** Read only when needed (the configuration is not loaded yet when the class is created). */
    private static int startLives() {
        return com.donotwasteyourlives.LivesConfig.startingLives();
    }

    private enum State { CREATE_WORLD, IN_WORLD, KILL, DEATH_SCREEN, AFTER_RESPAWN, LOCK_TEST, LOCK_CHECK, DONE }

    private static State state = State.CREATE_WORLD;
    private static int wait;
    private static int deaths;

    private ClientSmokeTest() {}

    private static void go(State next) {
        state = next;
        wait = 0;
    }

    private static void shot(Minecraft mc, String name) {
        Screenshot.grab(mc.gameDirectory, "smoke_" + name + ".png", mc.getMainRenderTarget(), msg -> {});
        LOG.info("[SMOKE] screenshot {}", name);
    }

    private static void onServer(Minecraft mc, java.util.function.Consumer<ServerPlayer> action) {
        MinecraftServer server = mc.getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayers().get(0)));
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
                    LevelSettings settings = new LevelSettings("smoke" + System.currentTimeMillis(), GameType.SURVIVAL,
                        false, Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT);
                    mc.createWorldOpenFlows().createFreshLevel(settings.levelName(), settings,
                        WorldOptions.defaultWithRandomSeed(), WorldPresets::createNormalWorldDimensions, mc.screen);
                    LOG.info("[SMOKE] creating world");
                    go(State.IN_WORLD);
                }
            }
            case IN_WORLD -> {
                if (playing && mc.screen == null && ++wait > 100) {
                    shot(mc, "00_start_" + startLives() + "_lives");
                    go(State.KILL);
                }
            }
            case KILL -> {
                if (++wait > 15) {
                    onServer(mc, p -> {
                        LOG.info("[SMOKE] killing player, lives before = {}", p.getData(ModAttachments.LIVES));
                        p.kill();
                    });
                    go(State.DEATH_SCREEN);
                }
            }
            case DEATH_SCREEN -> {
                if (mc.screen instanceof DeathScreen && ++wait > 20) {
                    shot(mc, "d" + (deaths + 1) + "_deathscreen");
                    mc.player.respawn();
                    go(State.AFTER_RESPAWN);
                }
            }
            case AFTER_RESPAWN -> {
                if (playing && mc.screen == null && !mc.player.isDeadOrDying() && ++wait > 35) {
                    deaths++;
                    shot(mc, "d" + deaths + "_after_respawn");
                    onServer(mc, p -> LOG.info("[SMOKE] after death {}: lives={} gamemode={} last_phrase={}", deaths,
                        p.getData(ModAttachments.LIVES), p.gameMode.getGameModeForPlayer(), p.getData(ModAttachments.LAST_DEATH_MESSAGE)));
                    go(deaths < startLives() ? State.KILL : State.LOCK_TEST);
                }
            }
            case LOCK_TEST -> {
                if (++wait > 20) {
                    // The player's real path: the client sends the command, the server executes it.
                    mc.player.connection.sendCommand("gamemode creative");
                    mc.player.connection.sendCommand("gamemode survival");
                    go(State.LOCK_CHECK);
                }
            }
            case LOCK_CHECK -> {
                if (++wait > 30) {
                    onServer(mc, p -> LOG.info("[SMOKE] LOCK RESULT: after /gamemode creative and survival, mode={} lives={}",
                        p.gameMode.getGameModeForPlayer(), p.getData(ModAttachments.LIVES)));
                    shot(mc, "99_locked_spectator");
                    go(State.DONE);
                }
            }
            case DONE -> {
                if (++wait > 20) {
                    LOG.info("[SMOKE] DONE");
                    mc.stop();
                }
            }
        }
    }
}
