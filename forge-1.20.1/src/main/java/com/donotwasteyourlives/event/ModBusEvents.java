package com.donotwasteyourlives.event;

import com.donotwasteyourlives.DoNotWasteYourLives;
import com.donotwasteyourlives.ModItems;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;

/** Initialization events (mod bus). */
@EventBusSubscriber(bus = EventBusSubscriber.Bus.MOD, modid = DoNotWasteYourLives.MOD_ID)
public final class ModBusEvents {
    private ModBusEvents() {}

    @SubscribeEvent
    public static void onBuildCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            event.accept(ModItems.BEATING_HEART);
            event.accept(ModItems.GLORIFIED_HEART);
        }
    }
}
