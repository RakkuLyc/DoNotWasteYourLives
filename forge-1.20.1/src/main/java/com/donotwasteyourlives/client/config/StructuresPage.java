package com.donotwasteyourlives.client.config;

import com.donotwasteyourlives.LivesConfig;
import com.donotwasteyourlives.worldgen.RarityPreset;
import com.donotwasteyourlives.worldgen.SpacingScale;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Checkbox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/**
 * Structures: the rarity simulator. Wide screens: a square map on the left using the whole height and the controls in a column on the
 * right (the column scrolls). Narrow or tall screens: the map on top, the controls below, everything scrolling together.
 */
public final class StructuresPage extends ConfigPage {
    private static final int COL_MIN = 190;
    private static final int LEGEND = 12;
    private static final int INFO = 34;
    private static final int MIN_MAP = 96;
    private static final int GAP = 4;
    private static final int HEAD = 12;

    private final RarityMap map = new RarityMap();
    private int savedLab = LivesConfig.labSpacingBlocks(), savedBunker = LivesConfig.bunkerSpacingBlocks();
    private final ValueControl lab, bunker;
    private int zoom = RarityMap.DEFAULT_ZOOM;
    private boolean showLabs = true, showBunkers = true;

    private boolean sideMode;
    private int mapX, mapY, mapSize, colX, colW, colTop;
    private Button zoomIn, zoomOut;
    private Checkbox labToggle, bunkerToggle;
    private List<FormattedCharSequence> notes = List.of();

    /** The preset the two values match, or null (custom values). Not stored anywhere: it only follows the values (see {@link #changed}). */
    private RarityPreset selected;
    private String valuesKey;
    private final List<Button> presetButtons = new ArrayList<>();
    private int presetTop, manualTop, controlsTop;

    public StructuresPage(ConfigScreen screen) {
        super(screen);
        lab = control("lab", savedLab);
        bunker = control("bunker", savedBunker);
        selected = RarityPreset.match(savedLab, savedBunker);
        valuesKey = key();
    }

    private String key() {
        return isValid() + ":" + pendingLab() + ":" + pendingBunker();
    }

    /**
     * Any edit of the manual controls highlights the preset with exactly those values, or none. A re-created widget that writes the
     * same text again changes nothing.
     */
    @Override
    protected void changed() {
        String now = key();
        if (!now.equals(valuesKey)) {
            valuesKey = now;
            selected = isValid() ? RarityPreset.match(pendingLab(), pendingBunker()) : null;
        }
        super.changed();
    }

    /** What a click on a preset does: both values at once (the manual controls follow and stay editable). */
    public void choose(RarityPreset preset) {
        lab.set(preset.lab());
        bunker.set(preset.bunker());
        selected = preset;
        valuesKey = key();
        layout();
    }

    /** The preset the values match, or null for custom values. */
    public RarityPreset selectedPreset() {
        return selected;
    }

    public Button presetButton(RarityPreset p) {
        return presetButtons.get(p.ordinal());
    }

    private ValueControl control(String key, int initial) {
        return new ValueControl(Component.translatable(K + key), Component.translatable(K + "frequent"), Component.translatable(K + "rare"),
            v -> SpacingScale.toSlider((int) v), p -> SpacingScale.fromSlider(p),
            t -> {
                int v = SpacingScale.parse(t);
                return v > 0 ? (double) v : null;
            },
            v -> Integer.toString((int) v), v -> Component.translatable(K + "blocks", RarityMap.fmt((long) v)),
            t -> t.chars().allMatch(Character::isDigit), Component.translatable(K + "slider.tooltip"), Component.translatable(K + "field.tooltip"),
            initial, this::changed);
    }

    @Override
    public String id() {
        return "structures";
    }

    @Override
    public boolean serverSide() {
        return true;
    }

    public ValueControl lab() {
        return lab;
    }

    public ValueControl bunker() {
        return bunker;
    }

    public int pendingLab() {
        return (int) lab.value();
    }

    public int pendingBunker() {
        return (int) bunker.value();
    }

    public RarityMap map() {
        return map;
    }

    public int mapSize() {
        return mapSize;
    }

