package com.donotwasteyourlives.lives;

/** Lives maths with nothing from the game (testable in JUnit). */
public final class LivesMath {
    private LivesMath() {}

    /** Lives a new player is born with: the requested value, but never above the cap (the game ignores the excess instead of failing). */
    public static int effectiveStart(int starting, int cap) {
        return Math.max(1, Math.min(starting, cap));
    }
}
