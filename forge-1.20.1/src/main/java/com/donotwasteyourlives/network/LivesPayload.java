package com.donotwasteyourlives.network;

/** Server -> client packet: how many lives the player has and what the maximum is. */
public record LivesPayload(int lives, int max) {}
