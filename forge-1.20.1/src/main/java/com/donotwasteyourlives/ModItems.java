package com.donotwasteyourlives;

import com.donotwasteyourlives.item.BeatingHeartItem;
import com.donotwasteyourlives.item.GlorifiedHeartItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraftforge.registries.RegistryObject;
import net.minecraftforge.registries.DeferredRegister;

public final class ModItems {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(net.minecraftforge.registries.ForgeRegistries.ITEMS, DoNotWasteYourLives.MOD_ID);

    public static final RegistryObject<Item> BEATING_HEART = ITEMS.register("beating_heart",
        () -> new BeatingHeartItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));

    public static final RegistryObject<Item> GLORIFIED_HEART = ITEMS.register("glorified_heart",
        () -> new GlorifiedHeartItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));

    private ModItems() {}
}
