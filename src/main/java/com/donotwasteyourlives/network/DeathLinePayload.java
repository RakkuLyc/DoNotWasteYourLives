package com.donotwasteyourlives.network;

import com.donotwasteyourlives.DoNotWasteYourLives;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Server -> client packet: the death phrase (the client translates it, breaks it into lines and draws it). */
public record DeathLinePayload(Component text) implements CustomPacketPayload {
    public static final Type<DeathLinePayload> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(DoNotWasteYourLives.MOD_ID, "death_line"));

    public static final StreamCodec<RegistryFriendlyByteBuf, DeathLinePayload> CODEC =
        ComponentSerialization.STREAM_CODEC.map(DeathLinePayload::new, DeathLinePayload::text);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
