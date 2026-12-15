package com.donotwasteyourlives.client;

import com.donotwasteyourlives.DoNotWasteYourLives;
import com.donotwasteyourlives.client.config.ConfigScreen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

/**
 * Client-only entry point (never loaded on a dedicated server): puts the "Config" button of the Mods menu on our screen.
 */
@Mod(value = DoNotWasteYourLives.MOD_ID, dist = Dist.CLIENT)
public final class DoNotWasteYourLivesClient {
    public DoNotWasteYourLivesClient(ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class, (mod, parent) -> new ConfigScreen(parent));
    }
}