    public int zoom() {
        return zoom;
    }

    public void setZoom(int z) {
        zoom = Math.max(0, Math.min(RarityMap.VIEW_SIZES.length - 1, z));
        if (zoomIn != null) {
            zoomIn.active = zoom > 0;
            zoomOut.active = zoom < RarityMap.VIEW_SIZES.length - 1;
        }
    }

    public void setLayers(boolean labs, boolean bunkers) {
        if (labToggle.selected() != labs) {
            labToggle.onPress();
        }
        if (bunkerToggle.selected() != bunkers) {
            bunkerToggle.onPress();
        }
    }

    // ---------------------------------------------------------------- state

    @Override
    public boolean hasChanges() {
        return !isValid() || pendingLab() != savedLab || pendingBunker() != savedBunker;
    }

    @Override
    public boolean isValid() {
        return lab.valid() && bunker.valid();
    }

    @Override
    public boolean isDefault() {
        return isValid() && pendingLab() == LivesConfig.DEFAULT_LAB_SPACING && pendingBunker() == LivesConfig.DEFAULT_BUNKER_SPACING;
    }

    @Override
    public void restoreDefaults() {
        lab.set(LivesConfig.DEFAULT_LAB_SPACING);
        bunker.set(LivesConfig.DEFAULT_BUNKER_SPACING);
    }

    @Override
    public boolean apply() {
        if (pendingLab() == savedLab && pendingBunker() == savedBunker) return false;
        LivesConfig.Spacing current = LivesConfig.spacing();
        LivesConfig.setSpacing(pendingLab() == savedLab ? current.lab() : pendingLab(),
            pendingBunker() == savedBunker ? current.bunker() : pendingBunker());
        return true;
    }

    @Override
    public void markSaved() {
        savedLab = pendingLab();
        savedBunker = pendingBunker();
    }

    // ---------------------------------------------------------------- widgets and layout

    @Override
    protected void createWidgets() {
        presetButtons.clear();
        for (RarityPreset p : RarityPreset.values()) {
            presetButtons.add(add(Button.builder(presetName(p), b -> choose(p)).size(60, 20)
                .tooltip(Tooltip.create(Component.translatable(K + "preset.tooltip", RarityMap.fmt(p.lab()), RarityMap.fmt(p.bunker())))).build()));
        }
        labToggle = add(new Checkbox(0, 0, 24 + font.width(Component.translatable(K + "layer.labs")), 20, Component.translatable(K + "layer.labs"), showLabs) {
            @Override public void onPress() { super.onPress(); showLabs = selected(); }
        });
        bunkerToggle = add(new Checkbox(0, 0, 24 + font.width(Component.translatable(K + "layer.bunkers")), 20, Component.translatable(K + "layer.bunkers"), showBunkers) {
            @Override public void onPress() { super.onPress(); showBunkers = selected(); }
        });
        for (Checkbox box : List.of(labToggle, bunkerToggle)) box.setTooltip(Tooltip.create(Component.translatable(K + "layer.tooltip")));
        zoomIn = add(Button.builder(Component.literal("+"), b -> setZoom(zoom - 1)).size(20, 20)
            .tooltip(Tooltip.create(Component.translatable(K + "zoom.in"))).build());
        zoomOut = add(Button.builder(Component.literal("-"), b -> setZoom(zoom + 1)).size(20, 20)
            .tooltip(Tooltip.create(Component.translatable(K + "zoom.out"))).build());
        addAll(lab.createWidgets(font));
        addAll(bunker.createWidgets(font));
        setZoom(zoom);
    }

