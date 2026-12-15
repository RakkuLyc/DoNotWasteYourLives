package com.donotwasteyourlives.event;

import com.donotwasteyourlives.DoNotWasteYourLives;
import com.donotwasteyourlives.ModItems;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;

/** Initialisation events (mod bus). */
@EventBusSubscriber(modid = DoNotWasteYourLives.MOD_ID)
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
