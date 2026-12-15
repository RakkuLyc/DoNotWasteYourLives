package com.donotwasteyourlives.client;

/**
  * Last lives value received from the server. It only holds numbers (nothing from Minecraft),
  * so it is also safe to load on the dedicated server.
 */
public final class ClientLivesState {
    private static final int UNKNOWN = -1;

    private static int lives = UNKNOWN;
    private static int max = UNKNOWN;

    private ClientLivesState() {}

    public static void update(int newLives, int newMax) {
        if (newLives > lives) {
            // Gained a life (heart): the previous death phrase must not stay drawn under the "Nice.".
            ClientDeathLine.clear();
        }
        lives = newLives;
        max = newMax;
    }

    /** Forgets the value (on leaving the world), so the number of the previous world is not shown. */
    public static void reset() {
        lives = UNKNOWN;
        max = UNKNOWN;
    }

    /** Maximum lives reported by the server (0 while still unknown). */
    public static int max() {
        return Math.max(max, 0);
    }

    public static boolean isKnown() {
        return lives != UNKNOWN;
    }

    public static int lives() {
        return lives;
    }

    public static boolean isFull() {
        return lives >= max;
    }
}
