package com.donotwasteyourlives;

import com.donotwasteyourlives.event.LootEvents;
import com.donotwasteyourlives.network.ModNetwork;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;

/** Entry point of the mod: it only wires the parts together (config, player data, items, structures and network). */
@Mod(DoNotWasteYourLives.MOD_ID)
public final class DoNotWasteYourLives {
    public static final String MOD_ID = "donotwasteyourlives";

    public DoNotWasteYourLives(FMLJavaModLoadingContext container) {
        IEventBus modBus = container.getModEventBus();
        modBus.addListener(CommonConfigReload::onLoad);
        modBus.addListener(CommonConfigReload::onReload);
        container.registerConfig(ModConfig.Type.COMMON, LivesConfig.SPEC);
        container.registerConfig(ModConfig.Type.CLIENT, HudConfig.SPEC);
        ModItems.ITEMS.register(modBus);
        LootEvents.CONDITIONS.register(modBus);
        ModStructures.PROCESSORS.register(modBus);
        ModStructures.TYPES.register(modBus);
        ModStructures.PIECES.register(modBus);
        ModStructures.PLACEMENTS.register(modBus);
        ModStructures.POOL_ELEMENTS.register(modBus);
        ModNetwork.register();
    }
}
