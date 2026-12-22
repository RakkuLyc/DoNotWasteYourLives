package com.donotwasteyourlives.client.config;

import com.donotwasteyourlives.ConfigValues;
import com.donotwasteyourlives.LivesConfig;
import com.donotwasteyourlives.ModItems;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Hearts: heartChestChance shown as a percentage (0-100, one decimal; the file keeps a fraction 0-1), the "1 in every N chests" sentence
 * (0% and 100% have their own wording) and a row of 20 chests with the average number of Hearts on top.
 * The slider is quadratic (fine steps at the low end, where the useful values are); the field takes any value with one decimal.
 */
public final class HeartsPage extends ConfigPage {
    private static final int CHESTS = 20;

    /** The stored chance as a percentage rounded to one decimal; Apply writes only when the edited value differs from it. */
    private double savedPercent = ConfigValues.roundPercent(LivesConfig.rawHeartChestChance() * 100);
    private final ValueControl chance;
    private int colW, top;
    private List<FormattedCharSequence> sentence = List.of();

    public HeartsPage(ConfigScreen screen) {
        super(screen);
        chance = new ValueControl(Component.translatable(K + "hearts.chance"), Component.literal("0%"), Component.literal("100%"),
            v -> Math.sqrt(v / 100), p -> snap(100 * p * p),
            t -> {
                double v = ConfigValues.parsePercent(t);
                return v >= 0 ? v : null;
            },
            ConfigValues::formatPercent, v -> Component.literal(ConfigValues.formatPercent(v) + "%"),
            t -> t.chars().allMatch(c -> Character.isDigit(c) || c == '.' || c == ','), Component.translatable(K + "hearts.slider.tooltip"),
            Component.translatable(K + "hearts.field.tooltip"), savedPercent, this::changed);
    }

    /** Slider steps: 0.1% below 10%, 1% above. */
    private static double snap(double percent) {
        return percent < 10 ? ConfigValues.roundPercent(percent) : Math.round(percent);
    }

    @Override
    public String id() {
        return "hearts";
    }

    @Override
    public boolean serverSide() {
        return true;
    }

    public ValueControl chance() {
        return chance;
    }

    /** The sentence shown for the edited value (for the smoke test log). */
    public String sentence() {
        return sentenceFor(chance.value()).getString();
    }

    static Component sentenceFor(double percent) {
        ConfigValues.Chance c = ConfigValues.chance(percent);
        return switch (c.kind()) {
            case NEVER -> Component.translatable(K + "hearts.never");
            case ALWAYS -> Component.translatable(K + "hearts.always");
            case EXACT -> Component.translatable(K + "hearts.exact", c.oneIn());
            case ABOUT -> Component.translatable(K + "hearts.about", c.oneIn());
            case MOST -> Component.translatable(K + "hearts.most", ConfigValues.formatPercent(percent));
        };
    }

    @Override
    public boolean hasChanges() {
        return !isValid() || chance.value() != savedPercent;
    }

    @Override
    public boolean isValid() {
        return chance.valid();
    }

    @Override
    public boolean isDefault() {
        return isValid() && chance.value() == LivesConfig.DEFAULT_HEART_CHANCE * 100;
    }

    @Override
    public void restoreDefaults() {
        chance.set(LivesConfig.DEFAULT_HEART_CHANCE * 100);
    }

    @Override
    public boolean apply() {
        if (chance.value() == savedPercent) {
            return false;
        }
        LivesConfig.setHeartChestChance(ConfigValues.percentToFraction(chance.value()));
        return true;
    }

    @Override
    public void markSaved() {
        if (chance.value() != savedPercent) { // only a written value changes what the file holds
            savedPercent = chance.value();
        }
    }

    @Override
    protected void createWidgets() {
        addAll(chance.createWidgets(font));
    }

    @Override
    protected void layout() {
        colW = Math.min(w, MAX_COL);
        sentence = font.split(sentenceFor(chance.value()), colW);
        int contentH = ValueControl.HEIGHT + sentence.size() * 10 + 8 + 20 + 12 + 8;
        maxScroll = Math.max(0, contentH - h);
        clampScroll();
        top = y - scroll;
        chance.place(x, top, colW);
        updateVisibility();
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.enableScissor(x - 2, y - 2, x + w + 2, y + h);
        double v = chance.value();
        chance.renderLabels(g, font, x, top, 0, null, Component.translatable(K + "hearts.error"));
        int py = lines(g, sentence, x, top + ValueControl.HEIGHT, PanelStyle.TEXT) + 8;

        double average = CHESTS * v / 100;
        int withHeart = (int) Math.round(average);
        int step = Math.max(12, Math.min(18, colW / CHESTS));
        ItemStack chest = new ItemStack(Items.CHEST);
        ItemStack heart = new ItemStack(ModItems.BEATING_HEART.get());
        for (int i = 0; i < CHESTS; i++) {
            int cx = x + i * step;
            float s = (step - 2) / 16f;
            g.pose().pushPose();
            g.pose().translate(cx, py, 0);
            g.pose().scale(s, s, 1);
            g.renderItem(chest, 0, 0);
            // spread the hearts over the row instead of putting them all at the start
            if (withHeart > 0 && (i * withHeart) / CHESTS != ((i + 1) * withHeart) / CHESTS) {
                g.pose().translate(4, -6, 100);
                g.pose().scale(0.6f, 0.6f, 1);
                g.renderItem(heart, 0, 0);
            }
            g.pose().popPose();
        }
        py += 20;
        g.drawString(font, Component.translatable(K + "hearts.legend"), x, py, PanelStyle.TEXT_DIM, false);
        renderWidgets(g, mouseX, mouseY, partialTick);
        g.disableScissor();
        drawScrollbar(g, y, y + h);
    }
}
