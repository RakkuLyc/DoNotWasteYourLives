package com.donotwasteyourlives.client;

import com.donotwasteyourlives.DoNotWasteYourLives;
import com.donotwasteyourlives.HudConfig;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;

/** The lives counter drawn on screen, at the position the player chose (default: top left corner). Client only. */
public final class LivesHud {
    private static final ResourceLocation LAYER_ID =
        ResourceLocation.fromNamespaceAndPath(DoNotWasteYourLives.MOD_ID, "lives");
    public static final ResourceLocation HEART_SPRITE =
        ResourceLocation.fromNamespaceAndPath(DoNotWasteYourLives.MOD_ID, "textures/gui/sprites/hud/life_heart.png");

    private static final int COLOR_NORMAL = 0xFFE6E6E6;
    private static final int COLOR_LAST_LIFE = 0xFFFF2A2A;
    private static final int COLOR_NONE = 0xFF777777;

    private LivesHud() {}

    /** Size of the counter on the real HUD (config {@code hudScale}). */
    public static double scale() {
        return HudConfig.scale();
    }

    /** Width of the whole at the saved size, computed with the widest possible text ("x" + maximum) so the heart does not move when the number gains a digit. */
    public static int elementWidth(Minecraft mc) {
        int max = Math.max(ClientLivesState.max(), 1);
        return HudLayout.elementWidth(mc.font.width("x" + max), scale());
    }

    /** Height of the whole counter at the saved size. */
    public static int elementHeight() {
        return HudLayout.elementHeight(scale());
    }

    /** Draws the heart and the number with the top left corner at (x, y), at the given size and opacity. */
    public static void drawCounter(GuiGraphics graphics, Minecraft mc, int x, int y, int lives, double scale, double opacity) {
        // Last life: the number pulses red. No lives: gray.
        int color = COLOR_NORMAL;
        if (lives <= 0) {
            color = COLOR_NONE;
        } else if (lives == 1) {
            float pulse = 0.65f + 0.35f * Mth.sin((mc.level != null ? mc.level.getGameTime() : 0) * 0.3f);
            int alpha = (int) (255 * pulse);
            color = (alpha << 24) | (COLOR_LAST_LIFE & 0x00FFFFFF);
        }
        drawCounter(graphics, mc.font, x, y, "x" + lives, color, scale, opacity);
    }

    /**
      * The real drawing, used by the HUD, by the J key screen and by the preview of the config screen (so the three never drift apart).
      * {@code opacity} 0..1 multiplies the transparency of the heart and of the text. A text colour with alpha below 4 is drawn by the game
      * SOLID (Font.adjustColor, checked in the bytecode: {@code (colour & 0xFC000000) == 0} becomes opaque), so only the text is skipped when the alpha falls there
      * (the heart is a sprite and has no such rule). Opacity 0 draws nothing.
     */
    public static void drawCounter(GuiGraphics graphics, Font font, int x, int y, String text, int color, double scale, double opacity) {
        double o = Math.max(0, Math.min(1, opacity));
        int textAlpha = (int) Math.round(((color >>> 24) & 0xFF) * o);
        if (o <= 0) {
            return;
        }
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0);
        graphics.pose().scale((float) scale, (float) scale, 1f);
        RenderSystem.enableBlend(); // without it the alpha below is ignored on a sprite
        graphics.setColor(1f, 1f, 1f, (float) o);
        graphics.blit(HEART_SPRITE, 0, 0, HudLayout.HEART_SIZE, HudLayout.HEART_SIZE, 0f, 0f, 9, 9, 9, 9);
        graphics.setColor(1f, 1f, 1f, 1f);
        RenderSystem.disableBlend();
        if (textAlpha >= 4) {
            graphics.pose().pushPose();
            graphics.pose().translate(HudLayout.HEART_SIZE + HudLayout.GAP, 1, 0);
            graphics.pose().scale(HudLayout.TEXT_SCALE, HudLayout.TEXT_SCALE, 1f);
            graphics.drawString(font, text, 0, 0, (textAlpha << 24) | (color & 0x00FFFFFF), true);
            graphics.pose().popPose();
        }
        graphics.pose().popPose();
    }

    private static void render(GuiGraphics graphics, float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        // The edit screen draws the counter itself (above the buttons and without the background blur).
        if (!ClientLivesState.isKnown() || mc.options.hideGui || mc.screen instanceof HudPositionScreen) {
            return;
        }
        int x = HudLayout.pixelX(HudConfig.x(), graphics.guiWidth(), elementWidth(mc));
        int y = HudLayout.pixelY(HudConfig.y(), graphics.guiHeight(), elementHeight());
        drawCounter(graphics, mc, x, y, ClientLivesState.lives(), scale(), HudConfig.opacity());
    }

    @EventBusSubscriber(bus = EventBusSubscriber.Bus.MOD, modid = DoNotWasteYourLives.MOD_ID, value = Dist.CLIENT)
    public static final class ModBus {
        private ModBus() {}

        @SubscribeEvent
        public static void onRegisterLayers(RegisterGuiOverlaysEvent event) {
            event.registerAboveAll(LAYER_ID.getPath(), (gui,g,t,w,h) -> render(g,t));
        }
    }

    @EventBusSubscriber(modid = DoNotWasteYourLives.MOD_ID, value = Dist.CLIENT)
    public static final class GameBus {
        private GameBus() {}

        @SubscribeEvent
        public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
            ClientLivesState.reset();
            ClientDeathLine.clear();
        }
    }
}
