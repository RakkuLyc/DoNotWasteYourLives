package com.donotwasteyourlives.event;

import com.donotwasteyourlives.DoNotWasteYourLives;
import com.donotwasteyourlives.LivesConfig;
import com.donotwasteyourlives.ModAttachments;
import com.donotwasteyourlives.lives.DeathMessenger;
import com.donotwasteyourlives.lives.LivesManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Connects the game's happenings (dying, joining, respawning, changing mode) to the lives rules. */
@EventBusSubscriber(modid = DoNotWasteYourLives.MOD_ID)
public final class ServerEvents {
    private static final int SPECTATOR_CHECK_INTERVAL_TICKS = 20;

    private ServerEvents() {}

    private static int lastMaxLives;

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        int max = LivesConfig.maxLives();
        if (max != lastMaxLives) {
            lastMaxLives = max;
            event.getServer().getPlayerList().getPlayers().forEach(LivesManager::onLogin);
        }
    }

    /**
      * Lowest priority and, by default, cancelled events do not reach here:
      * if a Totem of Undying (or another mod) prevented the death, no life is spent.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            LivesManager.registerDeath(player);
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            LivesManager.onLogin(player);
        }
    }

    /** On respawn: re-applies spectator if lives ran out and shows the message of the death that just happened. */
    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        LivesManager.enforceSpectator(player);
        LivesManager.sync(player);
        // Coming back from the End (end conquered) also fires this event, but it is not a death.
        if (!event.isEndConquered() && player.getData(ModAttachments.MESSAGE_PENDING)) {
            player.setData(ModAttachments.MESSAGE_PENDING, false);
            DeathMessenger.send(player, LivesManager.getLives(player));
        }
    }

    /** No lives: no mode change (/gamemode, F3+F4, /defaultgamemode...) is allowed, except to spectator. */
    @SubscribeEvent
    public static void onChangeGameMode(PlayerEvent.PlayerChangeGameModeEvent event) {
        if (event.getEntity() instanceof ServerPlayer player
            && event.getNewGameMode() != GameType.SPECTATOR
            && LivesManager.isOut(player)) {
            event.setCanceled(true);
        }
    }

    /**
      * Safety net: the game restores the saved mode on login and on respawn WITHOUT firing the event above,
      * and other mods can change the mode. Once a second, whoever has no lives goes back to spectator.
     */
    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player
            && player.tickCount % SPECTATOR_CHECK_INTERVAL_TICKS == 0) {
            LivesManager.enforceSpectator(player);
        }
    }
}
