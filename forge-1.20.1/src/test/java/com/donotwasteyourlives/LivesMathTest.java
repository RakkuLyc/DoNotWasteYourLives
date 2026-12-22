package com.donotwasteyourlives;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.donotwasteyourlives.lives.LivesMath;
import org.junit.jupiter.api.Test;

/** Starting lives x cap: the excess is ignored, without failing. */
class LivesMathTest {
    @Test
    void startingAboveTheCapUsesTheCap() {
        assertEquals(5, LivesMath.effectiveStart(15, 5));
        assertEquals(15, LivesMath.effectiveStart(15, 15));
    }

    @Test
    void startingBelowTheCapIsKept() {
        assertEquals(5, LivesMath.effectiveStart(5, 15));
        assertEquals(1, LivesMath.effectiveStart(1, 15));
    }

    @Test
    void neverBelowOne() {
        assertEquals(1, LivesMath.effectiveStart(0, 5));
        assertEquals(1, LivesMath.effectiveStart(-3, 5));
    }
}
