package com.donotwasteyourlives.client.config;

import com.donotwasteyourlives.ConfigValues;
import com.donotwasteyourlives.LivesConfig;
import com.donotwasteyourlives.client.LivesHud;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/**
 * Lives: startingLives and maxLives (1-15), a row of hearts as preview (full = what a new player starts with, faded = what Hearts can add up to
 * the maximum). A start above the maximum is allowed by the mod (the maximum is used) but explained in amber, with two one-click fixes.
 * The stored startingLives is shown as it is in the file (not capped), so an untouched value is never rewritten.
 */
public final class LivesPage extends ConfigPage {
    private static final int AMBER = 0xFFE8B04A;

    private int savedStart = LivesConfig.rawStartingLives(), savedMax = LivesConfig.maxLives();
    private final ValueControl start, max;
    private Button lowerStart, raiseMax;
    private int colW, top, previewY, fixY;
    private List<FormattedCharSequence> warning = List.of();

    public LivesPage(ConfigScreen screen) {
        super(screen);
        start = control("lives.start", savedStart);
        max = control("lives.max", savedMax);
    }

    private ValueControl control(String key, int initial) {
        int lo = LivesConfig.MIN_LIVES, hi = LivesConfig.MAX_LIVES;
        return new ValueControl(Component.translatable(K + key), Component.literal(Integer.toString(lo)), Component.literal(Integer.toString(hi)),
            v -> (v - lo) / (double) (hi - lo), p -> Math.round(lo + p * (hi - lo)),
            t -> {
                int v = ConfigValues.parseInt(t, lo, hi);
                return v > 0 ? (double) v : null;
            },
            v -> Integer.toString((int) v), v -> (int) v == 1 ? Component.translatable(K + "lives.value.one") : Component.translatable(K + "lives.value", (int) v),
            t -> t.chars().allMatch(Character::isDigit), Component.translatable(K + key + ".tooltip"),
            Component.translatable(K + "lives.field.tooltip", lo, hi), initial, this::changed);
    }

    @Override
    public String id() {
        return "lives";
    }

    @Override
    public boolean serverSide() {
        return true;
    }

    public ValueControl start() {
        return start;
    }

    public ValueControl max() {
        return max;
    }

    public Button lowerStartButton() {
        return lowerStart;
    }

    /** Lives a new player gets with the edited values (the maximum if the start is above it). */
    public int effectiveStart() {
        return Math.min((int) start.value(), (int) max.value());
    }

    public int pendingMax() {
        return (int) max.value();
    }

    /** Apply would lower the maximum (in an open world this cuts the lives of players who hold more, at once and for good). */
    public boolean lowersMax() {
        return max.valid() && (int) max.value() < savedMax;
    }

    public int savedMax() {
        return savedMax;
    }

    public boolean incompatible() {
        return start.value() > max.value();
    }

    @Override
    public boolean hasChanges() {
        return !isValid() || (int) start.value() != savedStart || (int) max.value() != savedMax;
    }

    @Override
    public boolean isValid() {
        return start.valid() && max.valid();
    }

    @Override
    public boolean isDefault() {
        return isValid() && (int) start.value() == LivesConfig.DEFAULT_LIVES && (int) max.value() == LivesConfig.DEFAULT_LIVES;
    }

    @Override
    public void restoreDefaults() {
        start.set(LivesConfig.DEFAULT_LIVES);
        max.set(LivesConfig.DEFAULT_LIVES);
    }

    @Override
    public boolean apply() {
        boolean any = false;
        if ((int) start.value() != savedStart) {
            LivesConfig.setStartingLives((int) start.value());
            any = true;
        }
        if ((int) max.value() != savedMax) {
            LivesConfig.setMaxLives((int) max.value());
            any = true;
        }
        return any;
    }

    @Override
    public void markSaved() {
        savedStart = (int) start.value();
        savedMax = (int) max.value();
    }

    @Override
    protected void createWidgets() {
        addAll(start.createWidgets(font));
        addAll(max.createWidgets(font));
        lowerStart = add(Button.builder(Component.empty(), b -> start.set(max.value())).size(100, 20)
            .tooltip(Tooltip.create(Component.translatable(K + "lives.fix.tooltip"))).build());
        raiseMax = add(Button.builder(Component.empty(), b -> max.set(start.value())).size(100, 20)
            .tooltip(Tooltip.create(Component.translatable(K + "lives.fix.tooltip"))).build());
    }

    @Override
    protected void layout() {
        colW = Math.min(w, MAX_COL);
        warning = incompatible() ? font.split(Component.translatable(K + "lives.incompatible", (int) start.value(), pendingMax(), pendingMax()), colW)
            : List.of();
        int contentH = ValueControl.HEIGHT * 2 + 12 + 16 + 12 + (warning.isEmpty() ? 0 : warning.size() * 10 + 26);
        maxScroll = Math.max(0, contentH - h);
        clampScroll();
        top = y - scroll;
        start.place(x, top, colW);
        max.place(x, top + ValueControl.HEIGHT, colW);
        previewY = top + ValueControl.HEIGHT * 2;
        fixY = previewY + 12 + 16 + 12 + warning.size() * 10 + 2;
        boolean show = incompatible() && start.valid() && max.valid();
        int bw = Math.min(150, (colW - 6) / 2);
        lowerStart.setMessage(Component.translatable(K + "lives.fix.start", pendingMax()));
        raiseMax.setMessage(Component.translatable(K + "lives.fix.max", (int) start.value()));
        PanelStyle.place(lowerStart, bw, 20, x, fixY);
        PanelStyle.place(raiseMax, bw, 20, x + bw + 6, fixY);
        updateVisibility();
        lowerStart.visible &= show;
        raiseMax.visible &= show;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.enableScissor(x - 2, y - 2, x + w + 2, y + h);
        Component error = Component.translatable(K + "lives.error", LivesConfig.MIN_LIVES, LivesConfig.MAX_LIVES);
        start.renderLabels(g, font, x, top, 0, Component.translatable(K + "lives.start.detail"), error);
        max.renderLabels(g, font, x, top + ValueControl.HEIGHT, 0, Component.translatable(K + "lives.max.detail"), error);

        int py = previewY;
        g.drawString(font, Component.translatable(K + "lives.preview"), x, py, PanelStyle.TEXT, false);
        py += 12;
        int full = effectiveStart(), cap = pendingMax();
        for (int i = 0; i < LivesConfig.MAX_LIVES; i++) {
            int hx = x + i * 15;
            if (i < full) {
                g.blit(LivesHud.HEART_SPRITE, hx, py, 13, 13, 0f, 0f, 9, 9, 9, 9);
            } else if (i < cap) {
                RenderSystem.enableBlend(); // without it the alpha below is ignored and the heart is drawn solid
                g.setColor(1f, 1f, 1f, 0.3f);
                g.blit(LivesHud.HEART_SPRITE, hx, py, 13, 13, 0f, 0f, 9, 9, 9, 9);
                g.setColor(1f, 1f, 1f, 1f);
                RenderSystem.disableBlend();
            } else {
                g.fill(hx + 5, py + 5, hx + 8, py + 8, 0xFF3A3C40);
            }
        }
        py += 16;
        g.drawString(font, Component.translatable(K + "lives.legend"), x, py, PanelStyle.TEXT_DIM, false);
        py += 12;
        lines(g, warning, x, py, AMBER);
        renderWidgets(g, mouseX, mouseY, partialTick);
        g.disableScissor();
        drawScrollbar(g, y, y + h);
    }
}
