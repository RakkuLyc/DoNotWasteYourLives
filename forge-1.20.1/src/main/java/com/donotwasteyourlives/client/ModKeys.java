package com.donotwasteyourlives.client;

import com.donotwasteyourlives.DoNotWasteYourLives;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.event.TickEvent.ClientTickEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import org.lwjgl.glfw.GLFW;

/** Keyboard shortcut that opens the screen to move the lives counter (default: J; can be changed in Controls). */
public final class ModKeys {
    public static final KeyMapping EDIT_HUD = new KeyMapping("key.donotwasteyourlives.edit_hud",
        KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_J, "key.categories.donotwasteyourlives");

    private ModKeys() {}

    @EventBusSubscriber(bus = EventBusSubscriber.Bus.MOD, modid = DoNotWasteYourLives.MOD_ID, value = Dist.CLIENT)
    public static final class ModBus {
        private ModBus() {}

        @SubscribeEvent
        public static void onRegisterKeys(RegisterKeyMappingsEvent event) {
            event.register(EDIT_HUD);
        }
    }

    @EventBusSubscriber(modid = DoNotWasteYourLives.MOD_ID, value = Dist.CLIENT)
    public static final class GameBus {
        private GameBus() {}

        @SubscribeEvent
        public static void onClientTick(ClientTickEvent event) {
            if (event.phase != net.minecraftforge.event.TickEvent.Phase.END) return;
            Minecraft mc = Minecraft.getInstance();
            while (EDIT_HUD.consumeClick()) {
                if (mc.screen == null && mc.player != null) {
                    mc.setScreen(new HudPositionScreen());
                }
            }
        }
    }
}
