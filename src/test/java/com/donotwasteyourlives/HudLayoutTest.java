package com.donotwasteyourlives;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.donotwasteyourlives.client.HudLayout;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

/** Position maths of the lives counter (without the game). */
class HudLayoutTest {
    private static final int W = 427;
    private static final int H = 240;
    private static final int EW = HudLayout.elementWidth(12, 1.0); // "x10" at scale 1 ~ 12 px
    private static final int EH = HudLayout.elementHeight(1.0);

    @Test
    void defaultIsExactlyTheOldTopLeftPosition() {
        assertEquals(6, HudLayout.pixelX(0, W, EW));
        assertEquals(6, HudLayout.pixelY(0, H, EH));
    }

    @Test
    void presetsLandOnTheScreenEdgesWithTheMargin() {
        assertEquals(W - 6 - EW, HudLayout.pixelX(1, W, EW));
        assertEquals(H - 6 - EH, HudLayout.pixelY(1, H, EH));
        assertEquals((W - EW) / 2, HudLayout.pixelX(0.5, W, EW), 1);
    }

    @Test
    void pixelToFractionToPixelRoundTrips() {
        for (int px = 6; px <= W - 6 - EW; px += 7) {
            assertEquals(px, HudLayout.pixelX(HudLayout.fractionX(px, W, EW), W, EW));
        }
    }

    @Test
    void outOfRangeValuesAreClamped() {
        assertEquals(0, HudLayout.fractionX(-50, W, EW));
        assertEquals(1, HudLayout.fractionX(5000, W, EW));
        assertEquals(6, HudLayout.pixelX(-3, W, EW));
        assertEquals(W - 6 - EW, HudLayout.pixelX(7, W, EW));
    }

    @Test
    void tinyScreenDoesNotDivideByZero() {
        assertEquals(0, HudLayout.fractionX(10, 20, 100));
        assertEquals(6, HudLayout.pixelX(1, 20, 100));
    }

    @Test
    void scaleOneIsTheOldSize() {
        assertEquals(46, EW); // heart 18 + gap 4 + 12 * 2
        assertEquals(18, EH);
    }

    @Test
    void sizeScalesTheWholeElementAndRoundsUp() {
        assertEquals(36, HudLayout.elementHeight(2.0));
        assertEquals(54, HudLayout.elementHeight(3.0));
        assertEquals(9, HudLayout.elementHeight(0.5));
        assertEquals(2 * EW, HudLayout.elementWidth(12, 2.0));
        assertEquals(HudLayout.elementWidth(13, 0.75), (int) Math.ceil((18 + 4 + 13 * 2) * 0.75));
        assertEquals(14, HudLayout.elementHeight(0.75)); // 13.5 rounds up so the frame is never smaller than the drawing
    }

    @Test
    void biggestCounterStillFitsOnEveryEdgeOfASmallScreen() {
        int w = 427, h = 240; // 854x480 at GUI scale 2, the smallest window the screens are tested at
        int ew = HudLayout.elementWidth(17, HudConfig.MAX_SCALE), eh = HudLayout.elementHeight(HudConfig.MAX_SCALE); // "x15" ~ 17 px
        assertEquals(6, HudLayout.pixelX(0, w, ew));
        assertEquals(w - 6, HudLayout.pixelX(1, w, ew) + ew);
        assertEquals(h - 6, HudLayout.pixelY(1, h, eh) + eh);
        for (double f = 0; f <= 1; f += 0.125) {
            assertTrue(HudLayout.pixelX(f, w, ew) >= 6 && HudLayout.pixelX(f, w, ew) + ew <= w - 6);
            assertTrue(HudLayout.pixelY(f, h, eh) >= 6 && HudLayout.pixelY(f, h, eh) + eh <= h - 6);
        }
    }

    @Test
    void positionFractionsSurviveAChangeOfSize() {
        // the same fraction means the same relative place whatever the size, so a bigger counter never moves off the screen
        for (double scale : new double[] {0.5, 1, 1.25, 2, 3}) {
            int ew = HudLayout.elementWidth(12, scale);
            for (int px = 6; px <= W - 6 - ew; px += 11) {
                assertEquals(px, HudLayout.pixelX(HudLayout.fractionX(px, W, ew), W, ew));
            }
        }
    }

    @Test
    void everyHudTextExistsInTheLanguageFile() throws Exception {
        JsonObject json = new Gson().fromJson(new InputStreamReader(
            HudLayoutTest.class.getResourceAsStream("/assets/" + DoNotWasteYourLives.MOD_ID + "/lang/en_us.json"), StandardCharsets.UTF_8), JsonObject.class);
        for (String key : new String[] {"key.categories.donotwasteyourlives", "key.donotwasteyourlives.edit_hud", "screen.donotwasteyourlives.hud.title",
            "screen.donotwasteyourlives.hud.hint", "screen.donotwasteyourlives.hud.done"}) {
            assertTrue(json.has(key), "missing " + key);
        }
        for (String name : new String[] {"size", "small", "large", "size.slider.tooltip", "size.field.tooltip", "size.error",
            "opacity", "faint", "solid", "opacity.slider.tooltip", "opacity.field.tooltip", "opacity.error"}) {
            assertTrue(json.has("screen.donotwasteyourlives.config.hud." + name), "missing config text " + name);
        }
        for (String name : new String[] {"top_left", "top", "top_right", "left", "reset", "right", "bottom_left", "bottom", "bottom_right"}) {
            assertTrue(json.has("screen.donotwasteyourlives.hud." + name), "missing button " + name);
        }
    }

    @Test
    void lastLifePulseKeepsPulsingInAnOldWorld() {
        for (long start : new long[] {0, 1_000_000, 100_000_000}) { // up to thousands of hours of world time
            float low = 2;
            float high = -1;
            for (long time = start; time < start + 22; time++) { // one full pulse takes about 21 ticks
                float pulse = HudLayout.lastLifePulse(time);
                low = Math.min(low, pulse);
                high = Math.max(high, pulse);
            }
            assertTrue(low >= 0.29f && high <= 1.01f, "from " + start + ": " + low + " to " + high);
            assertTrue(high - low > 0.6f, "the pulse froze from tick " + start + ": " + low + " to " + high);
        }
    }
}
