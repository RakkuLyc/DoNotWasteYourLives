package com.donotwasteyourlives.client.config;

import com.donotwasteyourlives.ConfigValues;
import java.util.List;
import java.util.function.DoubleFunction;
import java.util.function.DoubleUnaryOperator;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/**
 * One setting of the config screen: name, two captions over the ends of a slider, the slider, a number field and a detail line under them.
 * Slider and field are kept in sync. A typed value that does not parse makes the field red ({@link #valid()} false) and keeps the last
 * valid {@link #value()}. The value lives here (not in the widgets), so it survives a resize or a category switch.
 */
public final class ValueControl {
    /** Height of the whole control (name 10, captions 10, slider 20, gap 3, detail 10, space 5). */
    public static final int HEIGHT = 58;
    private static final int BOX_W = 48;

    private final Component name;
    private final Component low, high;
    private final DoubleUnaryOperator toSlider;
    private final DoubleUnaryOperator fromSlider;
    private final Function<String, Double> parser;
    private final DoubleFunction<String> format;
    private final DoubleFunction<Component> sliderText;
    private final Predicate<String> allowedChars;
    private final Component sliderTip, fieldTip;
    private final Runnable onChange;

    private double value;
    private String text;
    private boolean valid = true;
    private Slider slider;
    private EditBox box;

    /**
     * @param parser     text -> value, or null if invalid
     * @param fromSlider slider position 0..1 -> value (already snapped to the allowed steps)
     */
    public ValueControl(Component name, Component low, Component high, DoubleUnaryOperator toSlider, DoubleUnaryOperator fromSlider,
                        Function<String, Double> parser, DoubleFunction<String> format, DoubleFunction<Component> sliderText,
                        Predicate<String> allowedChars, Component sliderTip, Component fieldTip, double initial, Runnable onChange) {
        this.name = name;
        this.low = low;
        this.high = high;
        this.toSlider = toSlider;
        this.fromSlider = fromSlider;
        this.parser = parser;
        this.format = format;
        this.sliderText = sliderText;
        this.allowedChars = allowedChars;
        this.sliderTip = sliderTip;
        this.fieldTip = fieldTip;
        this.onChange = onChange;
        this.value = initial;
        this.text = format.apply(initial);
    }

    public double value() {
        return value;
    }

    public boolean valid() {
        return valid;
    }

    public EditBox box() {
        return box;
    }

    public AbstractSliderButton slider() {
        return slider;
    }

    public Component name() {
        return name;
    }

    /** Sets the value from code (Restore defaults, a quick-fix button, dragging in a preview). */
    public void set(double v) {
        value = v;
        valid = true;
        text = format.apply(v);
        if (box != null) {
            box.setValue(text); // calls typed(), which moves the slider
        }
        if (slider != null) {
            slider.show(v);
        }
    }

    /** New widgets for the current value and text (called by the page's init). */
    public List<AbstractWidget> createWidgets(Font font) {
        slider = new Slider(value);
        slider.setTooltip(Tooltip.create(sliderTip));
        box = new EditBox(font, 0, 0, BOX_W, 18, name);
        box.setMaxLength(6);
        box.setFilter(allowedChars);
        box.setTooltip(Tooltip.create(fieldTip));
        box.setValue(text);
        box.setResponder(this::typed);
        colour();
        return List.of(slider, box);
    }

    private void typed(String t) {
        text = t;
        Double v = parser.apply(t);
        valid = v != null;
        if (valid) {
            value = v;
            slider.show(v);
        }
        colour();
        onChange.run();
    }

    private void colour() {
        if (box != null) {
            box.setTextColor(valid ? 0xFFE0E0E0 : PanelStyle.TEXT_ERROR);
        }
    }

    /** Places slider and field for a control whose top is y, in a column at x of width w. */
    public void place(int x, int y, int w) {
        PanelStyle.place(slider, Math.max(60, w - BOX_W - 4), 20, x, y + 20);
        box.setPosition(x + w - BOX_W + 1, y + 21);
    }

    /** Name, captions and the detail line (or the error, in red). {@code marker} = extra left indent for a small icon drawn by the page. */
    public void renderLabels(GuiGraphics g, Font font, int x, int y, int marker, Component detail, Component error) {
        g.drawString(font, name, x + marker, y, PanelStyle.TEXT, false);
        g.drawString(font, low, slider.getX(), y + 10, PanelStyle.TEXT_DIM, false);
        g.drawString(font, high, slider.getX() + slider.getWidth() - font.width(high), y + 10, PanelStyle.TEXT_DIM, false);
        if (!valid) {
            g.drawString(font, error, x, y + 43, PanelStyle.TEXT_ERROR, false);
        } else if (detail != null) {
            g.drawString(font, detail, x, y + 43, PanelStyle.TEXT_DIM, false);
        }
    }

    private final class Slider extends AbstractSliderButton {
        private double shown;

        Slider(double v) {
            super(0, 0, 100, 20, Component.empty(), toSlider.applyAsDouble(v));
            shown = v;
            updateMessage();
        }

        /** Moves the knob without calling back. */
        void show(double v) {
            shown = v;
            this.value = toSlider.applyAsDouble(v);
            updateMessage();
        }

        @Override
        protected void updateMessage() {
            setMessage(sliderText.apply(shown));
        }

        @Override
        public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
            double before = shown;
            boolean handled = super.keyPressed(keyCode, scanCode, modifiers);
            if (handled && (keyCode == GLFW.GLFW_KEY_LEFT || keyCode == GLFW.GLFW_KEY_RIGHT)) {
                double next = ConfigValues.stepSlider(before, keyCode == GLFW.GLFW_KEY_LEFT ? -1 : 1, 1.0 / (width - 8),
                    toSlider, fromSlider);
                box.setValue(format.apply(next)); // the field's responder stores it and moves the knob
            }
            return handled;
        }

        @Override
        protected void applyValue() {
            double v = fromSlider.applyAsDouble(this.value);
            shown = v;
            updateMessage();
            box.setValue(format.apply(v)); // field follows; its responder stores the value
        }
    }
}
