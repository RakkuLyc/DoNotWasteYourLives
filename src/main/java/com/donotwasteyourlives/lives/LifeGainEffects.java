package com.donotwasteyourlives.lives;

import com.donotwasteyourlives.DoNotWasteYourLives;
import com.donotwasteyourlives.LivesConfig;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/** What the player sees and hears on gaining a life: sound, particles, "+1 life (N)" and the green "Nice.". */
public final class LifeGainEffects {
    private LifeGainEffects() {}

    public static void play(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        level.playSound(null, player.blockPosition(), SoundEvents.ZOMBIE_VILLAGER_CONVERTED, SoundSource.PLAYERS, 1.0f, 0.7f);
        level.sendParticles(ParticleTypes.CRIMSON_SPORE, player.getX(), player.getY() + 1.0, player.getZ(),
            30, 0.4, 0.6, 0.4, 0.02);
        int lives = LivesManager.getLives(player);
        player.displayClientMessage(
            Component.translatable("message." + DoNotWasteYourLives.MOD_ID + ".life_gained", lives), true);
        showNice(player, lives);
    }

    /**
      * Green "Nice." in the centre of the screen; the shade gets lighter the more lives the player has now.
      * The empty subtitle erases the phrase of the last death, which would otherwise stay stuck.
     */
    private static void showNice(ServerPlayer player, int livesNow) {
        int color = NiceColor.forLives(livesNow, LivesConfig.maxLives());
        player.connection.send(new ClientboundSetTitlesAnimationPacket(5, 30, 10));
        player.connection.send(new ClientboundSetSubtitleTextPacket(Component.empty()));
        player.connection.send(new ClientboundSetTitleTextPacket(
            Component.translatable("title." + DoNotWasteYourLives.MOD_ID + ".nice").withStyle(style -> style.withColor(color))));
    }
}
