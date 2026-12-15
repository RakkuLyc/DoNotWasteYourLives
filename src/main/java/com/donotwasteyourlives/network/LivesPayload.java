package com.donotwasteyourlives.network;

import com.donotwasteyourlives.DoNotWasteYourLives;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Server -> client packet: how many lives the player has and what the maximum is. */
public record LivesPayload(int lives, int max) implements CustomPacketPayload {
    public static final Type<LivesPayload> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(DoNotWasteYourLives.MOD_ID, "lives"));

    public static final StreamCodec<RegistryFriendlyByteBuf, LivesPayload> CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT, LivesPayload::lives,
        ByteBufCodecs.VAR_INT, LivesPayload::max,
        LivesPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
