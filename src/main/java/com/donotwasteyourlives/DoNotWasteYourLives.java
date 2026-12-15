package com.donotwasteyourlives;

import com.donotwasteyourlives.event.LootEvents;
import com.donotwasteyourlives.network.ModNetwork;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;

/** Entry point of the mod: it only wires the parts together (config, player data, items, structures and network). */
@Mod(DoNotWasteYourLives.MOD_ID)
public final class DoNotWasteYourLives {
    public static final String MOD_ID = "donotwasteyourlives";

    public DoNotWasteYourLives(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.COMMON, LivesConfig.SPEC);
        container.registerConfig(ModConfig.Type.CLIENT, HudConfig.SPEC);
        ModAttachments.ATTACHMENTS.register(modBus);
        ModItems.ITEMS.register(modBus);
        LootEvents.CONDITIONS.register(modBus);
        ModStructures.PROCESSORS.register(modBus);
        ModStructures.TYPES.register(modBus);
        ModStructures.PIECES.register(modBus);
        ModStructures.PLACEMENTS.register(modBus);
        modBus.addListener(ModNetwork::register);
    }
}
