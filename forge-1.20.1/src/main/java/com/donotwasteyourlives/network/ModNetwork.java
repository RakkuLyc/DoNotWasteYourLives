package com.donotwasteyourlives.network;

import com.donotwasteyourlives.DoNotWasteYourLives;
import com.donotwasteyourlives.client.ClientDeathLine;
import com.donotwasteyourlives.client.ClientLivesState;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public final class ModNetwork {
    private static final String VERSION = "1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
        ResourceLocation.fromNamespaceAndPath(DoNotWasteYourLives.MOD_ID, "main"),
        () -> VERSION, VERSION::equals, VERSION::equals);

    private ModNetwork() {}

    public static void register() {
        CHANNEL.messageBuilder(LivesPayload.class, 0, NetworkDirection.PLAY_TO_CLIENT)
            .encoder((p, buf) -> buf.writeVarInt(p.lives()).writeVarInt(p.max()))
            .decoder(buf -> new LivesPayload(buf.readVarInt(), buf.readVarInt()))
            .consumerMainThread((p, ctx) -> ClientLivesState.update(p.lives(), p.max())).add();
        CHANNEL.messageBuilder(DeathLinePayload.class, 1, NetworkDirection.PLAY_TO_CLIENT)
            .encoder((p, buf) -> buf.writeComponent(p.text()))
            .decoder(buf -> new DeathLinePayload(buf.readComponent()))
            .consumerMainThread((p, ctx) -> ClientDeathLine.show(p.text())).add();
    }

    public static boolean connected(ServerPlayer player) {
        // fake players (machines of other mods using an item) have no client and their connection has no channel
        return !(player instanceof net.minecraftforge.common.util.FakePlayer)
            && player.connection != null && CHANNEL.isRemotePresent(player.connection.connection);
    }

    public static void sendToPlayer(ServerPlayer player, Object message) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), message);
    }
}
