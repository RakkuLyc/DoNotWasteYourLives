package com.donotwasteyourlives.client;

import net.minecraft.network.chat.Component;

/** The last death phrase to draw. No client classes, so it is safe to load on the server. */
public final class ClientDeathLine {
    private static Component text;
    private static int startTick = -1;

    private ClientDeathLine() {}

    public static void show(Component newText) {
        text = newText;
        startTick = -1;
    }

    public static void clear() {
        text = null;
        startTick = -1;
    }

    public static Component text() {
        return text;
    }

    /** GUI tick at which the phrase started to show; -1 while drawing has not started. */
    public static int startTick() {
        return startTick;
    }

    public static void setStartTick(int tick) {
        startTick = tick;
    }
}
