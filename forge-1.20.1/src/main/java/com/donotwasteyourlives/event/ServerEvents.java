package com.donotwasteyourlives.event;

import com.donotwasteyourlives.DoNotWasteYourLives;
import com.donotwasteyourlives.ModAttachments;
import com.donotwasteyourlives.lives.DeathMessenger;
import com.donotwasteyourlives.lives.LivesManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.TickEvent.PlayerTickEvent;

/** Connects what happens in the game (death, login, respawn, mode change) to the lives rules. */
@EventBusSubscriber(modid = DoNotWasteYourLives.MOD_ID)
public final class ServerEvents {
    private static final int SPECTATOR_CHECK_INTERVAL_TICKS = 20;

    private ServerEvents() {}

    private static int lastMaxLives;

    @SubscribeEvent
    public static void onServerTick(net.minecraftforge.event.TickEvent.ServerTickEvent event) {
        if (event.phase != net.minecraftforge.event.TickEvent.Phase.END) return;
        if (event.getServer().getTickCount() % 10 == 0) com.donotwasteyourlives.CommonConfigReload.check();
        int max = com.donotwasteyourlives.LivesConfig.maxLives();
        if (max != lastMaxLives) {
            lastMaxLives = max;
            event.getServer().getPlayerList().getPlayers().forEach(LivesManager::onLogin);
        }
    }

    /**
     * Lowest priority and, by default, cancelled events do not get here:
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

    /** On respawn: applies spectator again if out of lives and shows the message of the death that just happened. */
    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        LivesManager.enforceSpectator(player);
        LivesManager.sync(player);
        // Coming back from the End (end conquered) also fires this event, but it is not a death.
        if (!event.isEndConquered() && ModAttachments.data(player).getBoolean(ModAttachments.MESSAGE_PENDING)) {
            ModAttachments.data(player).putBoolean(ModAttachments.MESSAGE_PENDING, false);
            DeathMessenger.send(player, LivesManager.getLives(player));
        }
    }

    /** Out of lives: no mode change (/gamemode, F3+F4, /defaultgamemode...) is allowed, except to spectator. */
    @SubscribeEvent
    public static void onChangeGameMode(PlayerEvent.PlayerChangeGameModeEvent event) {
        if (event.getEntity() instanceof ServerPlayer player
            && event.getNewGameMode() != GameType.SPECTATOR
            && LivesManager.isOut(player)) {
            event.setCanceled(true);
        }
    }

    /**
     * Safety net: the game restores the saved mode on login and respawn WITHOUT firing the event above,
     * and other mods may change the mode. Once a second, whoever is out of lives goes back to spectator.
     */
    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent event) {
        if (event.phase != net.minecraftforge.event.TickEvent.Phase.END) return;
        if (event.player instanceof ServerPlayer player
            && player.tickCount % SPECTATOR_CHECK_INTERVAL_TICKS == 0) {
            LivesManager.enforceSpectator(player);
        }
    }
}