    @Override
    protected void layout() {
        int side = Math.min(h, w - 8 - COL_MIN);
        sideMode = side >= 140;
        if (sideMode) {
            mapSize = side;
            colX = x + mapSize + 10;
            colW = w - mapSize - 10;
        } else {
            mapSize = Math.min(w, Math.max(MIN_MAP, h - 70));
            colX = x;
            colW = w;
        }
        notes = font.split(Component.translatable(K + "notes"), colW);
        boolean oneRow = neededWidth() + 2 * GAP <= colW;
        int rows = oneRow ? 1 : 2;
        int buttonsH = rows * 20 + (rows - 1) * GAP;
        int presetH = HEAD + buttonsH + 8;
        int colH = 20 + LEGEND + 24 + INFO + presetH + HEAD + ValueControl.HEIGHT * 2 + notes.size() * 10;
        maxScroll = Math.max(0, sideMode ? colH - h : mapSize + 8 + colH - h);
        clampScroll();
        if (sideMode) {
            mapX = x;
            mapY = y + (h - mapSize) / 2;
            colTop = y - scroll;
        } else {
            mapX = x + (w - mapSize) / 2;
            mapY = y - scroll;
            colTop = mapY + mapSize + 8;
        }
        int cy = colTop;
        labToggle.setPosition(colX, cy);
        bunkerToggle.setPosition(colX + labToggle.getWidth() + 16, cy);
        cy += 20 + LEGEND;
        zoomIn.setPosition(colX, cy);
        zoomOut.setPosition(colX + 24, cy);
        cy += 24 + INFO;
        presetTop = cy;
        placePresetButtons(oneRow, cy + HEAD);
        cy += presetH;
        manualTop = cy;
        controlsTop = cy + HEAD;
        lab.place(colX, controlsTop, colW);
        bunker.place(colX, controlsTop + ValueControl.HEIGHT, colW);
        updateVisibility();
    }

    private static Component presetName(RarityPreset p) {
        Component name = Component.translatable(K + "preset." + p.id());
        return p.isDefault() ? Component.translatable(K + "preset.default", name) : name;
    }

    /**
     * One row when the three names fit (each button as wide as its name plus an equal share of the spare room); otherwise two rows: the first
     * two buttons share the first row and the last one takes the whole second row.
     */
    private void placePresetButtons(boolean oneRow, int top) {
        int n = presetButtons.size();
        if (oneRow) {
            int spare = (colW - 2 * GAP - neededWidth()) / n;
            int bx = colX;
            for (int i = 0; i < n; i++) {
                int bw = nameWidth(RarityPreset.values()[i]) + spare;
                if (i == n - 1) {
                    bw = colX + colW - bx;
                }
                PanelStyle.place(presetButtons.get(i), bw, 20, bx, top);
                bx += bw + GAP;
            }
            return;
        }
        int half = (colW - GAP) / 2;
        for (int i = 0; i < n; i++) {
            boolean full = i == n - 1 && n % 2 == 1;
            PanelStyle.place(presetButtons.get(i), full ? colW : half, 20, full || i % 2 == 0 ? colX : colX + half + GAP, top + (i / 2) * (20 + GAP));
        }
    }

    private int nameWidth(RarityPreset p) {
        return font.width(presetName(p)) + 10;
    }

    /** Width the three names need side by side (a button is its name plus 10 px of padding). */
    private int neededWidth() {
        int sum = 0;
        for (RarityPreset p : RarityPreset.values()) {
            sum += nameWidth(p);
        }
        return sum;
    }

    @Override
    public void removed() {
        map.release();
    }

    // ---------------------------------------------------------------- input

    private boolean overMap(double mx, double my) {
        return mx >= mapX && mx < mapX + mapSize && my >= Math.max(mapY, y) && my < Math.min(mapY + mapSize, y + h);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sy) {
        if (overMap(mx, my)) {
            setZoom(zoom + (sy > 0 ? -1 : 1));
            return true;
        }
        if (maxScroll > 0 && mx >= (sideMode ? colX - 4 : x - 4) && my >= y && my < y + h) {
            scroll = Math.max(0, Math.min(maxScroll, scroll - (int) Math.round(sy * 14)));
            layout();
            return true;
        }
        return false;
    }

