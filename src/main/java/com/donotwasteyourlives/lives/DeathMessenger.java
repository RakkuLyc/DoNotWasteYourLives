package com.donotwasteyourlives.lives;

import com.donotwasteyourlives.DoNotWasteYourLives;
import com.donotwasteyourlives.LivesConfig;
import com.donotwasteyourlives.ModAttachments;
import com.donotwasteyourlives.network.DeathLinePayload;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.neoforged.neoforge.network.PacketDistributor;

/** Shows, only on the screen of whoever died, the cold message of the right tier (big title and subtitle in the centre of the screen, and a sound; nothing goes to chat). */
public final class DeathMessenger {
    /** Light gray: the dark gray almost vanished on dark scenery (seen in the screenshot). */
    private static final int FINAL_COLOR = 0xCFCFCF;

    private DeathMessenger() {}

    public static void send(ServerPlayer player, int remaining) {
        // The tiers are measured against the STARTING lives (not the cap): someone who starts with 5 and has a cap of 15 still feels 5 -> 0 as before.
        DeathTier tier = DeathTier.of(remaining, LivesConfig.startingLives());
        String last = player.getData(ModAttachments.LAST_DEATH_MESSAGE);
        int lastIndex = 0;
        for (int i = 1; i <= DeathTier.MESSAGES_PER_TIER; i++) {
            if (tier.messageKey(DoNotWasteYourLives.MOD_ID, i).equals(last)) {
                lastIndex = i;
            }
        }
        int index = DeathTier.pickIndex(DeathTier.MESSAGES_PER_TIER, lastIndex, n -> player.getRandom().nextInt(n));
        player.setData(ModAttachments.LAST_DEATH_MESSAGE, tier.messageKey(DoNotWasteYourLives.MOD_ID, index));
        MutableComponent line = style(Component.translatable(tier.messageKey(DoNotWasteYourLives.MOD_ID, index)), tier);

        player.connection.send(new ClientboundSetTitlesAnimationPacket(10, 70, 30));
        player.connection.send(new ClientboundSetTitleTextPacket(style(title(tier, remaining), tier)));
        // The phrase goes in a packet of its own: the game's subtitle does not wrap lines and cut off long phrases.
        // Without the mod's channel on the client (should not happen), it falls back to the ordinary subtitle.
        if (player.connection.hasChannel(DeathLinePayload.TYPE)) {
            PacketDistributor.sendToPlayer(player, new DeathLinePayload(line));
        } else {
            player.connection.send(new ClientboundSetSubtitleTextPacket(line));
        }
        player.playNotifySound(sound(tier), SoundSource.MASTER, 1.0f, tier == DeathTier.FINAL ? 0.6f : 1.0f);
    }

    private static MutableComponent title(DeathTier tier, int remaining) {
        return switch (tier) {
            case FINAL -> Component.translatable("title." + DoNotWasteYourLives.MOD_ID + ".final");
            case LAST -> Component.translatable("title." + DoNotWasteYourLives.MOD_ID + ".last");
            default -> Component.translatable("title." + DoNotWasteYourLives.MOD_ID + ".remaining", remaining);
        };
    }

    /** Colour and style follow the tone: neutral, uneasy, alarmed, grave and, finally, mourning. */
    private static MutableComponent style(MutableComponent text, DeathTier tier) {
        return switch (tier) {
            case HOPEFUL -> text.withStyle(ChatFormatting.GRAY);
            case UNEASY -> text.withStyle(ChatFormatting.GOLD);
            case ALARMING -> text.withStyle(ChatFormatting.RED);
            case LAST -> text.withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD);
            case FINAL -> text.withStyle(style -> style.withColor(FINAL_COLOR).withItalic(true));
        };
    }

    private static SoundEvent sound(DeathTier tier) {
        return switch (tier) {
            case HOPEFUL -> SoundEvents.AMETHYST_BLOCK_CHIME;
            case UNEASY -> SoundEvents.AMBIENT_CAVE.value();
            case ALARMING -> SoundEvents.WARDEN_HEARTBEAT;
            case LAST -> SoundEvents.WARDEN_NEARBY_CLOSER;
            case FINAL -> SoundEvents.ALLAY_DEATH;
        };
    }
}
