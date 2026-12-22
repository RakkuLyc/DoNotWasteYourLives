package com.donotwasteyourlives.client.config;

import com.donotwasteyourlives.worldgen.RaritySimulator;
import com.mojang.blaze3d.platform.NativeImage;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;

/**
 * The top-down preview map: illustrative terrain (fixed demo seed, drawn once per zoom/size into a texture), a grid, a scale bar,
 * a legend and the simulated lab/bunker spots. The spots are computed on a background thread, so dragging a slider never freezes
 * the screen; until a new result arrives the last one stays on screen. Centre is always block 0,0.
 */
public final class RarityMap {
    /** Fixed seed of the preview (positions and terrain). Never a real world's seed. */
    public static final long DEMO_SEED = 20261214L;
    /** Side of the visible area (shorter side of the map), in blocks, for each zoom step. Index 2 = 8,192 (the default). */
    public static final int[] VIEW_SIZES = {2048, 4096, 8192, 16384, 32768, 65536};
    public static final int DEFAULT_ZOOM = 2;
    /** Spots closer than this many pixels are drawn as one grouped marker. */
    private static final int CELL = 6;

    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "DNWYL rarity preview");
        t.setDaemon(true);
        return t;
    });

    /** Markers ready to draw, in map pixels: x, y, count (count > 1 = grouped). */
    public record Markers(int[] labs, int[] dropped, int[] bunkers) {}

    /** What one computation was asked for. */
    public record Request(int labBlocks, int bunkerBlocks, int width, int height, double blocksPerPixel) {}

    public record Snapshot(Request request, RaritySimulator.Result result, Markers markers) {}

    private volatile Snapshot latest;
    private Request pending;
    private int generation;

    private DynamicTexture texture;
    private ResourceLocation textureId;
    private int texW, texH, texSide, texSideH;
    private double texBpp;
    private static final int MAX_TEXTURE = 320;

    public static double blocksPerPixel(int zoom, int width, int height) {
        return (double) VIEW_SIZES[zoom] / Math.max(1, Math.min(width, height));
    }

    /** Asks for the spots of these settings (does nothing if they are already computed or being computed). */
    public void request(Request r) {
        if (r.equals(pending)) {
            return;
        }
        pending = r;
        int gen = ++generation;
        WORKER.execute(() -> {
            if (gen != generation) {
                return; // a newer request is already waiting: skip this one
            }
            Snapshot s = compute(r);
            if (gen == generation || latest == null) {
                latest = s;
            }
        });
    }

    public Snapshot latest() {
        return latest;
    }

    /** Runs the simulation for the visible rectangle and groups the spots into markers. Public for the client smoke test. */
    public static Snapshot compute(Request r) {
        double halfW = r.width() * r.blocksPerPixel() / 2;
        double halfH = r.height() * r.blocksPerPixel() / 2;
        int minX = Math.floorDiv((int) Math.floor(-halfW), 16), maxX = Math.floorDiv((int) Math.ceil(halfW) - 1, 16);
        int minZ = Math.floorDiv((int) Math.floor(-halfH), 16), maxZ = Math.floorDiv((int) Math.ceil(halfH) - 1, 16);
        RaritySimulator.Result res = RaritySimulator.simulate(DEMO_SEED, r.labBlocks(), r.bunkerBlocks(), minX, minZ, maxX, maxZ);
        Markers m = new Markers(group(res.labs(), r), group(res.droppedLabs(), r), group(res.bunkers(), r));
        return new Snapshot(r, res, m);
    }

    private static int[] group(int[] chunks, Request r) {
        Map<Integer, int[]> cells = new HashMap<>();
        List<int[]> order = new ArrayList<>();
        for (int i = 0; i < chunks.length; i += 2) {
            int px = (int) Math.floor(r.width() / 2.0 + (chunks[i] * 16 + 8) / r.blocksPerPixel());
            int py = (int) Math.floor(r.height() / 2.0 + (chunks[i + 1] * 16 + 8) / r.blocksPerPixel());
            if (px < 0 || py < 0 || px >= r.width() || py >= r.height()) {
                continue;
            }
            int key = (px / CELL) * 4096 + py / CELL;
            int[] cell = cells.get(key);
            if (cell == null) {
                cell = new int[] {px, py, 0};
                cells.put(key, cell);
                order.add(cell);
            }
            cell[2]++;
        }
        int[] out = new int[order.size() * 3];
        for (int i = 0; i < order.size(); i++) {
            System.arraycopy(order.get(i), 0, out, i * 3, 3);
        }
        return out;
    }

    // ---- terrain ----

    private void ensureTerrain(int w, int h, double bpp) {
        if (texture != null && w == texW && h == texH && bpp == texBpp) {
            return;
        }
        release();
        long start = System.nanoTime();
        // At most MAX_TEXTURE texels per side, drawn enlarged: keeps the redraw cheap on big maps (1014 px at GUI scale 1 took ~120 ms).
        int tw = Math.min(w, MAX_TEXTURE), th = Math.min(h, MAX_TEXTURE);
        double tbpp = bpp * w / tw;
        NativeImage img = new NativeImage(tw, th, false);
        RandomSource random = RandomSource.create(DEMO_SEED);
        SimplexNoise height = new SimplexNoise(random);
        SimplexNoise detail = new SimplexNoise(random);
        SimplexNoise moisture = new SimplexNoise(random);
        for (int py = 0; py < th; py++) {
            for (int px = 0; px < tw; px++) {
                double bx = (px - tw / 2.0) * tbpp;
                double bz = (py - th / 2.0) * tbpp;
                double e = 0.62 * height.getValue(bx / 3200, bz / 3200) + 0.28 * detail.getValue(bx / 900, bz / 900)
                    + 0.10 * detail.getValue(bx / 230 + 50, bz / 230);
                double m = moisture.getValue(bx / 1400, bz / 1400) + 0.25 * detail.getValue(bx / 300 - 70, bz / 300);
                img.setPixelRGBA(px, py, abgr(terrainColor(e, m, ((px ^ py) & 1) == 0)));
            }
        }
        texture = new DynamicTexture(img);
        textureId = Minecraft.getInstance().getTextureManager().register("donotwasteyourlives_rarity_map", texture);
        texW = w;
        texH = h;
        texBpp = bpp;
        texSide = tw;
        texSideH = th;
        lastTerrainNanos = System.nanoTime() - start;
    }

    /** How long the last terrain drawing took (render thread), for the smoke test. */
    public long lastTerrainNanos;

    /** Soft tones: water, sand, plains, forest, hills, mountains, snow. A light checker gives the pixel look. */
    private static int terrainColor(double e, double m, boolean even) {
        int c;
        if (e < -0.32) {
            c = 0x3F6684;
        } else if (e < -0.12) {
            c = 0x5A84A2;
        } else if (e < -0.07) {
            c = 0xC9BC8C;
        } else if (e < 0.32) {
            c = m > 0.15 ? 0x5C8448 : m > -0.25 ? 0x7FA15A : 0x9DAF6A;
        } else if (e < 0.48) {
            c = 0x87897A;
        } else if (e < 0.62) {
            c = 0xA4A49C;
        } else {
            c = 0xE2E5E8;
        }
        return even ? c : shade(c, 0.94);
    }

    private static int shade(int rgb, double f) {
        int r = (int) (((rgb >> 16) & 255) * f), g = (int) (((rgb >> 8) & 255) * f), b = (int) ((rgb & 255) * f);
        return r << 16 | g << 8 | b;
    }

    private static int abgr(int rgb) {
        return 0xFF000000 | (rgb & 255) << 16 | (rgb & 0xFF00) | (rgb >> 16 & 255);
    }

    public void release() {
        if (textureId != null) {
            Minecraft.getInstance().getTextureManager().release(textureId);
        }
        texture = null;
        textureId = null;
    }

    // ---- drawing ----

    /**
     * Draws the whole map at x, y (size w x h). Returns the tooltip lines for the mouse position (empty if none).
     */
    public List<Component> render(GuiGraphics g, Font font, int x, int y, int w, int h, int zoom, boolean showLabs, boolean showBunkers,
                                  int mouseX, int mouseY) {
        double bpp = blocksPerPixel(zoom, w, h);
        ensureTerrain(w, h, bpp);
        g.blit(textureId, x, y, w, h, 0f, 0f, texSide, texSideH, texSide, texSideH);
        drawGrid(g, x, y, w, h, bpp);

        List<Component> tooltip = new ArrayList<>();
        Snapshot s = latest;
        boolean usable = s != null && s.request().width() == w && s.request().height() == h && s.request().blocksPerPixel() == bpp;
        if (usable) {
            g.enableScissor(x, y, x + w, y + h);
            if (showLabs) {
                drawMarkers(g, x, y, s.markers().dropped(), Kind.DROPPED);
                drawMarkers(g, x, y, s.markers().labs(), Kind.LAB);
            }
            if (showBunkers) {
                drawMarkers(g, x, y, s.markers().bunkers(), Kind.BUNKER);
            }
            g.disableScissor();
            hover(tooltip, s, x, y, bpp, w, h, showLabs, showBunkers, mouseX, mouseY);
        } else {
            g.drawString(font, Component.translatable(ConfigPage.K + "map.computing"), x + 6, y + h - 22, 0xFFFFFFFF, true);
        }
        drawScale(g, font, x, y, w, h, bpp);
        drawBadge(g, font, x, y, w);
        return tooltip;
    }

    public enum Kind { LAB, BUNKER, DROPPED }

    private static void drawMarkers(GuiGraphics g, int x, int y, int[] m, Kind kind) {
        for (int i = 0; i < m.length; i += 3) {
            marker(g, x + m[i], y + m[i + 1], kind, m[i + 2] > 1);
        }
    }

    /** Lab = red square with a light centre dot; bunker = green square with a dark hollow centre; dropped lab = red outline only. Grouped = bigger, white rim. */
    public static void marker(GuiGraphics g, int cx, int cy, Kind kind, boolean grouped) {
        int r = grouped ? 3 : 2;
        switch (kind) {
            case DROPPED -> {
                int c = 0xC0D04040;
                g.fill(cx - 2, cy - 2, cx + 3, cy - 1, c);
                g.fill(cx - 2, cy + 2, cx + 3, cy + 3, c);
                g.fill(cx - 2, cy - 1, cx - 1, cy + 2, c);
                g.fill(cx + 2, cy - 1, cx + 3, cy + 2, c);
            }
            case LAB -> {
                g.fill(cx - r - 1, cy - r - 1, cx + r + 2, cy + r + 2, grouped ? 0xFFFFF0F0 : 0xFF2A0707);
                g.fill(cx - r, cy - r, cx + r + 1, cy + r + 1, 0xFFD2342C);
                g.fill(cx, cy, cx + 1, cy + 1, 0xFFFFD9D6);
            }
            case BUNKER -> {
                g.fill(cx - r - 1, cy - r - 1, cx + r + 2, cy + r + 2, grouped ? 0xFFF0FFF0 : 0xFF07240C);
                g.fill(cx - r, cy - r, cx + r + 1, cy + r + 1, 0xFF3DBE52);
                g.fill(cx - 1, cy - 1, cx + 2, cy + 2, 0xFF07240C);
                g.fill(cx, cy, cx + 1, cy + 1, 0xFF3DBE52);
            }
        }
    }

    private static void hover(List<Component> out, Snapshot s, int x, int y, double bpp, int w, int h, boolean labs, boolean bunkers,
                              int mx, int my) {
        if (mx < x || my < y || mx >= x + w || my >= y + h) {
            return;
        }
        int[][] layers = {bunkers ? s.markers().bunkers() : new int[0], labs ? s.markers().labs() : new int[0], labs ? s.markers().dropped() : new int[0]};
        String[] keys = {"bunker", "lab", "dropped"};
        for (int l = 0; l < layers.length; l++) {
            int[] m = layers[l];
            for (int i = 0; i < m.length; i += 3) {
                if (Math.abs(x + m[i] - mx) <= 3 && Math.abs(y + m[i + 1] - my) <= 3) {
                    int bx = (int) Math.round((m[i] - w / 2.0) * bpp), bz = (int) Math.round((m[i + 1] - h / 2.0) * bpp);
                    if (m[i + 2] > 1) {
                        out.add(Component.translatable(ConfigPage.K + "map.grouped." + keys[l], m[i + 2]));
                        out.add(Component.translatable(ConfigPage.K + "map.grouped_hint").withStyle(style -> style.withColor(PanelStyle.TEXT_DIM)));
                    } else {
                        out.add(Component.translatable(ConfigPage.K + "map.spot." + keys[l], fmt(bx), fmt(bz)));
                    }
                    return;
                }
            }
        }
    }

    private static void drawGrid(GuiGraphics g, int x, int y, int w, int h, double bpp) {
        int step = niceStep(Math.min(w, h) * bpp / 6);
        double stepPx = step / bpp;
        if (stepPx < 6) {
            return;
        }
        double cx = x + w / 2.0, cy = y + h / 2.0;
        for (int k = (int) Math.floor(-w / 2.0 / stepPx); k * stepPx <= w / 2.0; k++) {
            int px = (int) Math.round(cx + k * stepPx);
            if (px >= x && px < x + w) {
                g.fill(px, y, px + 1, y + h, k == 0 ? 0x40FFFFFF : 0x22FFFFFF);
            }
        }
        for (int k = (int) Math.floor(-h / 2.0 / stepPx); k * stepPx <= h / 2.0; k++) {
            int py = (int) Math.round(cy + k * stepPx);
            if (py >= y && py < y + h) {
                g.fill(x, py, x + w, py + 1, k == 0 ? 0x40FFFFFF : 0x22FFFFFF);
            }
        }
    }

    /** Largest of 256, 512, 1024... blocks that is not above the target. */
    static int niceStep(double target) {
        int step = 256;
        while (step * 2 <= target) {
            step *= 2;
        }
        return step;
    }

    private static void drawScale(GuiGraphics g, Font font, int x, int y, int w, int h, double bpp) {
        int blocks = niceStep(w * bpp / 4);
        int len = (int) Math.round(blocks / bpp);
        int sx = x + 6, sy = y + h - 8;
        Component text = Component.translatable(ConfigPage.K + "map.scale", fmt(blocks));
        g.fill(sx - 2, sy - 12, sx + Math.max(len, font.width(text)) + 4, sy + 4, 0xA0101012);
        g.fill(sx, sy, sx + len, sy + 2, 0xFFF0F0F0);
        g.fill(sx, sy - 3, sx + 1, sy + 2, 0xFFF0F0F0);
        g.fill(sx + len - 1, sy - 3, sx + len, sy + 2, 0xFFF0F0F0);
        g.drawString(font, text, sx, sy - 11, 0xFFF0F0F0, false);
    }

    private static void drawBadge(GuiGraphics g, Font font, int x, int y, int w) {
        Component label = Component.translatable(ConfigPage.K + "map.simulation");
        int tw = font.width(label);
        int bx = x + w - tw - 10;
        g.fill(bx, y + 4, x + w - 4, y + 16, 0xD0400C0C);
        g.fill(bx, y + 4, x + w - 4, y + 5, PanelStyle.RED_BRIGHT);
        g.drawString(font, label, bx + 3, y + 6, 0xFFFFE6E0, false);
    }

    public static String fmt(long v) {
        return String.format(Locale.ROOT, "%,d", v);
    }
}