    // ---------------------------------------------------------------- drawing

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        boolean inArea = mouseY >= y && mouseY < y + h;
        double bpp = RarityMap.blocksPerPixel(zoom, mapSize, mapSize);
        map.request(new RarityMap.Request(pendingLab(), pendingBunker(), mapSize, mapSize, bpp));
        if (!sideMode) {
            g.enableScissor(x - 2, y - 2, x + w + 2, y + h);
        }
        PanelStyle.inset(g, mapX, mapY, mapSize, mapSize, 0xFF101112);
        List<Component> tooltip = map.render(g, font, mapX, mapY, mapSize, mapSize, zoom, showLabs, showBunkers, inArea ? mouseX : -1, mouseY);
        if (sideMode) {
            g.enableScissor(colX - 2, y - 2, colX + colW + 2, y + h);
        }
        drawColumn(g, bpp);
        renderWidgets(g, mouseX, mouseY, partialTick);
        highlightChoice(g);
        g.disableScissor();
        drawScrollbar(g, y, y + h);
        if (!tooltip.isEmpty()) {
            g.renderComponentTooltip(font, tooltip, mouseX, mouseY);
        }
    }

    /** The chosen button gets a red tint and frame (a vanilla button has no "selected" look; a greyed one would look unavailable). */
    private void highlightChoice(GuiGraphics g) {
        if (selected == null) {
            return;
        }
        Button chosen = presetButtons.get(selected.ordinal());
        if (chosen.visible) {
            g.fill(chosen.getX(), chosen.getY(), chosen.getX() + chosen.getWidth(), chosen.getY() + chosen.getHeight(), 0x38B02525);
            g.renderOutline(chosen.getX() - 1, chosen.getY() - 1, chosen.getWidth() + 2, chosen.getHeight() + 2, PanelStyle.RED_BRIGHT);
        }
    }

    private void drawColumn(GuiGraphics g, double bpp) {
        RarityMap.marker(g, labToggle.getX() + labToggle.getWidth() + 5, labToggle.getY() + 8, RarityMap.Kind.LAB, false);
        RarityMap.marker(g, bunkerToggle.getX() + bunkerToggle.getWidth() + 5, bunkerToggle.getY() + 8, RarityMap.Kind.BUNKER, false);
        int cy = colTop + 22;
        RarityMap.marker(g, colX + 3, cy + 4, RarityMap.Kind.LAB, true);
        g.drawString(font, Component.translatable(K + "legend.grouped"), colX + 12, cy, PanelStyle.TEXT_DIM, false);
        cy = colTop + 20 + LEGEND;
        g.drawString(font, Component.translatable(K + "zoom.view", RarityMap.fmt(RarityMap.VIEW_SIZES[zoom])), colX + 50, cy + 6, PanelStyle.TEXT, false);
        cy += 24;
        long side = Math.round(mapSize * bpp);
        g.drawString(font, Component.translatable(K + "info.area", RarityMap.fmt(side), RarityMap.fmt(side)), colX, cy, PanelStyle.TEXT, false);
        RarityMap.Snapshot s = map.latest();
        if (s != null) {
            var r = s.result();
            int ly = cy + 10;
            for (FormattedCharSequence line : font.split(Component.translatable(K + "info.counts", RarityMap.fmt(r.labCount()),
                RarityMap.fmt(r.bunkerCount())), colW)) {
                if (ly < cy + INFO - 4) {
                    g.drawString(font, line, colX, ly, PanelStyle.TEXT_DIM, false);
                }
                ly += 10;
            }
        }
        g.drawString(font, Component.translatable(K + "presets"), colX, presetTop, PanelStyle.TEXT, false);
        g.drawString(font, Component.translatable(K + "manual"), colX, manualTop, PanelStyle.TEXT, false);
        drawControl(g, lab, controlsTop, RarityMap.Kind.LAB);
        drawControl(g, bunker, controlsTop + ValueControl.HEIGHT, RarityMap.Kind.BUNKER);
        lines(g, notes, colX, controlsTop + ValueControl.HEIGHT * 2, PanelStyle.TEXT_DIM);
    }

    private void drawControl(GuiGraphics g, ValueControl c, int cy, RarityMap.Kind kind) {
        RarityMap.marker(g, colX + 3, cy + 4, kind, false);
        Component error = Component.translatable(K + "error.range", RarityMap.fmt(SpacingScale.MIN), RarityMap.fmt(SpacingScale.MAX));
        c.renderLabels(g, font, colX, cy, 10, null, error);
    }
}
