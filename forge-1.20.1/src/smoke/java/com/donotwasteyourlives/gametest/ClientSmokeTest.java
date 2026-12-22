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
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.event.TickEvent.ClientTickEvent;
import org.slf4j.Logger;

/**
 * Automatic CLIENT script (development only; enabled by -Ddnwyl.smoke=true):
 * creates a disposable world, dies until out of lives, respawns, takes screenshots and tries to change mode by command.
 * Run with: ./gradlew runClient -Psmoke   (screenshots in run/smoke/screenshots, result in the log as "[SMOKE]")
 */
@EventBusSubscriber(modid = DoNotWasteYourLives.MOD_ID, value = Dist.CLIENT)
public final class ClientSmokeTest {
    private static final Logger LOG = LogUtils.getLogger();
    private static final boolean ENABLED = Boolean.getBoolean("dnwyl.smoke");
    /** Read only when needed (the configuration is not loaded yet when the class is created). */
    private static int startLives() {
        return com.donotwasteyourlives.LivesConfig.startingLives();
    }

    private enum State { CONFIG, CREATE_WORLD, IN_WORLD, KILL, DEATH_SCREEN, AFTER_RESPAWN, LOCK_TEST, LOCK_CHECK, DONE }

    private static State state = State.CONFIG;
    private static int wait;
    private static int deaths;
    private static int ticks;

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
    public static void onTick(ClientTickEvent event) {
        if (!ENABLED || event.phase != net.minecraftforge.event.TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (++ticks > 3600) { LOG.error("[SMOKE] Timeout in {}", state); mc.stop(); return; }
        boolean playing = mc.player != null && mc.level != null;
        switch (state) {
            case CONFIG -> {
                if (mc.screen instanceof TitleScreen title && ++wait > 50) {
                    mc.setScreen(new com.donotwasteyourlives.client.config.ConfigScreen(title));
                    wait = 0;
                } else if (mc.screen instanceof com.donotwasteyourlives.client.config.ConfigScreen config && ++wait % 20 == 0) {
                    int page = wait / 20;
                    shot(mc, "config_" + page);
                    if (page < config.pages().size()) config.select(config.pages().get(page));
                    else { config.onClose(); go(State.CREATE_WORLD); }
                }
            }
            case CREATE_WORLD -> {
                if (!playing && mc.screen instanceof TitleScreen && ++wait > 40) {
                    LevelSettings settings = new LevelSettings("smoke" + System.currentTimeMillis(), GameType.SURVIVAL,
                        false, Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT);
                    mc.createWorldOpenFlows().createFreshLevel(settings.levelName(), settings,
                        WorldOptions.defaultWithRandomSeed(), WorldPresets::createNormalWorldDimensions);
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
                        LOG.info("[SMOKE] killing player, lives before = {}", ModAttachments.data(p).getInt(ModAttachments.LIVES));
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
                        ModAttachments.data(p).getInt(ModAttachments.LIVES), p.gameMode.getGameModeForPlayer(), ModAttachments.data(p).getString(ModAttachments.LAST_DEATH_MESSAGE)));
                    go(deaths < startLives() ? State.KILL : State.LOCK_TEST);
                }
            }
            case LOCK_TEST -> {
                if (++wait > 20) {
                    // The player's real path: the client sends the command, the server runs it.
                    mc.player.connection.sendCommand("gamemode creative");
                    mc.player.connection.sendCommand("gamemode survival");
                    go(State.LOCK_CHECK);
                }
            }
            case LOCK_CHECK -> {
                if (++wait > 30) {
                    onServer(mc, p -> LOG.info("[SMOKE] LOCK RESULT: after /gamemode creative and survival, mode={} lives={}",
                        p.gameMode.getGameModeForPlayer(), ModAttachments.data(p).getInt(ModAttachments.LIVES)));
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
