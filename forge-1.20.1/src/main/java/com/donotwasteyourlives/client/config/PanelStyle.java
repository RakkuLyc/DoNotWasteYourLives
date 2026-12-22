package com.donotwasteyourlives.client.config;

import net.minecraft.client.gui.GuiGraphics;

/** Look of the config screen: a control panel left in the abandoned lab (graphite, worn metal edges, dark red details). */
public final class PanelStyle {
    static void place(net.minecraft.client.gui.components.AbstractWidget widget, int width, int height, int x, int y) {
        widget.setWidth(width);
        widget.setHeight(height);
        widget.setPosition(x, y);
    }
    public static final int BACKGROUND = 0xFF17181A;
    public static final int PANEL = 0xFF222427;
    public static final int PANEL_DARK = 0xFF1B1C1F;
    public static final int METAL_LIGHT = 0xFF7D828A;
    public static final int METAL_DARK = 0xFF34373C;
    public static final int OUTLINE = 0xFF0B0C0D;
    public static final int RED = 0xFF7A1717;
    public static final int RED_BRIGHT = 0xFFB02525;
    public static final int TEXT = 0xFFE2E2DC;
    public static final int TEXT_DIM = 0xFF9EA1A6;
    public static final int TEXT_ERROR = 0xFFFF6B5E;
    public static final int TEXT_OK = 0xFF8FD18A;

    private PanelStyle() {}

    /** A metal plate: dark outline, light top-left and dark bottom-right bevel, four rivets and a few worn pixels on the edges. */
    public static void plate(GuiGraphics g, int x, int y, int w, int h, int fill) {
        g.fill(x, y, x + w, y + h, OUTLINE);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, METAL_DARK);
        g.fill(x + 1, y + 1, x + w - 1, y + 2, METAL_LIGHT);
        g.fill(x + 1, y + 1, x + 2, y + h - 1, METAL_LIGHT);
        g.fill(x + 2, y + 2, x + w - 2, y + h - 2, fill);
        if (w > 12 && h > 12) {
            rivet(g, x + 3, y + 3);
            rivet(g, x + w - 5, y + 3);
            rivet(g, x + 3, y + h - 5);
            rivet(g, x + w - 5, y + h - 5);
        }
        // Wear: a few fixed darker pixels on the top and bottom edges (same spots every frame, from the size).
        int seed = w * 31 + h * 17;
        for (int i = 0; i < w / 24; i++) {
            seed = seed * 1103515245 + 12345;
            int px = x + 6 + Math.floorMod(seed >> 8, Math.max(1, w - 12));
            g.fill(px, y + 1, px + 1 + (i & 1), y + 2, METAL_DARK);
            g.fill(px, y + h - 2, px + 1, y + h - 1, 0xFF4A4E54);
        }
    }

    private static void rivet(GuiGraphics g, int x, int y) {
        g.fill(x, y, x + 2, y + 2, 0xFF5C6066);
        g.fill(x, y, x + 1, y + 1, 0xFFA9AEB5);
    }

    /** A recessed area (the map window, a text strip). */
    public static void inset(GuiGraphics g, int x, int y, int w, int h, int fill) {
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, METAL_LIGHT);
        g.fill(x - 1, y - 1, x + w, y + h, OUTLINE);
        g.fill(x, y, x + w, y + h, fill);
    }

    /** Status light; pulses slowly when {@code on}. */
    public static void led(GuiGraphics g, int x, int y, boolean on, long millis) {
        int c;
        if (on) {
            double t = 0.5 + 0.5 * Math.sin(millis / 450.0);
            int r = 0x90 + (int) (0x5F * t);
            c = 0xFF000000 | r << 16 | 0x1A << 8 | 0x1A;
        } else {
            c = 0xFF3A1010;
        }
        g.fill(x - 1, y - 1, x + 5, y + 5, OUTLINE);
        g.fill(x, y, x + 4, y + 4, c);
        g.fill(x, y, x + 1, y + 1, 0x80FFFFFF);
    }
}
