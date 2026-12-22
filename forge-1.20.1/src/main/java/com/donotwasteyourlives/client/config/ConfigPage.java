package com.donotwasteyourlives.client.config;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/**
 * One category of the config screen. A page is created once with the screen and keeps its saved and edited values, so edits survive a
 * resize, a category switch and the "Discard changes?" question. Its widgets are created again by {@link #init} each time it is shown.
 * Default behaviour: one column in the content area that scrolls with the mouse wheel when it does not fit.
 */
public abstract class ConfigPage {
    protected static final String K = "screen.donotwasteyourlives.config.";
    /** Widest column of the single-column pages, in GUI pixels. */
    protected static final int MAX_COL = 460;
    protected final ConfigScreen screen;
    protected Font font;
    protected int x, y, w, h;
    protected int scroll, maxScroll;
    protected final List<AbstractWidget> widgets = new ArrayList<>();

    protected ConfigPage(ConfigScreen screen) {
        this.screen = screen;
    }

    /** Language key suffix of the category name, e.g. "structures". */
    public abstract String id();

    /** True for settings of the common file (decided by the server in multiplayer); false for this computer only. */
    public abstract boolean serverSide();

    public Component title() {
        return Component.translatable(K + "category." + id());
    }

    public void init(int x, int y, int w, int h) {
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;
        this.font = Minecraft.getInstance().font;
        widgets.clear();
        createWidgets();
        layout();
    }

    protected <T extends AbstractWidget> T add(T widget) {
        widgets.add(widget);
        screen.addPageWidget(widget);
        return widget;
    }

    protected void addAll(List<AbstractWidget> list) {
        list.forEach(this::add);
    }

    protected abstract void createWidgets();

    /** Keeps {@link #scroll} inside 0..{@link #maxScroll} (call after a layout changed {@link #maxScroll}). */
    protected void clampScroll() {
        scroll = Math.max(0, Math.min(maxScroll, scroll));
    }

    /** Positions every widget for the current scroll; must set {@link #maxScroll}. */
    protected abstract void layout();

    public abstract void render(GuiGraphics g, int mouseX, int mouseY, float partialTick);

    /** Something differs from the file, or a field is invalid. */
    public abstract boolean hasChanges();

    public abstract boolean isValid();

    /** The edited values equal the mod's defaults. */
    public abstract boolean isDefault();

    /** Puts the defaults in the edited values (not saved). */
    public abstract void restoreDefaults();

    /** Writes the changed keys into the config in memory (the screen saves the files once). Returns true if anything was written. */
    public abstract boolean apply();

    /** The edited values become the saved ones (after Apply). */
    public abstract void markSaved();

    /** Called by the page's controls after every edit. */
    protected void changed() {
        layout();
        screen.pageChanged();
    }

    public void removed() {
    }

    public boolean mouseScrolled(double mx, double my, double sy) {
        if (maxScroll > 0 && mx >= x - 4 && mx < x + w + 8 && my >= y && my < y + h) {
            scroll = Math.max(0, Math.min(maxScroll, scroll - (int) Math.round(sy * 14)));
            layout();
            return true;
        }
        return false;
    }

    public boolean mouseClicked(double mx, double my, int button) {
        return false;
    }

    public boolean mouseDragged(double mx, double my, int button) {
        return false;
    }

    public boolean mouseReleased(double mx, double my, int button) {
        return false;
    }

    /** Widgets are only usable when fully inside the content area (they are hidden under the header or footer otherwise). */
    protected void updateVisibility() {
        for (AbstractWidget wd : widgets) {
            wd.visible = wd.getY() >= y - 1 && wd.getY() + wd.getHeight() <= y + h + 1;
        }
    }

    protected void renderWidgets(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        for (AbstractWidget wd : widgets) {
            wd.render(g, mouseX, mouseY, partialTick);
        }
    }

    /** Draws wrapped lines and returns the y after them. */
    protected int lines(GuiGraphics g, List<FormattedCharSequence> lines, int lx, int ly, int color) {
        for (FormattedCharSequence line : lines) {
            g.drawString(font, line, lx, ly, color, false);
            ly += 10;
        }
        return ly;
    }

    protected void drawScrollbar(GuiGraphics g, int top, int bottom) {
        if (maxScroll <= 0) {
            return;
        }
        int trackH = bottom - top;
        int barH = Math.max(12, trackH * trackH / (trackH + maxScroll));
        int barY = top + (trackH - barH) * scroll / maxScroll;
        int sx = screen.width - 6;
        g.fill(sx, top, sx + 3, bottom, 0xFF0E0F10);
        g.fill(sx, barY, sx + 3, barY + barH, PanelStyle.METAL_LIGHT);
    }
}
