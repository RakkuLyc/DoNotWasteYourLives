package com.donotwasteyourlives.client;

import com.donotwasteyourlives.DoNotWasteYourLives;
import com.donotwasteyourlives.lives.LineWrapper;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;

/**
  * Draws the death phrase below the title, in the same place, scale and timing as the game's subtitle
  * (fades in over 10 ticks, stays 70, fades out over 30), but with line breaks, which the game's subtitle does not have.
 */
@EventBusSubscriber(bus = EventBusSubscriber.Bus.MOD, modid = DoNotWasteYourLives.MOD_ID, value = Dist.CLIENT)
public final class DeathLineOverlay {
    private static final ResourceLocation LAYER_ID =
        ResourceLocation.fromNamespaceAndPath(DoNotWasteYourLives.MOD_ID, "death_line");
    private static final int FADE_IN = 10;
    private static final int STAY = 70;
    private static final int FADE_OUT = 30;
    private static final float SCALE = 2.0f;

    private DeathLineOverlay() {}

    @SubscribeEvent
    public static void onRegisterLayers(RegisterGuiOverlaysEvent event) {
        event.registerAboveAll(LAYER_ID.getPath(), (gui, g, t, w, h) -> render(g, t));
    }

    /** The clock starts here and not on the first drawing: with the HUD hidden (F1) nothing is drawn. */
    @EventBusSubscriber(modid = DoNotWasteYourLives.MOD_ID, value = Dist.CLIENT)
    public static final class Clock {
        @SubscribeEvent
        public static void onClientTick(TickEvent.ClientTickEvent event) {
            if (event.phase == TickEvent.Phase.END && ClientDeathLine.text() != null && ClientDeathLine.startTick() < 0) {
                ClientDeathLine.setStartTick(Minecraft.getInstance().gui.getGuiTicks());
            }
        }
    }

    private static void render(GuiGraphics graphics, float partialTick) {
        Component text = ClientDeathLine.text();
        Minecraft mc = Minecraft.getInstance();
        if (text == null || mc.options.hideGui) {
            return;
        }
        int nowTick = mc.gui.getGuiTicks();
        if (ClientDeathLine.startTick() < 0) {
            return; // the clock starts on the next client tick
        }
        float age = nowTick - ClientDeathLine.startTick() + partialTick;
        if (age >= FADE_IN + STAY + FADE_OUT) {
            ClientDeathLine.clear();
            return;
        }
        float opacity = age < FADE_IN ? age / FADE_IN
            : age < FADE_IN + STAY ? 1.0f
            : (FADE_IN + STAY + FADE_OUT - age) / FADE_OUT;
        int alpha = (int) (255 * Math.max(0f, Math.min(1f, opacity)));
        if (alpha <= 8) {
            return; // the game does not draw almost transparent text
        }

        // Width available at 2x scale (with margin). The limit of 37 characters alone is not enough: it depends
        // on the GUI scale and on the style (bold is wider).
        int maxWidth = graphics.guiWidth() / 2 - 16;
        List<String> lines = LineWrapper.wrap(text.getString(), LineWrapper.MAX_LINE,
            line -> mc.font.width(Component.literal(line).withStyle(text.getStyle())), maxWidth);
        graphics.pose().pushPose();
        graphics.pose().translate(graphics.guiWidth() / 2f, graphics.guiHeight() / 2f, 0f);
        graphics.pose().scale(SCALE, SCALE, SCALE);
        int y = 5; // same vertical position as the game's subtitle (in units already at 2x scale)
        for (String line : lines) {
            Component piece = Component.literal(line).withStyle(text.getStyle());
            int width = mc.font.width(piece);
            graphics.drawString(mc.font, piece, -width / 2, y, 0xFFFFFF | (alpha << 24), true);
            y += mc.font.lineHeight + 1;
        }
        graphics.pose().popPose();
    }
}
