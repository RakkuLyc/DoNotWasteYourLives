package com.donotwasteyourlives.client.config;

import com.donotwasteyourlives.ConfigValues;
import com.donotwasteyourlives.HudConfig;
import com.donotwasteyourlives.client.HudLayout;
import com.donotwasteyourlives.client.LivesHud;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * Interface: where the lives counter sits and how it looks (client file: hudX/hudY, hudScale, hudOpacity). A small copy of the game screen at the
 * size of this window, the counter drawn with the edited values by the same code as the real HUD ({@link LivesHud#drawCounter}, {@link HudLayout});
 * click or drag inside it to move the counter. Two fine controls give the position as a percentage of the free space (0% = left/top, 100% =
 * right/bottom, one decimal); two more give the size (50-300%, in steps of 25, slider and field) and the opacity (0-100%, steps of 5).
 */
public final class InterfacePage extends ConfigPage {
    private static final ResourceLocation HOTBAR = ResourceLocation.withDefaultNamespace("textures/gui/widgets.png");
    private static final ResourceLocation CROSSHAIR = ResourceLocation.withDefaultNamespace("textures/gui/icons.png");
    /** Under this width the four controls stack in one column instead of two. */
    private static final int TWO_COLUMNS = 340;
    /** The size control works in whole percentages: the limits come from {@code hudScale}, the step is the slider's and the wheel's. */
    private static final int MIN_SIZE = (int) (HudConfig.MIN_SCALE * 100);
    private static final int MAX_SIZE = (int) (HudConfig.MAX_SCALE * 100);
    private static final int SIZE_STEP = 25;

    /** What the file holds (the J-key screen stores any fraction, e.g. 0.4837209) and the same rounded to 0.1% as the fields show it. */
    private double savedFracX = HudConfig.x(), savedFracY = HudConfig.y();
    private double savedX = ConfigValues.roundPercent(savedFracX * 100), savedY = ConfigValues.roundPercent(savedFracY * 100);
    /** Size and opacity as whole percentages of the file's fractions. */
    private double savedSize = Math.round(HudConfig.scale() * 100), savedOpacity = Math.round(HudConfig.opacity() * 100);
    private final ValueControl hx, hy, size, opacity;
    private int colW, top, px, py, pw, ph, controlsH, cols;
    private double scale;
    private boolean dragging;
    private int grabX, grabY;

    public InterfacePage(ConfigScreen screen) {
        super(screen);
        hx = control("hud.x", "hud.left", "hud.right", savedX);
        hy = control("hud.y", "hud.top", "hud.bottom", savedY);
        size = whole("hud.size", "hud.small", "hud.large", savedSize, MIN_SIZE, MAX_SIZE, SIZE_STEP, SIZE_STEP);
        opacity = whole("hud.opacity", "hud.faint", "hud.solid", savedOpacity, 0, 100, 5, 1);
    }

    /** A whole-number percentage: the slider moves in steps of {@code step}, the field takes the whole numbers of the range that are {@code fieldStep} apart. */
    private ValueControl whole(String key, String low, String high, double initial, int min, int max, int step, int fieldStep) {
        int steps = (max - min) / step;
        return new ValueControl(Component.translatable(K + key), Component.translatable(K + low), Component.translatable(K + high),
            v -> (v - min) / (max - min), p -> min + step * Math.round(p * steps), t -> {
                int v = ConfigValues.parseInt(t, min, max);
                return v >= 0 && (v - min) % fieldStep == 0 ? (double) v : null;
            },
            v -> Long.toString(Math.round(v)), v -> Component.literal(Math.round(v) + "%"),
            t -> t.chars().allMatch(Character::isDigit), Component.translatable(K + key + ".slider.tooltip"),
            Component.translatable(K + key + ".field.tooltip"), initial, this::changed);
    }

    private ValueControl control(String key, String low, String high, double initial) {
        return new ValueControl(Component.translatable(K + key), Component.translatable(K + low), Component.translatable(K + high),
            v -> v / 100, p -> Math.round(p * 100), t -> {
                double v = ConfigValues.parsePercent(t);
                return v >= 0 ? v : null;
            },
            ConfigValues::formatPercent, v -> Component.literal(ConfigValues.formatPercent(v) + "%"),
            t -> t.chars().allMatch(c -> Character.isDigit(c) || c == '.' || c == ','), Component.translatable(K + "hud.slider.tooltip"),
            Component.translatable(K + "hud.field.tooltip"), initial, this::changed);
    }

    @Override
    public String id() {
        return "interface";
    }

    @Override
    public boolean serverSide() {
        return false;
    }

    public ValueControl x() {
        return hx;
    }

    public ValueControl y() {
        return hy;
    }

    public ValueControl size() {
        return size;
    }

    public ValueControl opacity() {
        return opacity;
    }

    @Override
    public boolean hasChanges() {
        return !isValid() || hx.value() != savedX || hy.value() != savedY || size.value() != savedSize || opacity.value() != savedOpacity;
    }

    @Override
    public boolean isValid() {
        return hx.valid() && hy.valid() && size.valid() && opacity.valid();
    }

    @Override
    public boolean isDefault() {
        return isValid() && hx.value() == 0 && hy.value() == 0 && size.value() == 100 && opacity.value() == 100;
    }

    @Override
    public void restoreDefaults() {
        hx.set(0);
        hy.set(0);
        size.set(100);
        opacity.set(100);
    }

    @Override
    public boolean apply() {
        boolean moved = hx.value() != savedX || hy.value() != savedY;
        if (!moved && size.value() == savedSize && opacity.value() == savedOpacity) {
            return false;
        }
        if (moved) {
            // both keys share one call: an axis that was not edited gets back exactly what the file had, not its rounded copy
            HudConfig.set(hx.value() == savedX ? savedFracX : ConfigValues.percentToFraction(hx.value()), hy.value() == savedY ? savedFracY : ConfigValues.percentToFraction(hy.value()));
        }
        if (size.value() != savedSize) { // a key that was not edited keeps exactly what the file has
            HudConfig.setScale(ConfigValues.percentToFraction(size.value()));
        }
        if (opacity.value() != savedOpacity) {
            HudConfig.setOpacity(ConfigValues.percentToFraction(opacity.value()));
        }
        return true;
    }

    @Override
    public void markSaved() {
        if (hx.value() != savedX) { // only a written value changes what the file holds
            savedX = hx.value();
            savedFracX = ConfigValues.percentToFraction(savedX);
        }
        if (hy.value() != savedY) {
            savedY = hy.value();
            savedFracY = ConfigValues.percentToFraction(savedY);
        }
        savedSize = size.value();
        savedOpacity = opacity.value();
    }

    @Override
    protected void createWidgets() {
        addAll(hx.createWidgets(font));
        addAll(hy.createWidgets(font));
        addAll(size.createWidgets(font));
        addAll(opacity.createWidgets(font));
    }

    @Override
    protected void layout() {
        colW = Math.min(w, MAX_COL);
        // the four controls sit two by two under the copy of the screen (one column when narrow), which keeps this window's proportions
        cols = colW >= TWO_COLUMNS ? 2 : 1;
        controlsH = ValueControl.HEIGHT * (4 / cols);
        int maxH = Math.max(80, h - controlsH - 8);
        pw = colW;
        ph = pw * screen.height / screen.width;
        if (ph > maxH) {
            ph = maxH;
            pw = ph * screen.width / screen.height;
        }
        scale = pw / (double) screen.width;
        int contentH = ph + 8 + controlsH;
        maxScroll = Math.max(0, contentH - h);
        clampScroll();
        top = y - scroll;
        px = x;
        py = top;
        int cy = top + ph + 8;
        for (int i = 0; i < 4; i++) {
            controls()[i].place(columnX(i), cy + row(i) * ValueControl.HEIGHT, columnW());
        }
        updateVisibility();
    }

    private ValueControl[] controls() {
        return new ValueControl[] {hx, hy, size, opacity};
    }

    private int columnW() {
        return cols == 2 ? (colW - 10) / 2 : colW;
    }

    private int columnX(int i) {
        return x + (cols == 2 ? (i % 2) * (columnW() + 10) : 0);
    }

    private int row(int i) {
        return cols == 2 ? i / 2 : i;
    }

    /** The edited size and opacity (a field with an invalid number keeps its last valid value). */
    private double scaleNow() {
        return size.value() / 100;
    }

    private double opacityNow() {
        return opacity.value() / 100;
    }

    /** The counter's size in the game's GUI pixels, measured like the real HUD ("x" + maximum lives, at the edited size). */
    private int elementW() {
        return HudLayout.elementWidth(font.width("x" + screen.lives().pendingMax()), scaleNow());
    }

    private int elementH() {
        return HudLayout.elementHeight(scaleNow());
    }

    private int counterX() {
        return HudLayout.pixelX(hx.value() / 100, screen.width, elementW());
    }

    private int counterY() {
        return HudLayout.pixelY(hy.value() / 100, screen.height, elementH());
    }

    private boolean inPreview(double mx, double my) {
        return mx >= px && mx < px + pw && my >= Math.max(py, y) && my < Math.min(py + ph, y + h);
    }

    /** Is the mouse (screen pixels) over the counter's box in the copy of the screen? */
    private boolean overCounter(double mx, double my) {
        if (!inPreview(mx, my)) {
            return false;
        }
        int gx = (int) ((mx - px) / scale), gy = (int) ((my - py) / scale);
        int cx = counterX(), cy = counterY();
        return gx >= cx && gx < cx + elementW() && gy >= cy && gy < cy + elementH();
    }

    /** The counter's box in screen pixels {x, y, width, height} (for the smoke test, which has to aim the mouse at it). */
    public int[] counterBox() {
        return new int[] {(int) Math.round(px + counterX() * scale), (int) Math.round(py + counterY() * scale),
            (int) Math.round(elementW() * scale), (int) Math.round(elementH() * scale)};
    }

    /** The wheel over the counter changes its size by one step of 25% (up = bigger); anywhere else it scrolls the page as usual. */
    @Override
    public boolean mouseScrolled(double mx, double my, double sy) {
        if (sy != 0 && overCounter(mx, my)) {
            double v = size.value();
            double next = sy > 0 ? Math.floor(v / SIZE_STEP) * SIZE_STEP + SIZE_STEP : Math.ceil(v / SIZE_STEP) * SIZE_STEP - SIZE_STEP; // from a value between two steps (a hand-edited file) to the next step
            size.set(Math.max(MIN_SIZE, Math.min(MAX_SIZE, next)));
            return true;
        }
        return super.mouseScrolled(mx, my, sy);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button != 0 || !inPreview(mx, my)) {
            return false;
        }
        int gx = (int) ((mx - px) / scale), gy = (int) ((my - py) / scale);
        int cx = counterX(), cy = counterY();
        boolean onCounter = overCounter(mx, my);
        // grabbed: keep the point under the mouse; clicked elsewhere: centre the counter on the mouse
        grabX = onCounter ? gx - cx : elementW() / 2;
        grabY = onCounter ? gy - cy : elementH() / 2;
        dragging = true;
        moveTo(mx, my);
        return true;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button) {
        if (!dragging) {
            return false;
        }
        moveTo(mx, my);
        return true;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        boolean was = dragging;
        dragging = false;
        return was;
    }

    /** Puts the counter under the mouse (in game pixels) and stores the position rounded to 0.1%. */
    private void moveTo(double mx, double my) {
        int gx = (int) Math.round((mx - px) / scale) - grabX;
        int gy = (int) Math.round((my - py) / scale) - grabY;
        hx.set(ConfigValues.roundPercent(HudLayout.fractionX(gx, screen.width, elementW()) * 100));
        hy.set(ConfigValues.roundPercent(HudLayout.fractionY(gy, screen.height, elementH()) * 100));
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.enableScissor(x - 2, y - 2, x + w + 2, y + h);
        PanelStyle.inset(g, px - 1, py - 1, pw + 2, ph + 2, 0xFF101112);
        g.enableScissor(px, Math.max(py, y), px + pw, Math.min(py + ph, y + h));
        // sky and ground, then the game's hotbar and crosshair, all in the game's own GUI pixels scaled down
        g.fillGradient(px, py, px + pw, py + ph * 2 / 3, 0xFF7FA6D8, 0xFFB9D3EE);
        g.fill(px, py + ph * 2 / 3, px + pw, py + ph, 0xFF5C8448);
        g.pose().pushPose();
        g.pose().translate(px, py, 0);
        g.pose().scale((float) scale, (float) scale, 1);
        g.blit(HOTBAR, screen.width / 2 - 91, screen.height - 22, 0, 0, 182, 22);
        g.blit(CROSSHAIR, screen.width / 2 - 7, screen.height / 2 - 7, 0, 0, 15, 15);
        int cx = counterX(), cy = counterY();
        LivesHud.drawCounter(g, font, cx, cy, "x" + screen.lives().pendingMax(), 0xFFE6E6E6, scaleNow(), opacityNow());
        // a nearly invisible counter keeps a faint frame so it can still be found and dragged
        if (dragging || inPreview(mouseX, mouseY) || opacityNow() < 0.25) {
            g.renderOutline(cx - 2, cy - 2, elementW() + 4, elementH() + 4, dragging ? 0xFFFFFFFF : inPreview(mouseX, mouseY) ? 0x99FFFFFF : 0x55FFFFFF);
        }
        g.pose().popPose();
        g.disableScissor();
        if (!dragging && inPreview(mouseX, mouseY) && ph > 30) {
            Component hint = Component.translatable(K + "hud.drag");
            g.drawString(font, hint, px + pw - font.width(hint) - 4, py + 4, 0xFF1A1C20, false);
        }

        Component error = Component.translatable(K + "hud.error");
        int cyc = py + ph + 8;
        Component[] errors = {error, error, Component.translatable(K + "hud.size.error"), Component.translatable(K + "hud.opacity.error")};
        for (int i = 0; i < 4; i++) {
            controls()[i].renderLabels(g, font, columnX(i), cyc + row(i) * ValueControl.HEIGHT, 0, null, errors[i]);
        }
        renderWidgets(g, mouseX, mouseY, partialTick);
        g.disableScissor();
        drawScrollbar(g, y, y + h);
    }
}
