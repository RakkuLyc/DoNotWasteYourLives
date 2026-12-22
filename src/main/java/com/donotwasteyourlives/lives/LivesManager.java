package com.donotwasteyourlives.lives;

import com.donotwasteyourlives.LivesConfig;
import com.donotwasteyourlives.ModAttachments;
import com.donotwasteyourlives.network.LivesPayload;
import java.util.Collection;
import java.util.List;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.network.PacketDistributor;

/** All the lives rules on the server side. The events only call these methods. */
public final class LivesManager {
    private LivesManager() {}

    public static int getLives(ServerPlayer player) {
        return player.getData(ModAttachments.LIVES);
    }

    public static boolean isOut(ServerPlayer player) {
        return getLives(player) <= 0;
    }

    /** On joining the world: creates the starting value (first time), respects a lower maximum and re-applies spectator. */
    public static void onLogin(ServerPlayer player) {
        int max = LivesConfig.maxLives();
        if (getLives(player) > max) {
            player.setData(ModAttachments.LIVES, max);
        }
        enforceSpectator(player);
        sync(player);
    }

    /**
      * Counts a death. Each death only counts once, and whoever already has no lives loses nothing.
     *
      * @return {@code true} if a life was actually deducted
     */
    public static boolean registerDeath(ServerPlayer player) {
        if (player.getData(ModAttachments.DEATH_COUNTED)) {
            return false;
        }
        player.setData(ModAttachments.DEATH_COUNTED, true);
        int lives = getLives(player);
        if (lives <= 0) {
            return false;
        }
        player.setData(ModAttachments.LIVES, lives - 1);
        player.setData(ModAttachments.MESSAGE_PENDING, true);
        sync(player);
        return true;
    }

    /** Only someone still alive (1+ lives) and below the maximum can gain a life. */
    public static boolean canGainLife(ServerPlayer player) {
        int lives = getLives(player);
        return lives > 0 && lives < LivesConfig.maxLives();
    }

    /**
      * Gives back a life (the Heart item).
     *
      * @return {@code false} if the player is already at the maximum or has no lives (a spectator is not revived)
     */
    public static boolean tryGainLife(ServerPlayer player) {
        if (!canGainLife(player)) {
            return false;
        }
        player.setData(ModAttachments.LIVES, getLives(player) + 1);
        sync(player);
        return true;
    }

    /** Result of {@link #restoreGroup}: how many gained +1 life and how many were revived from 0. */
    public record GroupResult(int gained, int revived) {
        public boolean any() {
            return gained > 0 || revived > 0;
        }
    }

    /**
      * Group item (Glorified Heart): each player on the list below the maximum gains +1 life, and whoever has no lives
      * comes back with 1. Whoever is already at the maximum does not change. Whoever used the item (user) is the point revived players go to.
     */
    public static GroupResult restoreGroup(ServerPlayer user, Collection<ServerPlayer> targets) {
        int gained = 0;
        int revived = 0;
        // copy: reviving touches the players, and the server's list must not change under the loop
        for (ServerPlayer target : List.copyOf(targets)) {
            if (isOut(target)) {
                revive(target, user);
                revived++;
            } else if (tryGainLife(target)) {
                gained++;
            } else {
                continue;
            }
            LifeGainEffects.play(target);
        }
        return new GroupResult(gained, revived);
    }

    /**
      * Takes the player out of the "no lives" state: 1 life and back to the server's default mode (never spectator).
      * The order matters: with 0 lives the mode change event is cancelled, so the life goes up first.
      * Whoever is alive (spectator) is taken near the one who used the item, because a spectator can be inside a
      * wall, in the void or in another dimension and would die again the instant it went back to the normal mode.
      * Whoever is on the death screen gets the number and the mode changed (on respawn both are copied), but is not
      * teleported: the respawn places the player.
     */
    public static void revive(ServerPlayer target, ServerPlayer anchor) {
        target.setData(ModAttachments.LIVES, 1);
        if (target.isAlive()) {
            if (target != anchor) {
                target.teleportTo(anchor.serverLevel(), anchor.getX(), anchor.getY(), anchor.getZ(),
                    anchor.getYRot(), anchor.getXRot());
            }
            target.resetFallDistance();
        }
        MinecraftServer server = target.server;
        GameType mode = server.getDefaultGameType();
        if (mode == GameType.SPECTATOR) {
            mode = GameType.SURVIVAL;
        }
        target.setGameMode(mode);
        sync(target);
    }

    /**
      * If the player has no lives and is outside spectator, puts them back. Never on the death screen: the game
      * decides on respawn whether the XP is carried over by looking at the mode of the dead player, and a spectator
      * keeps it (the XP already dropped would be duplicated). The respawn event applies spectator to the new player.
     */
    public static void enforceSpectator(ServerPlayer player) {
        if (player.isAlive() && isOut(player) && player.gameMode.getGameModeForPlayer() != GameType.SPECTATOR) {
            player.setGameMode(GameType.SPECTATOR);
        }
    }

    /** Sends the number of lives to the client, if it has the mod (without the channel there is no HUD to update). */
    public static void sync(ServerPlayer player) {
        // fake players (machines of other mods using an item) have no client and no real connection
        if (!(player instanceof FakePlayer) && player.connection.hasChannel(LivesPayload.TYPE)) {
            PacketDistributor.sendToPlayer(player, new LivesPayload(getLives(player), LivesConfig.maxLives()));
        }
    }
}
