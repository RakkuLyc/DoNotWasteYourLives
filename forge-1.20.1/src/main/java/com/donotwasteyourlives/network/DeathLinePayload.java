package com.donotwasteyourlives.network;

import net.minecraft.network.chat.Component;

/** Server -> client packet: the death phrase (the client translates it, wraps it and draws it). */
public record DeathLinePayload(Component text) {}
