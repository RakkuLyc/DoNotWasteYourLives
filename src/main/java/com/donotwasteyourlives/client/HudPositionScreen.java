package com.donotwasteyourlives.client;

import com.donotwasteyourlives.HudConfig;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
  * Screen to change the position of the lives counter: drag the counter with the mouse or pick one of 8 positions
  * (4 corners and 4 edge middles; the centre button, "Reset", goes back to the top left corner). Saves on mouse release, on a click
  * on a position and on closing (Esc, "Done" or the same key that opened it).
 */
public class HudPositionScreen extends Screen {
    private static final int BUTTON_W = 84;
    private static final int BUTTON_H = 20;
    private static final int PAD = 4;
    private static final String[] NAMES = {"top_left", "top", "top_right", "left", "reset", "right", "bottom_left", "bottom", "bottom_right"};

    private double fx = HudConfig.x();
    private double fy = HudConfig.y();
    private boolean dragging;
    private int grabX;
    private int grabY;

    public HudPositionScreen() {
        super(Component.translatable("screen.donotwasteyourlives.hud.title"));
    }

    @Override
    protected void init() {
        int gridW = 3 * BUTTON_W + 2 * PAD;
        int left = (width - gridW) / 2;
        int top = height / 2 - (3 * BUTTON_H + 2 * PAD) / 2;
        for (int i = 0; i < 9; i++) {
            int col = i % 3;
            int row = i / 3;
            // the centre button (Reset) goes back to the default; the other 8 are the positions (0, 0.5 or 1 on both axes)
            double px = i == 4 ? 0 : col / 2.0;
            double py = i == 4 ? 0 : row / 2.0;
            addRenderableWidget(Button.builder(Component.translatable("screen.donotwasteyourlives.hud." + NAMES[i]), b -> {
                fx = px;
                fy = py;
                save();
            }).bounds(left + col * (BUTTON_W + PAD), top + row * (BUTTON_H + PAD), BUTTON_W, BUTTON_H).build());
        }
        addRenderableWidget(Button.builder(Component.translatable("screen.donotwasteyourlives.hud.done"), b -> onClose())
            .bounds((width - BUTTON_W) / 2, top + 3 * (BUTTON_H + PAD) + PAD, BUTTON_W, BUTTON_H).build());
    }

    private int elementWidth() {
        return LivesHud.elementWidth(minecraft);
    }

    private int counterX() {
        return HudLayout.pixelX(fx, width, elementWidth());
    }

    private int counterY() {
        return HudLayout.pixelY(fy, height, LivesHud.elementHeight());
    }

    private void save() {
        HudConfig.save(fx, fy);
    }

    /** No blur: the background only darkens, so the counter stays sharp while it is placed. */
    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderTransparentBackground(graphics);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        int hintY = height / 2 - 3 * BUTTON_H / 2 - 2 * PAD - 26;
        graphics.drawCenteredString(font, title, width / 2, hintY, 0xFFFFFFFF);
        graphics.drawCenteredString(font, Component.translatable("screen.donotwasteyourlives.hud.hint"), width / 2, hintY + 12, 0xFFB0B0B0);
        int x = counterX();
        int y = counterY();
        int w = elementWidth();
        int lives = ClientLivesState.isKnown() ? ClientLivesState.lives() : Math.max(ClientLivesState.max(), 5);
        // frame of the counter: shows the area that can be dragged
        int frame = dragging ? 0xFFFFFF55 : 0xFFFFFFFF;
        graphics.renderOutline(x - 2, y - 2, w + 4, LivesHud.elementHeight() + 4, frame);
        LivesHud.drawCounter(graphics, minecraft, x, y, lives, LivesHud.scale(), 1.0); // always solid here, so a faint counter can still be found
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int x = counterX();
        int y = counterY();
        // the counter comes before the buttons: if it ends up on top of one, the counter is the one dragged
        if (button == 0 && mouseX >= x - 2 && mouseX <= x + elementWidth() + 2
            && mouseY >= y - 2 && mouseY <= y + LivesHud.elementHeight() + 2) {
            dragging = true;
            grabX = (int) mouseX - x;
            grabY = (int) mouseY - y;
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (dragging) {
            fx = HudLayout.fractionX((int) mouseX - grabX, width, elementWidth());
            fy = HudLayout.fractionY((int) mouseY - grabY, height, LivesHud.elementHeight());
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (dragging) {
            dragging = false;
            save();
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (ModKeys.EDIT_HUD.matches(keyCode, scanCode)) {
            onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void onClose() {
        save();
        super.onClose();
    }
}
