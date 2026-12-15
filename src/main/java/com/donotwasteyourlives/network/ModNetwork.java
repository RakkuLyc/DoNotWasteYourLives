package com.donotwasteyourlives.network;

import com.donotwasteyourlives.client.ClientDeathLine;
import com.donotwasteyourlives.client.ClientLivesState;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** Registers the mod's packets. */
public final class ModNetwork {
    private static final String PROTOCOL_VERSION = "1";

    private ModNetwork() {}

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(PROTOCOL_VERSION);
        registrar.playToClient(LivesPayload.TYPE, LivesPayload.CODEC,
            (payload, context) -> ClientLivesState.update(payload.lives(), payload.max()));
        registrar.playToClient(DeathLinePayload.TYPE, DeathLinePayload.CODEC,
            (payload, context) -> ClientDeathLine.show(payload.text()));
    }
}
